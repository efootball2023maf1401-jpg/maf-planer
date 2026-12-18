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
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

@Composable
fun SubScreen(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) }
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
fun MoreScreen(go: (String) -> Unit) {
    val items = listOf(
        Triple("subjects", Icons.Filled.School, t("درس‌ها و مباحث", "Subjects & topics")),
        Triple("goals", Icons.Filled.Flag, t("اهداف شخصی", "Personal goals")),
        Triple("history", Icons.Filled.BarChart, t("آمار و تاریخچه جلسات", "Statistics & sessions")),
        Triple("maf", Icons.Filled.Description, t("ورود / خروج فایل MAF", "MAF import / export")),
        Triple("settings", Icons.Filled.Settings, t("تنظیمات", "Settings"))
    )
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.forEach { (route, icon, label) ->
            Card(Modifier.fillMaxWidth().clickable { go(route) }, shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, null, tint = accent()); Spacer(Modifier.width(14.dp)); Text(label, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
fun SubjectsScreen(vm: AppVm, onBack: () -> Unit) {
    val subjects by vm.subjects.collectAsState()
    val topics by vm.topics.collectAsState()
    var name by remember { mutableStateOf("") }
    SubScreen(t("درس‌ها و مباحث", "Subjects & topics"), onBack) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { Field(name, { name = it }, t("درس جدید", "New subject")) }
            IconButton({ vm.addSubject(name); name = "" }) { Icon(Icons.Filled.Add, null) }
        }
        subjects.forEach { s ->
            var tn by remember(s.id) { mutableStateOf("") }
            Card2 {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(s.name, Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    IconButton({ vm.deleteSubject(s) }) { Icon(Icons.Filled.Delete, null) }
                }
                topics.filter { it.subject == s.name }.forEach { tp ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("• " + tp.name, Modifier.weight(1f))
                        IconButton({ vm.deleteTopic(tp) }) { Icon(Icons.Filled.Close, null) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { Field(tn, { tn = it }, t("مبحث جدید", "New topic")) }
                    IconButton({ vm.addTopic(s.name, tn); tn = "" }) { Icon(Icons.Filled.Add, null) }
                }
            }
        }
    }
}

@Composable
fun GoalsScreen(vm: AppVm, onBack: () -> Unit) {
    val goals by vm.goals.collectAsState()
    var title by remember { mutableStateOf("") }
    SubScreen(t("اهداف شخصی", "Personal goals"), onBack) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { Field(title, { title = it }, t("هدف جدید", "New goal")) }
            IconButton({ vm.addGoal(title); title = "" }) { Icon(Icons.Filled.Add, null) }
        }
        goals.forEach { g ->
            Card2 {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(g.done, { vm.toggleGoal(g) })
                    Text(g.title, Modifier.weight(1f))
                    IconButton({ vm.deleteGoal(g) }) { Icon(Icons.Filled.Delete, null) }
                }
            }
        }
    }
}

@Composable
fun HistoryScreen(vm: AppVm, onBack: () -> Unit) {
    val fa = LocalLang.current == "fa"
    val ctx = LocalContext.current
    val sessions by vm.sessions.collectAsState()
    var off by remember { mutableIntStateOf(0) }
    var msg by remember { mutableStateOf("") }
    val okMsg = t("فایل CSV ذخیره شد", "CSV saved")
    val failMsg = t("ذخیره‌سازی ناموفق بود", "Could not save the file")
    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            msg = try {
                val sb = StringBuilder("\uFEFFdate,start_millis,subject,type,duration_sec,productive\n")
                sessions.forEach { sb.append("${it.date},${it.startMillis},\"${it.subject.replace("\"", "\"\"")}\",${it.type},${it.durationSec},${it.productive}\n") }
                ctx.contentResolver.openOutputStream(uri)?.use { it.write(sb.toString().toByteArray(Charsets.UTF_8)) }
                okMsg
            } catch (e: Exception) { failMsg }
        }
    }
    val today = LocalDate.now()
    val ws = weekStart(today).minusWeeks(off.toLong())
    val pws = ws.minusWeeks(1)
    val byDate = minutesByDate(sessions)
    fun weekSum(s: LocalDate) = (0..6).sumOf { byDate[s.plusDays(it.toLong()).toString()] ?: 0 }
    val chart = (0..6).map { Jal.short(ws.plusDays(it.toLong()), fa) to (byDate[ws.plusDays(it.toLong()).toString()] ?: 0) }
    val inWeek = sessions.filter { it.date >= ws.toString() && it.date <= ws.plusDays(6).toString() }
    val bySubject = inWeek.groupBy { it.subject.ifBlank { t("بدون درس", "No subject") } }.mapValues { e -> (e.value.sumOf { it.durationSec } / 60).toInt() }.entries.sortedByDescending { it.value }
    val month = (0..29).sumOf { byDate[today.minusDays(it.toLong()).toString()] ?: 0 }
    val eff = inWeek.filter { it.productive }.sumOf { it.durationSec } / 60
    val daysStudied = (0..6).count { (byDate[ws.plusDays(it.toLong()).toString()] ?: 0) > 0 }

    SubScreen(t("آمار و تاریخچه", "Statistics & sessions"), onBack) {
        Card2 {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                IconButton({ off++ }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, null) }
                Text(Jal.md(ws, fa) + " – " + Jal.md(ws.plusDays(6), fa), fontWeight = FontWeight.Bold)
                IconButton({ if (off > 0) off-- }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) }
            }
            BarChart(chart)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile(t("این هفته", "This week"), fmtMin(weekSum(ws)), Modifier.weight(1f))
                StatTile(t("هفته قبل", "Previous week"), fmtMin(weekSum(pws)), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile(t("مفید (هفته)", "Effective"), fmtMin(eff.toInt()), Modifier.weight(1f))
                StatTile(t("۳۰ روز اخیر", "Last 30 days"), fmtMin(month), Modifier.weight(1f))
                StatTile(t("روزهای فعال", "Active days"), nm(daysStudied) + "/" + nm(7), Modifier.weight(1f))
            }
        }
        Card2 {
            Title(t("توزیع دروس (هفته)", "Subject distribution (week)"))
            if (bySubject.isEmpty()) Text(t("جلسه‌ای ثبت نشده.", "No sessions recorded."))
            val max = (bySubject.firstOrNull()?.value ?: 1).coerceAtLeast(1)
            bySubject.forEach { e ->
                Text(e.key + " · " + fmtMin(e.value), style = MaterialTheme.typography.bodySmall)
                LinearProgressIndicator(progress = { e.value.toFloat() / max }, Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)), color = Gold)
            }
        }
        OutlinedButton({ csvLauncher.launch("maf-sessions.csv") }, Modifier.fillMaxWidth()) { Text(t("خروجی CSV جلسات", "Export sessions as CSV")) }
        if (msg.isNotEmpty()) Text(msg, color = accent())
        Title(t("جلسات اخیر", "Recent sessions"))
        sessions.take(50).forEach { s ->
            Card2 {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text((s.subject.ifBlank { t("بدون درس", "No subject") }) + " · " + fmtMin((s.durationSec / 60).toInt().coerceAtLeast(if (s.durationSec > 0) 1 else 0)), fontWeight = FontWeight.Medium)
                        Text(Jal.md(LocalDate.parse(s.date), fa) + " · " + s.type, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(if (s.productive) t("مفید", "Productive") else t("غیرمفید", "Unproductive"), style = MaterialTheme.typography.labelSmall)
                    Switch(s.productive, { vm.toggleProductive(s) })
                    IconButton({ vm.deleteSession(s) }) { Icon(Icons.Filled.Delete, null) }
                }
            }
        }
    }
}

@Composable
fun MafScreen(vm: AppVm, onBack: () -> Unit, onImported: () -> Unit) {
    val fa = LocalLang.current == "fa"
    val ctx = LocalContext.current
    val tasks by vm.tasks.collectAsState()
    var parsed by remember { mutableStateOf<MafResult?>(null) }
    var msg by remember { mutableStateOf("") }
    var off by remember { mutableIntStateOf(0) }
    val ws = weekStart(LocalDate.now()).plusWeeks(off.toLong())
    val readFail = t("خواندن فایل ممکن نشد", "Could not read the file")
    val tooBig = t("فایل بیش از حد بزرگ است", "File is too large")
    val exported = t("فایل MAF ذخیره شد", "MAF file saved")
    val failMsg = t("ذخیره‌سازی ناموفق بود", "Could not save the file")

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes == null) msg = readFail
                else if (bytes.size > 1_000_000) msg = tooBig
                else { parsed = Maf.parse(String(bytes, Charsets.UTF_8)); msg = "" }
            } catch (e: Exception) { msg = readFail }
        }
    }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) {
            msg = try {
                val text = Maf.export(ws, vm.weekTasks(ws))
                ctx.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                exported
            } catch (e: Exception) { failMsg }
        }
    }

    SubScreen(t("فایل MAF", "MAF files"), onBack) {
        Card2 {
            Title(t("ورود برنامه هفتگی", "Import weekly schedule"))
            Text(t("فایل .maf را انتخاب کنید؛ قبل از ورود، پیش‌نمایش نمایش داده می‌شود. کارهای موجود هرگز بازنویسی نمی‌شوند.", "Pick a .maf file. A preview is shown before anything is imported. Existing tasks are never overwritten."), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button({ picker.launch(arrayOf("*/*")) }, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Navy)) { Text(t("انتخاب فایل", "Choose file")) }
        }
        Card2 {
            Title(t("خروجی برنامه هفتگی", "Export weekly schedule"))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                IconButton({ off-- }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, null) }
                Text(Jal.md(ws, fa) + " – " + Jal.md(ws.plusDays(6), fa) + " (" + nm(tasks.count { it.date >= ws.toString() && it.date <= ws.plusDays(6).toString() }) + ")", fontWeight = FontWeight.Bold)
                IconButton({ off++ }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) }
            }
            Button({ saver.launch("MAF-$ws.maf") }) { Text(t("ذخیره به‌صورت .maf", "Save as .maf")) }
        }
        if (msg.isNotEmpty()) Text(msg, color = accent(), fontWeight = FontWeight.Medium)
    }

    val p = parsed
    if (p != null) {
        AlertDialog(
            onDismissRequest = { parsed = null },
            title = { Text(if (p is MafResult.Ok) t("پیش‌نمایش برنامه", "Schedule preview") else t("فایل نامعتبر", "Invalid file")) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    when (p) {
                        is MafResult.Error -> p.problems.forEach { Text("• $it", color = MaterialTheme.colorScheme.error) }
                        is MafResult.Ok -> {
                            Text(Jal.md(p.week.start, fa) + " – " + Jal.md(p.week.end, fa) + " · " + nm(p.week.tasks.size) + t(" کار", " tasks"), fontWeight = FontWeight.Bold)
                            val existing = tasks.count { it.date >= p.week.start.toString() && it.date <= p.week.end.toString() }
                            if (existing > 0) Text(t("این هفته ${digits(existing.toString())} کار دارد؛ همه حفظ می‌شوند و کارهای جدید افزوده می‌شوند.", "This week already has $existing tasks; they are kept and the imported tasks are added."), color = accent())
                            p.warnings.forEach { Text("⚠ $it", style = MaterialTheme.typography.bodySmall) }
                            p.week.tasks.groupBy { it.date }.toSortedMap().forEach { (d, list) ->
                                Text(Jal.full(d, fa), fontWeight = FontWeight.Bold, color = accent())
                                list.sortedBy { it.startTime }.forEach {
                                    Text(digits(it.startTime, fa) + " · " + (if (it.isBreak) t("استراحت", "Break") else it.subject + (if (it.topic.isNotBlank()) " / " + it.topic else "")) + " · " + fmtMin(it.durationMinutes), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (p is MafResult.Ok) TextButton({ vm.importWeek(p.week); parsed = null; onImported() }) { Text(t("وارد کن و فعال کن", "Import & activate")) }
                else TextButton({ parsed = null }) { Text(t("بستن", "Close")) }
            },
            dismissButton = { if (p is MafResult.Ok) TextButton({ parsed = null }) { Text(t("انصراف", "Cancel")) } }
        )
    }
}

@Composable
fun SettingsScreen(vm: AppVm, onBack: () -> Unit) {
    val lang by vm.lang.collectAsState()
    val theme by vm.theme.collectAsState()
    SubScreen(t("تنظیمات", "Settings"), onBack) {
        Card2 {
            Title(t("زبان", "Language"))
            ChipRow(listOf("فارسی", "English"), if (lang == "fa") 0 else 1) { vm.setLang(if (it == 0) "fa" else "en") }
        }
        Card2 {
            Title(t("پوسته", "Theme"))
            ChipRow(listOf(t("سیستم", "System"), t("روشن", "Light"), t("تیره", "Dark")), theme) { vm.setTheme(it) }
        }
    }
}

@Composable
fun App(vm: AppVm = viewModel()) {
    val lang by vm.lang.collectAsState()
    val theme by vm.theme.collectAsState()
    val dark = when (theme) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
    CompositionLocalProvider(
        LocalLang provides lang,
        androidx.compose.ui.platform.LocalLayoutDirection provides (if (lang == "fa") LayoutDirection.Rtl else LayoutDirection.Ltr)
    ) {
        MafTheme(dark) { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Root(vm) } }
    }
}

@Composable
fun Root(vm: AppVm) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val ctx = LocalContext.current
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            perm.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val timer by vm.timer.collectAsState()
    LaunchedEffect(timer.running) { while (timer.running) { vm.tick(); delay(250) } }

    val tops = listOf(
        Triple("home", Icons.Filled.Home, t("خانه", "Home")),
        Triple("planner", Icons.Filled.DateRange, t("برنامه", "Planner")),
        Triple("timer", Icons.Filled.Timer, t("تایمر", "Timer")),
        Triple("review", Icons.Filled.Assessment, t("مرور", "Review")),
        Triple("more", Icons.Filled.MoreHoriz, t("بیشتر", "More"))
    )
    val topRoutes = tops.map { it.first }
    val go: (String) -> Unit = { r ->
        nav.navigate(r) {
            launchSingleTop = true
            if (r in topRoutes) { popUpTo("home") { saveState = true }; restoreState = true }
        }
    }
    val back: () -> Unit = { nav.popBackStack() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (route in topRoutes) NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                tops.forEach { (r, icon, label) ->
                    NavigationBarItem(route == r, { go(r) }, icon = { Icon(icon, null) }, label = { Text(label, style = MaterialTheme.typography.labelSmall) })
                }
            }
        }
    ) { pad ->
        NavHost(nav, "home", Modifier.padding(pad)) {
            composable("home") { HomeScreen(vm, go) }
            composable("planner") { PlannerScreen(vm) }
            composable("timer") { TimerScreen(vm) }
            composable("review") { ReviewScreen(vm) }
            composable("more") { MoreScreen(go) }
            composable("subjects") { SubjectsScreen(vm, back) }
            composable("goals") { GoalsScreen(vm, back) }
            composable("history") { HistoryScreen(vm, back) }
            composable("settings") { SettingsScreen(vm, back) }
            composable("maf") { MafScreen(vm, back) { go("planner") } }
        }
    }
}
