@file:OptIn(ExperimentalMaterial3Api::class)
package com.mafplanner.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime

fun prioColor(p: Int) = when (p) { 2 -> Color(0xFFE5534B); 1 -> Gold; else -> SkyBlue }
fun endTime(start: String, dur: Int): String = try { LocalTime.parse(start).plusMinutes(dur.toLong()).toString() } catch (e: Exception) { start }

@Composable
fun HomeScreen(vm: AppVm, go: (String) -> Unit) {
    val fa = LocalLang.current == "fa"
    val tasks by vm.tasks.collectAsState()
    val sessions by vm.sessions.collectAsState()
    val exams by vm.exams.collectAsState()
    var clock by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) { while (true) { clock = LocalTime.now(); delay(15_000) } }

    val today = LocalDate.now(); val todayS = today.toString()
    val todayAll = tasks.filter { it.date == todayS }
    val todayTasks = todayAll.filter { !it.isBreak }
    val done = todayTasks.count { it.done }
    val rem = todayTasks.size - done
    val pct = if (todayTasks.isEmpty()) 0 else done * 100 / todayTasks.size
    val todaySessions = sessions.filter { it.date == todayS }
    val total = (todaySessions.sumOf { it.durationSec } / 60).toInt()
    val eff = (todaySessions.filter { it.productive }.sumOf { it.durationSec } / 60).toInt()
    val ws = weekStart(today)
    val weekT = tasks.filter { it.date >= ws.toString() && it.date <= ws.plusDays(6).toString() && !it.isBreak }
    val weekPct = if (weekT.isEmpty()) 0 else weekT.count { it.done } * 100 / weekT.size
    val byDate = minutesByDate(sessions)
    val chart = (6 downTo 0).map { val d = today.minusDays(it.toLong()); Jal.short(d, fa) to (byDate[d.toString()] ?: 0) }
    val st = streak(sessions.map { it.date }.toSet(), today)
    val nowS = clock.toString().take(5)
    val next = todayTasks.filter { !it.done && it.startTime >= nowS }.minByOrNull { it.startTime } ?: todayTasks.firstOrNull { !it.done }
    val nextBreak = todayAll.filter { it.isBreak && !it.done && it.startTime >= nowS }.minByOrNull { it.startTime }
    val lastExam = exams.firstOrNull()

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Navy)) {
                Column(Modifier.padding(20.dp)) {
                    Text("MAF Planner", color = Gold, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(6.dp))
                    Text(Jal.full(today, fa), color = Color.White, style = MaterialTheme.typography.titleMedium)
                    Text(digits(nowS, fa), color = SkyBlue, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile(t("مطالعه امروز", "Studied today"), fmtMin(total), Modifier.weight(1f))
                StatTile(t("مطالعه مفید", "Effective"), fmtMin(eff), Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile(t("انجام‌شده", "Completed"), nm(done), Modifier.weight(1f))
                StatTile(t("باقی‌مانده", "Remaining"), nm(rem), Modifier.weight(1f))
                StatTile(t("پیوستگی", "Streak"), nm(st) + t(" روز", " d"), Modifier.weight(1f))
            }
        }
        item {
            Card2 {
                Title(t("پیشرفت امروز", "Today's progress") + " — " + nm(pct) + "%")
                LinearProgressIndicator(progress = { pct / 100f }, Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)), color = Gold)
                Text(t("پیشرفت هفته: ", "Week progress: ") + nm(weekPct) + "%", color = MaterialTheme.colorScheme.onSurfaceVariant)
                LinearProgressIndicator(progress = { weekPct / 100f }, Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)), color = SkyBlue)
            }
        }
        item {
            Card2 {
                Title(t("جلسه بعدی", "Next session"))
                if (next == null) Text(t("برنامه‌ای برای ادامه امروز نیست", "Nothing left on today's schedule"))
                else Text(digits(next.startTime, fa) + " · " + next.subject + (if (next.topic.isNotBlank()) " / " + next.topic else "") + " · " + fmtMin(next.durationMinutes))
                Text(
                    t("استراحت بعدی: ", "Next break: ") +
                        (if (nextBreak == null) t("—", "—") else digits(nextBreak.startTime, fa)),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            Card2 {
                Title(t("مطالعه ۷ روز اخیر", "Last 7 days"))
                BarChart(chart)
            }
        }
        item {
            Card2 {
                Title(t("آخرین آزمون", "Recent exam"))
                if (lastExam == null) Text(t("هنوز آزمونی ثبت نشده", "No exams recorded yet"))
                else {
                    val p = if (lastExam.total > 0) lastExam.score / lastExam.total * 100 else 0.0
                    Text(lastExam.name + " · " + lastExam.subject + " · " + nm(String.format(java.util.Locale.US, "%.1f", p)) + "%")
                }
            }
        }
        item {
            Title(t("دسترسی سریع", "Shortcuts"))
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button({ go("timer") }, Modifier.weight(1f)) { Text(t("شروع مطالعه", "Start studying")) }
                    OutlinedButton({ go("timer") }, Modifier.weight(1f)) { Text(t("شروع تایمر", "Start timer")) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ go("planner") }, Modifier.weight(1f)) { Text(t("برنامه هفتگی", "Weekly plan")) }
                    OutlinedButton({ vm.pending.value = "task"; go("planner") }, Modifier.weight(1f)) { Text(t("افزودن کار", "Add task")) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ vm.pending.value = "exam"; go("review") }, Modifier.weight(1f)) { Text(t("ثبت آزمون", "Record exam")) }
                    OutlinedButton({ vm.pending.value = "mistake"; go("review") }, Modifier.weight(1f)) { Text(t("ثبت اشتباه", "Record mistake")) }
                }
                OutlinedButton({ go("history") }, Modifier.fillMaxWidth()) { Text(t("آمار و تاریخچه", "Statistics")) }
            }
        }
    }
}

@Composable
fun PlannerScreen(vm: AppVm) {
    val fa = LocalLang.current == "fa"
    val tasks by vm.tasks.collectAsState()
    val subjects by vm.subjects.collectAsState()
    val topics by vm.topics.collectAsState()
    val sel by vm.selectedDate.collectAsState()
    val pending by vm.pending.collectAsState()
    var tab by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Task?>(null) }
    var adding by remember { mutableStateOf(false) }
    LaunchedEffect(pending) { if (pending == "task") { adding = true; vm.pending.value = null } }

    val today = LocalDate.now()
    val ws = weekStart(sel)
    val weekDays = (0..6).map { ws.plusDays(it.toLong()) }
    val tabs = listOf(t("روزانه", "Day"), t("هفتگی", "Week"), t("فهرست", "List"), t("تقویم", "Calendar"))
    val missed = tasks.filter { it.date < today.toString() && !it.done && !it.isBreak }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    IconButton({ vm.selectedDate.value = sel.minusWeeks(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, null) }
                    Text(Jal.md(ws, fa) + " – " + Jal.md(ws.plusDays(6), fa), fontWeight = FontWeight.Bold)
                    IconButton({ vm.selectedDate.value = sel.plusWeeks(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) }
                }
            }
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    weekDays.forEach { d ->
                        FilterChip(d == sel, { vm.selectedDate.value = d }, label = {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(Jal.short(d, fa), style = MaterialTheme.typography.labelSmall)
                                Text(if (fa) digits(Jal.toJalali(d)[2].toString()) else d.dayOfMonth.toString())
                            }
                        })
                    }
                }
            }
            item { ChipRow(tabs, tab) { tab = it } }
            if (tab == 0 && missed.isNotEmpty()) {
                item {
                    Card2 {
                        Title(t("کارهای انجام‌نشده", "Missed tasks") + " (" + nm(missed.size) + ")")
                        Text(t("می‌توانید هر کدام را به امروز منتقل کنید.", "Move any of them to today, or ignore."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        missed.take(5).forEach { m ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(Jal.md(LocalDate.parse(m.date), fa) + " · " + m.subject, Modifier.weight(1f))
                                TextButton({ vm.moveTask(m, today) }) { Text(t("انتقال به امروز", "Move to today")) }
                            }
                        }
                    }
                }
            }
            when (tab) {
                0 -> {
                    val list = tasks.filter { it.date == sel.toString() }
                    if (list.isEmpty()) item { Text(t("برای این روز کاری ثبت نشده. با دکمه + اضافه کنید.", "No tasks for this day. Tap + to add one."), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    items(list, key = { it.id }) { TaskRow(it, false, vm, { editing = it }) }
                }
                1 -> weekDays.forEach { d ->
                    val list = tasks.filter { it.date == d.toString() }
                    item(key = "h" + d.toString()) { Text(Jal.full(d, fa) + " (" + nm(list.size) + ")", fontWeight = FontWeight.Bold, color = accent()) }
                    items(list, key = { it.id }) { TaskRow(it, false, vm, { editing = it }) }
                }
                2 -> {
                    val list = tasks.filter { it.date >= today.toString() }
                    if (list.isEmpty()) item { Text(t("کار آینده‌ای وجود ندارد.", "No upcoming tasks."), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    items(list, key = { it.id }) { TaskRow(it, true, vm, { editing = it }) }
                }
                else -> item { MonthGrid(sel, tasks.map { it.date }.toSet(), fa) { vm.selectedDate.value = it; tab = 0 } }
            }
        }
        FloatingActionButton({ adding = true }, Modifier.align(Alignment.BottomEnd).padding(20.dp), containerColor = Gold, contentColor = Navy) {
            Icon(Icons.Filled.Add, null)
        }
    }

    if (adding || editing != null) {
        TaskDialog(editing, sel, subjects, topics, { adding = false; editing = null }) { vm.saveTask(it); adding = false; editing = null }
    }
}

@Composable
fun TaskRow(task: Task, showDate: Boolean, vm: AppVm, onEdit: () -> Unit) {
    val fa = LocalLang.current == "fa"
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(task.done, { vm.toggleTask(task) })
            Column(Modifier.weight(1f)) {
                val title = if (task.isBreak) t("استراحت", "Break") else task.subject + (if (task.topic.isNotBlank()) " / " + task.topic else "")
                Text(title, fontWeight = FontWeight.Medium)
                val sub = (if (showDate) Jal.md(LocalDate.parse(task.date), fa) + " · " else "") +
                    digits(task.startTime + "–" + endTime(task.startTime, task.durationMinutes), fa) + " · " + fmtMin(task.durationMinutes) +
                    (if (task.targetExercises > 0) " · " + nm(task.targetExercises) + t(" تمرین", " exercises") else "")
                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (task.goal.isNotBlank()) Text(task.goal, style = MaterialTheme.typography.bodySmall, color = accent())
            }
            if (!task.isBreak) Box(Modifier.size(10.dp).clip(CircleShape).background(prioColor(task.priority)))
            IconButton(onEdit) { Icon(Icons.Filled.Edit, null) }
            IconButton({ vm.deleteTask(task) }) { Icon(Icons.Filled.Delete, null) }
        }
    }
}

@Composable
fun MonthGrid(sel: LocalDate, taskDates: Set<String>, fa: Boolean, onPick: (LocalDate) -> Unit) {
    val j = Jal.toJalali(sel)
    val first = sel.minusDays((j[2] - 1).toLong())
    var len = j[2]
    while (Jal.toJalali(first.plusDays(len.toLong()))[1] == j[1]) len++
    val lead = (first.dayOfWeek.value + 1) % 7
    val rows = (lead + len + 6) / 7
    Card2 {
        Title(Jal.month(sel, fa) + " " + (if (fa) digits(j[0].toString()) else j[0].toString()))
        Row(Modifier.fillMaxWidth()) {
            (0..6).forEach { c -> Text(Jal.short(weekStart(sel).plusDays(c.toLong()), fa), Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall) }
        }
        for (r in 0 until rows) {
            Row(Modifier.fillMaxWidth()) {
                for (c in 0..6) {
                    val idx = r * 7 + c - lead
                    if (idx < 0 || idx >= len) Spacer(Modifier.weight(1f))
                    else {
                        val d = first.plusDays(idx.toLong())
                        val isSel = d == sel
                        Box(
                            Modifier.weight(1f).aspectRatio(1f).padding(2.dp).clip(CircleShape)
                                .background(if (isSel) Gold else Color.Transparent).clickable { onPick(d) },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(if (fa) digits((idx + 1).toString()) else (idx + 1).toString(), color = if (isSel) Navy else MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodySmall)
                                if (d.toString() in taskDates) Box(Modifier.size(4.dp).clip(CircleShape).background(if (isSel) Navy else SkyBlue))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TaskDialog(initial: Task?, defaultDate: LocalDate, subjects: List<Subject>, topics: List<Topic>, onDismiss: () -> Unit, onSave: (Task) -> Unit) {
    var subject by remember { mutableStateOf(initial?.subject ?: "") }
    var topic by remember { mutableStateOf(initial?.topic ?: "") }
    var start by remember { mutableStateOf(initial?.startTime ?: "09:00") }
    var dur by remember { mutableStateOf((initial?.durationMinutes ?: 60).toString()) }
    var prio by remember { mutableIntStateOf(initial?.priority ?: 1) }
    var ex by remember { mutableStateOf((initial?.targetExercises ?: 0).toString()) }
    var goal by remember { mutableStateOf(initial?.goal ?: "") }
    var brk by remember { mutableStateOf(initial?.isBreak ?: false) }
    var date by remember { mutableStateOf(initial?.date?.let { LocalDate.parse(it) } ?: defaultDate) }
    var err by remember { mutableStateOf("") }
    val errTime = t("زمان شروع (HH:mm) یا مدت نامعتبر است", "Invalid start time (HH:mm) or duration")
    val errSub = t("درس را وارد کنید", "Enter a subject")
    val timeRe = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) t("کار جدید", "New task") else t("ویرایش کار", "Edit task")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DateAdjuster(date) { date = it }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(brk, { brk = it }); Spacer(Modifier.width(8.dp)); Text(t("استراحت", "Break"))
                }
                if (!brk) {
                    Field(subject, { subject = it }, t("درس", "Subject"))
                    if (subjects.isNotEmpty()) ChipRow(subjects.map { it.name }, subjects.indexOfFirst { it.name == subject }) { subject = subjects[it].name }
                    Field(topic, { topic = it }, t("مبحث", "Topic"))
                    val ts = topics.filter { it.subject == subject }
                    if (ts.isNotEmpty()) ChipRow(ts.map { it.name }, ts.indexOfFirst { it.name == topic }) { topic = ts[it].name }
                }
                Field(start, { start = it }, t("ساعت شروع (HH:mm)", "Start time (HH:mm)"))
                Field(dur, { dur = it }, t("مدت (دقیقه)", "Duration (min)"), number = true)
                if (!brk) {
                    ChipRow(listOf(t("کم", "Low"), t("متوسط", "Medium"), t("زیاد", "High")), prio) { prio = it }
                    Field(ex, { ex = it }, t("هدف تمرین", "Exercise target"), number = true)
                    Field(goal, { goal = it }, t("هدف", "Goal"))
                }
                if (err.isNotEmpty()) Text(err, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton({
                val d = dur.toIntOrNull()
                if (!brk && subject.isBlank()) err = errSub
                else if (!timeRe.matches(start) || d == null || d < 1 || d > 1440) err = errTime
                else onSave(
                    Task(
                        id = initial?.id ?: 0, date = date.toString(), subject = if (brk) "" else subject.trim(),
                        topic = topic.trim(), startTime = start, durationMinutes = d, priority = prio,
                        targetExercises = ex.toIntOrNull() ?: 0, goal = goal.trim(), done = initial?.done ?: false, isBreak = brk
                    )
                )
            }) { Text(t("ذخیره", "Save")) }
        },
        dismissButton = { TextButton(onDismiss) { Text(t("انصراف", "Cancel")) } }
    )
}
