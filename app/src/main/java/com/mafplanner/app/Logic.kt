package com.mafplanner.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

const val CH_TIMER = "timer"
const val CH_ALERT = "alert"

fun digits(s: String, fa: Boolean = true): String =
    if (!fa) s else s.map { if (it in '0'..'9') '۰' + (it - '0') else it }.joinToString("")

fun weekStart(d: LocalDate): LocalDate = d.minusDays(((d.dayOfWeek.value + 1) % 7).toLong())

fun fmtClock(ms: Long): String {
    val s = ms.coerceAtLeast(0) / 1000
    val h = s / 3600; val m = (s % 3600) / 60; val sec = s % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, sec) else String.format(Locale.US, "%02d:%02d", m, sec)
}

fun minutesByDate(sessions: List<Session>): Map<String, Int> =
    sessions.groupBy { it.date }.mapValues { e -> (e.value.sumOf { it.durationSec } / 60).toInt() }

fun streak(dates: Set<String>, today: LocalDate): Int {
    var d = if (today.toString() in dates) today else today.minusDays(1)
    var n = 0
    while (d.toString() in dates) { n++; d = d.minusDays(1) }
    return n
}

object Jal {
    val monthsFa = listOf("فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور", "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند")
    val monthsEn = listOf("Farvardin", "Ordibehesht", "Khordad", "Tir", "Mordad", "Shahrivar", "Mehr", "Aban", "Azar", "Dey", "Bahman", "Esfand")
    private val dayFa = mapOf(
        DayOfWeek.SATURDAY to "شنبه", DayOfWeek.SUNDAY to "یکشنبه", DayOfWeek.MONDAY to "دوشنبه",
        DayOfWeek.TUESDAY to "سه‌شنبه", DayOfWeek.WEDNESDAY to "چهارشنبه", DayOfWeek.THURSDAY to "پنجشنبه",
        DayOfWeek.FRIDAY to "جمعه"
    )
    private val shortFa = mapOf(
        DayOfWeek.SATURDAY to "ش", DayOfWeek.SUNDAY to "ی", DayOfWeek.MONDAY to "د",
        DayOfWeek.TUESDAY to "س", DayOfWeek.WEDNESDAY to "چ", DayOfWeek.THURSDAY to "پ", DayOfWeek.FRIDAY to "ج"
    )

    /** Returns [year, month, day] in the Jalali calendar. */
    fun toJalali(d: LocalDate): IntArray {
        val gy = d.year; val gm = d.monthValue; val gd = d.dayOfMonth
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + 365 * gy + (gy2 + 3) / 4 - (gy2 + 99) / 100 + (gy2 + 399) / 400 + gd + gdm[gm - 1]
        var jy = -1595 + 33 * (days / 12053)
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) { jy += (days - 1) / 365; days = (days - 1) % 365 }
        val jm = if (days < 186) 1 + days / 31 else 7 + (days - 186) / 30
        val jd = 1 + if (days < 186) days % 31 else (days - 186) % 30
        return intArrayOf(jy, jm, jd)
    }

    fun month(d: LocalDate, fa: Boolean): String = (if (fa) monthsFa else monthsEn)[toJalali(d)[1] - 1]

    fun md(d: LocalDate, fa: Boolean): String {
        if (!fa) return d.format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH))
        val j = toJalali(d)
        return digits("${j[2]} ${monthsFa[j[1] - 1]}", true)
    }

    fun full(d: LocalDate, fa: Boolean): String {
        if (!fa) return d.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH))
        val j = toJalali(d)
        return digits("${dayFa[d.dayOfWeek]}، ${j[2]} ${monthsFa[j[1] - 1]} ${j[0]}", true)
    }

    fun short(d: LocalDate, fa: Boolean): String =
        if (fa) shortFa[d.dayOfWeek] ?: "" else d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
}

// ---------------------------------------------------------------- MAF format

data class MafTask(
    val date: LocalDate, val subject: String, val topic: String, val startTime: String,
    val durationMinutes: Int, val priority: Int, val targetExercises: Int, val goal: String, val isBreak: Boolean
)

data class MafWeek(val start: LocalDate, val end: LocalDate, val tasks: List<MafTask>)

sealed class MafResult {
    data class Ok(val week: MafWeek, val warnings: List<String>) : MafResult()
    data class Error(val problems: List<String>) : MafResult()
}

object Maf {
    const val VERSION = 1
    private val timeRe = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")

    private fun parseDate(s: String): LocalDate? = try { LocalDate.parse(s) } catch (e: Exception) { null }

    /** Parses and validates a .maf file. The file is treated purely as data; nothing in it is ever executed. */
    fun parse(text: String): MafResult {
        val root = try { JSONObject(text) } catch (e: Exception) { return MafResult.Error(listOf("Not a valid JSON/MAF file")) }
        val problems = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        if (root.optString("format") != "MAF") problems += "\"format\" must be \"MAF\""
        val ver = root.optInt("version", -1)
        if (ver < 1) problems += "\"version\" is missing" else if (ver > VERSION) problems += "Unsupported version $ver (this app supports up to $VERSION)"
        val w = root.optJSONObject("week")
        var start: LocalDate? = null
        var end: LocalDate? = null
        if (w == null) problems += "\"week\" is missing" else {
            start = parseDate(w.optString("startDate"))
            end = parseDate(w.optString("endDate"))
            if (start == null) problems += "week.startDate is missing or invalid (YYYY-MM-DD)"
            if (end == null) problems += "week.endDate is missing or invalid (YYYY-MM-DD)"
            if (start != null && end != null && end < start) problems += "week.endDate is before startDate"
        }
        val arr = root.optJSONArray("tasks")
        val tasks = mutableListOf<MafTask>()
        if (arr == null) problems += "\"tasks\" array is missing"
        else if (arr.length() > 1000) problems += "Too many tasks (max 1000)"
        else for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i)
            val tag = "#${i + 1}"
            if (o == null) { problems += "Task $tag: not an object"; continue }
            val date = parseDate(o.optString("date"))
            if (date == null) problems += "Task $tag: date missing or invalid"
            val brk = o.optString("type", "study") == "break"
            val subject = o.optString("subject").trim().take(100)
            if (!brk && subject.isEmpty()) problems += "Task $tag: subject is missing"
            val st = o.optString("startTime")
            val timeOk = timeRe.matches(st)
            if (!timeOk) problems += "Task $tag: startTime must be HH:mm"
            val dur = o.optInt("durationMinutes", -1)
            if (dur < 1 || dur > 1440) problems += "Task $tag: durationMinutes must be 1-1440"
            val pr = when (o.optString("priority", "medium")) {
                "high" -> 2
                "low" -> 0
                "medium", "" -> 1
                else -> { warnings += "Task $tag: unknown priority, using medium"; 1 }
            }
            val ex = o.optInt("targetExercises", 0).coerceAtLeast(0)
            if (date != null && start != null && end != null && (date < start || date > end)) warnings += "Task $tag: date is outside the week range"
            if (date != null && timeOk && dur in 1..1440 && (brk || subject.isNotEmpty())) {
                tasks += MafTask(date, subject, o.optString("topic").trim().take(100), st, dur, pr, ex, o.optString("goal").trim().take(300), brk)
            }
        }
        if (problems.isNotEmpty() || start == null || end == null) return MafResult.Error(problems.take(20))
        return MafResult.Ok(MafWeek(start, end, tasks), warnings)
    }

    private fun prio(p: Int) = when (p) { 2 -> "high"; 0 -> "low"; else -> "medium" }

    fun export(start: LocalDate, tasks: List<Task>): String {
        val o = JSONObject()
        o.put("format", "MAF")
        o.put("version", VERSION)
        o.put("week", JSONObject().put("startDate", start.toString()).put("endDate", start.plusDays(6).toString()))
        val arr = JSONArray()
        tasks.forEach {
            arr.put(
                JSONObject().put("date", it.date).put("type", if (it.isBreak) "break" else "study")
                    .put("subject", it.subject).put("topic", it.topic).put("startTime", it.startTime)
                    .put("durationMinutes", it.durationMinutes).put("priority", prio(it.priority))
                    .put("targetExercises", it.targetExercises).put("goal", it.goal)
            )
        }
        o.put("tasks", arr)
        return o.toString(2)
    }
}

// ---------------------------------------------------------------- Timer state

data class TimerState(
    val mode: Int = 0, // 0 stopwatch, 1 countdown, 2 pomodoro
    val running: Boolean = false,
    val accMs: Long = 0,
    val sinceMs: Long = 0,
    val phase: Int = 0, // pomodoro: 0 focus, 1 short break, 2 long break
    val cycle: Int = 0,
    val countdownMin: Int = 25,
    val focusMin: Int = 25,
    val shortMin: Int = 5,
    val longMin: Int = 15,
    val cycles: Int = 4,
    val subject: String = ""
) {
    fun phaseMs(): Long {
        val m = when (mode) {
            1 -> countdownMin
            2 -> when (phase) { 0 -> focusMin; 1 -> shortMin; else -> longMin }
            else -> 0
        }
        return m * 60_000L
    }
    fun elapsed(now: Long): Long = accMs + (if (running) (now - sinceMs).coerceAtLeast(0) else 0L)
    val idle: Boolean get() = !running && accMs == 0L
}

class TimerStore(ctx: Context) {
    private val p = ctx.getSharedPreferences("timer", Context.MODE_PRIVATE)
    fun load() = TimerState(
        p.getInt("mode", 0), p.getBoolean("running", false), p.getLong("acc", 0), p.getLong("since", 0),
        p.getInt("phase", 0), p.getInt("cycle", 0), p.getInt("cd", 25), p.getInt("focus", 25),
        p.getInt("short", 5), p.getInt("long", 15), p.getInt("cycles", 4), p.getString("subject", "") ?: ""
    )
    fun save(s: TimerState) {
        p.edit().putInt("mode", s.mode).putBoolean("running", s.running).putLong("acc", s.accMs).putLong("since", s.sinceMs)
            .putInt("phase", s.phase).putInt("cycle", s.cycle).putInt("cd", s.countdownMin).putInt("focus", s.focusMin)
            .putInt("short", s.shortMin).putInt("long", s.longMin).putInt("cycles", s.cycles).putString("subject", s.subject).apply()
    }
}

// ---------------------------------------------------------------- Android components

class TimerService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CH_TIMER, "Timer", NotificationManager.IMPORTANCE_LOW))
        val whenMs = intent?.getLongExtra("when", System.currentTimeMillis()) ?: System.currentTimeMillis()
        val down = intent?.getBooleanExtra("down", false) == true
        val title = intent?.getStringExtra("title") ?: "MAF Planner"
        val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(this, CH_TIMER)
            .setSmallIcon(R.drawable.ic_notif).setContentTitle(title)
            .setUsesChronometer(true).setChronometerCountDown(down).setWhen(whenMs)
            .setOngoing(true).setOnlyAlertOnce(true).setContentIntent(pi).build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1, n)
        return START_NOT_STICKY
    }
}

class TimerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CH_ALERT, "Alerts", NotificationManager.IMPORTANCE_HIGH))
        val fa = c.getSharedPreferences("settings", Context.MODE_PRIVATE).getString("lang", "fa") == "fa"
        val msg = i.getStringExtra("msg") ?: (if (fa) "زمان تمام شد" else "Time is up")
        val pi = PendingIntent.getActivity(c, 1, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        nm.notify(
            2,
            NotificationCompat.Builder(c, CH_ALERT).setSmallIcon(R.drawable.ic_notif).setContentTitle("MAF Planner")
                .setContentText(msg).setAutoCancel(true).setContentIntent(pi).setDefaults(NotificationCompat.DEFAULT_ALL).build()
        )
    }
}
