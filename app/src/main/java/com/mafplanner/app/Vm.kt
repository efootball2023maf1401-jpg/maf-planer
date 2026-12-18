package com.mafplanner.app

import android.app.AlarmManager
import android.app.Application
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class AppVm(app: Application) : AndroidViewModel(app) {
    private val dao = AppDb.get(app).dao()
    private val prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val store = TimerStore(app)

    val lang = MutableStateFlow(prefs.getString("lang", "fa") ?: "fa")
    val theme = MutableStateFlow(prefs.getInt("theme", 0)) // 0 system, 1 light, 2 dark
    val selectedDate = MutableStateFlow(LocalDate.now())
    val pending = MutableStateFlow<String?>(null)
    val timer = MutableStateFlow(store.load())

    private fun <T> Flow<List<T>>.hot(): StateFlow<List<T>> = stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val subjects = dao.subjects().hot()
    val topics = dao.topics().hot()
    val tasks = dao.tasks().hot()
    val sessions = dao.sessions().hot()
    val mistakes = dao.mistakes().hot()
    val exams = dao.exams().hot()
    val goals = dao.goals().hot()

    init {
        tick()
        syncSystem(timer.value)
    }

    fun setLang(l: String) { prefs.edit().putString("lang", l).apply(); lang.value = l }
    fun setTheme(t: Int) { prefs.edit().putInt("theme", t).apply(); theme.value = t }

    // ---- planner
    fun saveTask(t: Task) = viewModelScope.launch { if (t.id == 0L) dao.addTask(t) else dao.updateTask(t) }
    fun deleteTask(t: Task) = viewModelScope.launch { dao.deleteTask(t) }
    fun toggleTask(t: Task) = viewModelScope.launch { dao.updateTask(t.copy(done = !t.done)) }
    fun moveTask(t: Task, d: LocalDate) = viewModelScope.launch { dao.updateTask(t.copy(date = d.toString())) }
    fun weekTasks(start: LocalDate): List<Task> {
        val a = start.toString(); val b = start.plusDays(6).toString()
        return tasks.value.filter { it.date in a..b }
    }
    fun importWeek(w: MafWeek) = viewModelScope.launch {
        dao.addTasks(w.tasks.map {
            Task(date = it.date.toString(), subject = it.subject, topic = it.topic, startTime = it.startTime,
                durationMinutes = it.durationMinutes, priority = it.priority, targetExercises = it.targetExercises,
                goal = it.goal, isBreak = it.isBreak)
        })
        selectedDate.value = w.start
    }

    // ---- subjects / goals
    fun addSubject(n: String) = viewModelScope.launch { if (n.isNotBlank() && subjects.value.none { it.name == n.trim() }) dao.addSubject(Subject(name = n.trim())) }
    fun deleteSubject(s: Subject) = viewModelScope.launch { dao.deleteSubject(s) }
    fun addTopic(subject: String, n: String) = viewModelScope.launch { if (n.isNotBlank()) dao.addTopic(Topic(subject = subject, name = n.trim())) }
    fun deleteTopic(t: Topic) = viewModelScope.launch { dao.deleteTopic(t) }
    fun addGoal(title: String) = viewModelScope.launch { if (title.isNotBlank()) dao.addGoal(Goal(title = title.trim())) }
    fun toggleGoal(g: Goal) = viewModelScope.launch { dao.updateGoal(g.copy(done = !g.done)) }
    fun deleteGoal(g: Goal) = viewModelScope.launch { dao.deleteGoal(g) }

    // ---- mistakes / exams / sessions
    fun addMistake(m: Mistake) = viewModelScope.launch { dao.addMistake(m) }
    fun toggleMistake(m: Mistake) = viewModelScope.launch { dao.updateMistake(m.copy(resolved = !m.resolved)) }
    fun deleteMistake(m: Mistake) = viewModelScope.launch { dao.deleteMistake(m) }
    fun addExam(e: Exam) = viewModelScope.launch { dao.addExam(e) }
    fun deleteExam(e: Exam) = viewModelScope.launch { dao.deleteExam(e) }
    fun toggleProductive(s: Session) = viewModelScope.launch { dao.updateSession(s.copy(productive = !s.productive)) }
    fun deleteSession(s: Session) = viewModelScope.launch { dao.deleteSession(s) }

    private fun record(subject: String, type: String, sec: Long, endMs: Long) {
        val start = endMs - sec * 1000
        val date = Instant.ofEpochMilli(start).atZone(ZoneId.systemDefault()).toLocalDate().toString()
        viewModelScope.launch { dao.addSession(Session(startMillis = start, durationSec = sec, type = type, subject = subject, date = date)) }
    }

    // ---- timer (timestamp based: state survives background / process death)
    fun startPause() {
        val s = timer.value
        val now = System.currentTimeMillis()
        commit(if (s.running) s.copy(running = false, accMs = s.elapsed(now), sinceMs = 0) else s.copy(running = true, sinceMs = now))
    }

    fun reset() = commit(timer.value.copy(running = false, accMs = 0, sinceMs = 0, phase = 0, cycle = 0))

    fun saveSession() {
        val s = timer.value
        val now = System.currentTimeMillis()
        val sec = s.elapsed(now) / 1000
        if (sec >= 5 && (s.mode != 2 || s.phase == 0)) {
            record(s.subject, when (s.mode) { 0 -> "stopwatch"; 1 -> "countdown"; else -> "pomodoro" }, sec, now)
        }
        reset()
    }

    fun setMode(m: Int) { if (timer.value.idle) commit(timer.value.copy(mode = m, phase = 0, cycle = 0)) }
    fun configure(f: (TimerState) -> TimerState) { if (timer.value.idle) commit(f(timer.value)) }
    fun setTimerSubject(x: String) { val s = timer.value.copy(subject = x); timer.value = s; store.save(s) }

    /** Resolves finished countdowns / pomodoro phases using wall-clock timestamps. */
    fun tick() {
        var s = timer.value
        if (!s.running || s.mode == 0) return
        val now = System.currentTimeMillis()
        var changed = false
        var guard = 0
        while (s.running && s.phaseMs() - s.elapsed(now) <= 0 && guard++ < 200) {
            val finishAt = s.sinceMs + (s.phaseMs() - s.accMs)
            changed = true
            if (s.mode == 1) {
                record(s.subject, "countdown", s.phaseMs() / 1000, finishAt)
                s = s.copy(running = false, accMs = 0, sinceMs = 0)
            } else {
                if (s.phase == 0) record(s.subject, "pomodoro", s.phaseMs() / 1000, finishAt)
                val cyc = if (s.phase == 0) s.cycle + 1 else s.cycle
                val next = if (s.phase != 0) 0 else if (cyc >= s.cycles) 2 else 1
                s = s.copy(phase = next, cycle = if (next == 2) 0 else cyc, accMs = 0, sinceMs = finishAt)
            }
        }
        if (changed) commit(s)
    }

    private fun commit(s: TimerState) {
        timer.value = s
        store.save(s)
        syncSystem(s)
    }

    private fun syncSystem(s: TimerState) {
        val ctx = getApplication<Application>()
        val fa = lang.value == "fa"
        try {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val msg = when {
                s.mode == 2 && s.phase == 0 -> if (fa) "زمان تمرکز تمام شد؛ استراحت کنید" else "Focus finished — take a break"
                s.mode == 2 -> if (fa) "استراحت تمام شد" else "Break is over"
                else -> if (fa) "زمان تمام شد" else "Time is up"
            }
            val pi = PendingIntent.getBroadcast(
                ctx, 7, Intent(ctx, TimerAlarmReceiver::class.java).putExtra("msg", msg),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            am.cancel(pi)
            if (s.running) {
                val now = System.currentTimeMillis()
                val down = s.mode != 0
                val whenMs = if (down) now + (s.phaseMs() - s.elapsed(now)) else now - s.elapsed(now)
                val modeName = when (s.mode) { 0 -> if (fa) "کرنومتر" else "Stopwatch"; 1 -> if (fa) "تایمر" else "Timer"; else -> if (fa) "پومودورو" else "Pomodoro" }
                val i = Intent(ctx, TimerService::class.java).putExtra("when", whenMs).putExtra("down", down)
                    .putExtra("title", "MAF Planner · $modeName")
                ContextCompat.startForegroundService(ctx, i)
                if (down) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenMs, pi)
            } else {
                ctx.stopService(Intent(ctx, TimerService::class.java))
            }
        } catch (e: Exception) {
            // Never crash because of notification / service restrictions.
        }
    }
}
