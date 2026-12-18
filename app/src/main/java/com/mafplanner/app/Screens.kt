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

@Composable
fun TimerScreen(vm: AppVm) {
    val s by vm.timer.collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(s.running) {
        now = System.currentTimeMillis()
        while (s.running) { delay(200); now = System.currentTimeMillis() }
    }
    val elapsed = s.elapsed(now)
    val shown = if (s.mode == 0) elapsed else ((s.phaseMs() - elapsed).coerceAtLeast(0) + 999) / 1000 * 1000
    val progress = if (s.mode == 0 || s.phaseMs() == 0L) 0f else (elapsed.toFloat() / s.phaseMs()).coerceIn(0f, 1f)
    val modes = listOf(t("کرنومتر", "Stopwatch"), t("تایمر", "Countdown"), t("پومودورو", "Pomodoro"))
    val phaseName = when (s.phase) { 0 -> t("تمرکز", "Focus"); 1 -> t("استراحت کوتاه", "Short break"); else -> t("استراحت بلند", "Long break") }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        ChipRow(modes, s.mode, enabled = s.idle) { vm.setMode(it) }
        if (s.mode == 2) Text(phaseName + " · " + nm(s.cycle + 1) + "/" + nm(s.cycles), color = accent(), fontWeight = FontWeight.Bold)
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(8.dp)) {
            if (s.mode != 0) CircularProgressIndicator(progress = { progress }, modifier = Modifier.size(260.dp), color = Gold, trackColor = MaterialTheme.colorScheme.surfaceVariant, strokeWidth = 10.dp)
            else Spacer(Modifier.size(260.dp))
            Text(digits(fmtClock(shown), LocalLang.current == "fa"), fontSize = 52.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Button({ vm.startPause() }, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Navy)) {
                Icon(if (s.running) Icons.Filled.Pause else Icons.Filled.PlayArrow, null)
                Spacer(Modifier.width(6.dp))
                Text(if (s.running) t("توقف", "Pause") else if (s.accMs > 0) t("ادامه", "Resume") else t("شروع", "Start"))
            }
            OutlinedButton({ vm.reset() }) { Icon(Icons.Filled.Replay, null); Spacer(Modifier.width(6.dp)); Text(t("ریست", "Reset")) }
            OutlinedButton({ vm.saveSession() }, enabled = elapsed >= 5000) { Icon(Icons.Filled.Save, null); Spacer(Modifier.width(6.dp)); Text(t("ثبت جلسه", "Save")) }
        }
        Field(s.subject, { vm.setTimerSubject(it) }, t("درس این جلسه (اختیاری)", "Subject for this session (optional)"))
        if (s.idle) {
            when (s.mode) {
                1 -> NumField(s.countdownMin, t("مدت (دقیقه)", "Duration (min)"), Modifier.fillMaxWidth()) { v -> vm.configure { it.copy(countdownMin = v.coerceIn(1, 600)) } }
                2 -> {
                    NumField(s.focusMin, t("تمرکز (دقیقه)", "Focus (min)"), Modifier.fillMaxWidth()) { v -> vm.configure { it.copy(focusMin = v.coerceIn(1, 240)) } }
                    NumField(s.shortMin, t("استراحت کوتاه (دقیقه)", "Short break (min)"), Modifier.fillMaxWidth()) { v -> vm.configure { it.copy(shortMin = v.coerceIn(1, 120)) } }
                    NumField(s.longMin, t("استراحت بلند (دقیقه)", "Long break (min)"), Modifier.fillMaxWidth()) { v -> vm.configure { it.copy(longMin = v.coerceIn(1, 240)) } }
                    NumField(s.cycles, t("تعداد دوره تا استراحت بلند", "Cycles before long break"), Modifier.fillMaxWidth()) { v -> vm.configure { it.copy(cycles = v.coerceIn(1, 12)) } }
                }
                else -> Text(t("زمان با مهر زمانی محاسبه می‌شود و در پس‌زمینه دقیق می‌ماند.", "Time is timestamp-based and stays accurate in the background."), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable fun catNames(): List<String> = listOf(
    t("اشتباه محاسباتی", "Calculation mistake"), t("انتخاب روش نادرست", "Wrong method"),
    t("درک نادرست سؤال", "Misunderstood question"), t("یادآوری فرمول", "Formula recall"),
    t("بی‌دقتی", "Carelessness"), t("مدیریت زمان", "Time management"), t("درک مفهومی", "Conceptual")
)

@Composable
fun ReviewScreen(vm: AppVm) {
    val mistakes by vm.mistakes.collectAsState()
    val exams by vm.exams.collectAsState()
    val subjects by vm.subjects.collectAsState()
    val topics by vm.topics.collectAsState()
    val pending by vm.pending.collectAsState()
    var tab by remember { mutableIntStateOf(0) }
    var addM by remember { mutableStateOf(false) }
    var addE by remember { mutableStateOf(false) }
    LaunchedEffect(pending) {
        if (pending == "mistake") { tab = 0; addM = true; vm.pending.value = null }
        if (pending == "exam") { tab = 1; addE = true; vm.pending.value = null }
    }
    Box(Modifier.fillMaxSize()) {
        Column {
            TabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.background) {
                Tab(tab == 0, { tab = 0 }, text = { Text(t("اشتباهات", "Mistakes")) })
                Tab(tab == 1, { tab = 1 }, text = { Text(t("آزمون‌ها", "Exams")) })
            }
            if (tab == 0) MistakesTab(vm, mistakes) else ExamsTab(vm, exams)
        }
        FloatingActionButton({ if (tab == 0) addM = true else addE = true }, Modifier.align(Alignment.BottomEnd).padding(20.dp), containerColor = Gold, contentColor = Navy) { Icon(Icons.Filled.Add, null) }
    }
    if (addM) MistakeDialog(subjects, topics, { addM = false }) { vm.addMistake(it); addM = false }
    if (addE) ExamDialog(subjects, { addE = false }) { vm.addExam(it); addE = false }
}

@Composable
fun MistakesTab(vm: AppVm, list: List<Mistake>) {
    val fa = LocalLang.current == "fa"
    val cats = catNames()
    val top = list.groupingBy { it.category }.eachCount().maxByOrNull { it.value }
    val bySubject = list.groupingBy { it.subject }.eachCount().entries.sortedByDescending { it.value }.take(5)
    val repeated = list.filter { it.topic.isNotBlank() }.groupingBy { it.subject + " / " + it.topic }.eachCount().filter { it.value >= 2 }.entries.sortedByDescending { it.value }.take(5)
    val limit = LocalDate.now().minusDays(2).toString()
    val due = list.count { !it.resolved && it.date <= limit }
    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card2 {
                Title(t("تحلیل اشتباهات", "Mistake analysis"))
                if (list.isEmpty()) Text(t("هنوز اشتباهی ثبت نشده.", "No mistakes recorded yet."))
                else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile(t("کل", "Total"), nm(list.size), Modifier.weight(1f))
                        StatTile(t("حل‌نشده", "Unresolved"), nm(list.count { !it.resolved }), Modifier.weight(1f))
                        StatTile(t("نیازمند مرور", "To review"), nm(due), Modifier.weight(1f))
                    }
                    if (top != null) Text(t("پرتکرارترین دلیل: ", "Most frequent cause: ") + cats[top.key.coerceIn(0, 6)] + " (" + nm(top.value) + ")", fontWeight = FontWeight.Medium)
                    val max = (bySubject.firstOrNull()?.value ?: 1).coerceAtLeast(1)
                    bySubject.forEach { e ->
                        Text(e.key.ifBlank { "—" } + " · " + nm(e.value), style = MaterialTheme.typography.bodySmall)
                        LinearProgressIndicator(progress = { e.value.toFloat() / max }, Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)), color = Gold)
                    }
                    if (repeated.isNotEmpty()) {
                        Text(t("اشتباهات تکراری", "Repeated mistakes"), fontWeight = FontWeight.Bold, color = accent())
                        repeated.forEach { Text("• " + it.key + " (" + nm(it.value) + ")", style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
        }
        items(list, key = { it.id }) { m ->
            Card2 {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(m.subject + (if (m.topic.isNotBlank()) " / " + m.topic else ""), fontWeight = FontWeight.Bold)
                        Text(cats[m.category.coerceIn(0, 6)] + " · " + Jal.md(LocalDate.parse(m.date), fa), color = accent(), style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton({ vm.deleteMistake(m) }) { Icon(Icons.Filled.Delete, null) }
                }
                if (m.description.isNotBlank()) Text(m.description)
                if (m.explanation.isNotBlank()) Text(t("علت: ", "Why: ") + m.explanation, style = MaterialTheme.typography.bodySmall)
                if (m.solution.isNotBlank()) Text(t("راه‌حل درست: ", "Correct solution: ") + m.solution, style = MaterialTheme.typography.bodySmall)
                if (m.notes.isNotBlank()) Text(t("یادداشت: ", "Notes: ") + m.notes, style = MaterialTheme.typography.bodySmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(m.resolved, { vm.toggleMistake(m) }); Text(t("رفع شد", "Resolved"))
                }
            }
        }
    }
}

@Composable
fun MistakeDialog(subjects: List<Subject>, topics: List<Topic>, onDismiss: () -> Unit, onSave: (Mistake) -> Unit) {
    var subject by remember { mutableStateOf("") }
    var topic by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var cat by remember { mutableIntStateOf(0) }
    var expl by remember { mutableStateOf("") }
    var sol by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now()) }
    var err by remember { mutableStateOf("") }
    val errMsg = t("درس را وارد کنید", "Enter a subject")
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(t("ثبت اشتباه", "Record mistake")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DateAdjuster(date) { date = it }
                Field(subject, { subject = it }, t("درس", "Subject"))
                if (subjects.isNotEmpty()) ChipRow(subjects.map { it.name }, subjects.indexOfFirst { it.name == subject }) { subject = subjects[it].name }
                Field(topic, { topic = it }, t("مبحث", "Topic"))
                val ts = topics.filter { it.subject == subject }
                if (ts.isNotEmpty()) ChipRow(ts.map { it.name }, ts.indexOfFirst { it.name == topic }) { topic = ts[it].name }
                Field(desc, { desc = it }, t("شرح سؤال", "Question description"), singleLine = false)
                Text(t("نوع اشتباه", "Mistake category"), fontWeight = FontWeight.Medium)
                ChipRow(catNames(), cat) { cat = it }
                Field(expl, { expl = it }, t("توضیح علت", "Explanation"), singleLine = false)
                Field(sol, { sol = it }, t("راه‌حل درست", "Correct solution"), singleLine = false)
                Field(notes, { notes = it }, t("یادداشت شخصی", "Personal notes"), singleLine = false)
                if (err.isNotEmpty()) Text(err, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton({
                if (subject.isBlank()) err = errMsg
                else onSave(Mistake(subject = subject.trim(), topic = topic.trim(), description = desc.trim(), date = date.toString(), category = cat, explanation = expl.trim(), solution = sol.trim(), notes = notes.trim()))
            }) { Text(t("ذخیره", "Save")) }
        },
        dismissButton = { TextButton(onDismiss) { Text(t("انصراف", "Cancel")) } }
    )
}

fun examPct(e: Exam): Double = if (e.total > 0) e.score / e.total * 100.0 else 0.0

@Composable
fun ExamsTab(vm: AppVm, list: List<Exam>) {
    val fa = LocalLang.current == "fa"
    val asc = list.sortedBy { it.date }
    val today = LocalDate.now()
    fun avg(days: Long): String {
        val from = today.minusDays(days).toString()
        val l = list.filter { it.date >= from }
        return if (l.isEmpty()) "—" else String.format(java.util.Locale.US, "%.1f%%", l.map { examPct(it) }.average())
    }
    val bySubject = list.groupBy { it.subject }.mapValues { e -> e.value.map { examPct(it) }.average() }.entries.sortedByDescending { it.value }
    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card2 {
                Title(t("روند نمرات", "Score progression"))
                if (list.size < 2) Text(t("برای نمودار حداقل دو آزمون ثبت کنید.", "Record at least two exams to see a trend."))
                else LineChart(asc.map { examPct(it).toFloat() })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile(t("میانگین هفته", "7-day avg"), digits(avg(7), fa), Modifier.weight(1f))
                    StatTile(t("میانگین ماه", "30-day avg"), digits(avg(30), fa), Modifier.weight(1f))
                }
                bySubject.forEach { e ->
                    Text(e.key.ifBlank { "—" } + " · " + digits(String.format(java.util.Locale.US, "%.1f%%", e.value), fa), style = MaterialTheme.typography.bodySmall)
                    LinearProgressIndicator(progress = { (e.value / 100).toFloat().coerceIn(0f, 1f) }, Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)), color = SkyBlue)
                }
            }
        }
        items(list, key = { it.id }) { e ->
            Card2 {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(e.name, fontWeight = FontWeight.Bold)
                        Text(e.subject + " · " + Jal.md(LocalDate.parse(e.date), fa), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(digits(String.format(java.util.Locale.US, "%.1f%%", examPct(e)), fa), color = accent(), fontWeight = FontWeight.Bold)
                    IconButton({ vm.deleteExam(e) }) { Icon(Icons.Filled.Delete, null) }
                }
                Text(
                    nm(e.score) + "/" + nm(e.total) + " · " + t("درست ", "correct ") + nm(e.correct) + " · " + t("غلط ", "wrong ") + nm(e.wrong) + " · " + t("نزده ", "blank ") + nm(e.unanswered) + " · " + nm(e.durationMin) + t(" دقیقه", " min"),
                    style = MaterialTheme.typography.bodySmall
                )
                if (e.notes.isNotBlank()) Text(e.notes, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun ExamDialog(subjects: List<Subject>, onDismiss: () -> Unit, onSave: (Exam) -> Unit) {
    var name by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now()) }
    var total by remember { mutableStateOf("100") }
    var score by remember { mutableStateOf("") }
    var correct by remember { mutableStateOf("0") }
    var wrong by remember { mutableStateOf("0") }
    var blank by remember { mutableStateOf("0") }
    var dur by remember { mutableStateOf("0") }
    var notes by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    val e1 = t("نام آزمون را وارد کنید", "Enter the exam name")
    val e2 = t("نمره و نمره کل معتبر وارد کنید (نمره ≤ کل)", "Enter a valid score and total (score ≤ total)")
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(t("ثبت آزمون", "Record exam")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(name, { name = it }, t("نام آزمون", "Exam name"))
                Field(subject, { subject = it }, t("درس", "Subject"))
                if (subjects.isNotEmpty()) ChipRow(subjects.map { it.name }, subjects.indexOfFirst { it.name == subject }) { subject = subjects[it].name }
                DateAdjuster(date) { date = it }
                Field(total, { total = it }, t("نمره کل", "Total possible score"), number = true)
                Field(score, { score = it }, t("نمره کسب‌شده", "Obtained score"), number = true)
                Field(correct, { correct = it }, t("پاسخ درست", "Correct answers"), number = true)
                Field(wrong, { wrong = it }, t("پاسخ غلط", "Incorrect answers"), number = true)
                Field(blank, { blank = it }, t("بی‌پاسخ", "Unanswered"), number = true)
                Field(dur, { dur = it }, t("مدت آزمون (دقیقه)", "Duration (min)"), number = true)
                Field(notes, { notes = it }, t("یادداشت / ارزیابی شخصی", "Notes / self-evaluation"), singleLine = false)
                if (err.isNotEmpty()) Text(err, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton({
                val tt = total.replace(',', '.').toDoubleOrNull(); val sc = score.replace(',', '.').toDoubleOrNull()
                if (name.isBlank()) err = e1
                else if (tt == null || sc == null || tt <= 0 || sc < 0 || sc > tt) err = e2
                else onSave(Exam(name = name.trim(), subject = subject.trim(), date = date.toString(), total = tt, score = sc,
                    correct = correct.toIntOrNull() ?: 0, wrong = wrong.toIntOrNull() ?: 0, unanswered = blank.toIntOrNull() ?: 0,
                    durationMin = dur.toIntOrNull() ?: 0, notes = notes.trim()))
            }) { Text(t("ذخیره", "Save")) }
        },
        dismissButton = { TextButton(onDismiss) { Text(t("انصراف", "Cancel")) } }
    )
}
