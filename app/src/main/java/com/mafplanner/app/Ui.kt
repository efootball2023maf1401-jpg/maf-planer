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

val Navy = Color(0xFF0B1F3A)
val Gold = Color(0xFFC9A227)
val SkyBlue = Color(0xFF7FB3E6)

val LocalLang = staticCompositionLocalOf { "fa" }

@Composable fun t(fa: String, en: String): String = if (LocalLang.current == "fa") fa else en
@Composable fun nm(v: Any): String = digits(v.toString(), LocalLang.current == "fa")
@Composable fun accent(): Color = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Gold else Color(0xFF8A6D00)

@Composable fun fmtMin(m: Int): String {
    val h = m / 60; val r = m % 60
    return if (LocalLang.current == "fa") {
        digits(if (h > 0) "$h ساعت و $r دقیقه" else "$r دقیقه")
    } else if (h > 0) "${h}h ${r}m" else "${r}m"
}

private val DarkColors = darkColorScheme(
    primary = Gold, onPrimary = Navy, secondary = SkyBlue, onSecondary = Navy,
    background = Color(0xFF07152B), onBackground = Color(0xFFEAF0F8),
    surface = Color(0xFF0F2747), onSurface = Color(0xFFEAF0F8),
    surfaceVariant = Color(0xFF16345E), onSurfaceVariant = Color(0xFFB8C7DC),
    primaryContainer = Color(0xFF1C3F73), onPrimaryContainer = Gold, outline = Color(0xFF3B5A8A)
)
private val LightColors = lightColorScheme(
    primary = Navy, onPrimary = Color.White, secondary = Color(0xFF2F6FB5), onSecondary = Color.White,
    background = Color(0xFFF5F7FB), onBackground = Navy, surface = Color.White, onSurface = Navy,
    surfaceVariant = Color(0xFFE6ECF6), onSurfaceVariant = Color(0xFF3C4F6B),
    primaryContainer = Color(0xFFFFF3CC), onPrimaryContainer = Color(0xFF5C4600), outline = Color(0xFF8CA0BF)
)

@Composable fun MafTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
}

@Composable fun Card2(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(2.dp)
    ) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = content) }
}

@Composable fun Title(text: String) =
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)

@Composable fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(12.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = accent(), fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable fun Field(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, number: Boolean = false, singleLine: Boolean = true) {
    OutlinedTextField(
        value, onChange, modifier.fillMaxWidth(), label = { Text(label) }, singleLine = singleLine,
        keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Number else KeyboardType.Text)
    )
}

/** Numeric field that keeps its own text while typing and only reports valid numbers. */
@Composable fun NumField(value: Int, label: String, modifier: Modifier = Modifier, onValid: (Int) -> Unit) {
    var txt by remember(value) { mutableStateOf(value.toString()) }
    OutlinedTextField(
        txt, { txt = it; it.toIntOrNull()?.let(onValid) }, modifier, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
    )
}

@Composable fun ChipRow(options: List<String>, selected: Int, enabled: Boolean = true, onSelect: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, o -> FilterChip(selected == i, { onSelect(i) }, label = { Text(o) }, enabled = enabled) }
    }
}

@Composable fun DateAdjuster(date: LocalDate, onChange: (LocalDate) -> Unit) {
    val fa = LocalLang.current == "fa"
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
        IconButton({ onChange(date.minusDays(1)) }) { Icon(Icons.Filled.Remove, null) }
        Text(Jal.full(date, fa), fontWeight = FontWeight.Medium)
        IconButton({ onChange(date.plusDays(1)) }) { Icon(Icons.Filled.Add, null) }
    }
}

@Composable fun BarChart(data: List<Pair<String, Int>>, modifier: Modifier = Modifier) {
    if (data.isEmpty()) return
    var sel by remember(data) { mutableIntStateOf(-1) }
    val gold = Gold
    val max = (data.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
    val hint = if (sel in data.indices) "${data[sel].first}: ${fmtMin(data[sel].second)}" else t("روی ستون‌ها بزنید", "Tap a bar")
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(modifier) {
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Canvas(
                Modifier.fillMaxWidth().height(120.dp).pointerInput(data) {
                    detectTapGestures { o -> sel = ((o.x / size.width) * data.size).toInt().coerceIn(0, data.size - 1) }
                }
            ) {
                val slot = size.width / data.size
                data.forEachIndexed { i, p ->
                    val h = (size.height * p.second / max).coerceAtLeast(4f)
                    drawRoundRect(
                        color = if (i == sel) SkyBlue else gold,
                        topLeft = Offset(i * slot + slot * 0.2f, size.height - h),
                        size = Size(slot * 0.6f, h), cornerRadius = CornerRadius(8f, 8f)
                    )
                }
            }
            Row(Modifier.fillMaxWidth()) {
                data.forEach { Text(it.first, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall) }
            }
        }
    }
}

@Composable fun LineChart(values: List<Float>, modifier: Modifier = Modifier) {
    if (values.isEmpty()) return
    val color = Gold
    val grid = MaterialTheme.colorScheme.outline
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Canvas(modifier.fillMaxWidth().height(120.dp)) {
            drawLine(grid, Offset(0f, size.height), Offset(size.width, size.height), 2f)
            val step = if (values.size > 1) size.width / (values.size - 1) else 0f
            val pts = values.mapIndexed { i, v ->
                Offset(if (values.size > 1) i * step else size.width / 2, size.height - size.height * (v.coerceIn(0f, 100f) / 100f))
            }
            val path = Path()
            pts.forEachIndexed { i, p -> if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y) }
            drawPath(path, color, style = Stroke(width = 6f))
            pts.forEach { drawCircle(color, 8f, it) }
        }
    }
}
