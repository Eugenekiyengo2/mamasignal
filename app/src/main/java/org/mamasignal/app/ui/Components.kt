@file:OptIn(ExperimentalMaterial3Api::class)

package org.mamasignal.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.mamasignal.app.data.ReadingEntity
import org.mamasignal.core.AlertLevel
import org.mamasignal.core.Ui
import java.text.DateFormat
import java.util.Date

val Green = Color(0xFF1F7F47)
val Amber = Color(0xFF9A6410)
val Red = Color(0xFFC81E2A)

fun AlertLevel.color() = when (this) { AlertLevel.GREEN -> Green; AlertLevel.YELLOW -> Amber; AlertLevel.RED -> Red }
fun AlertLevel.tint() = when (this) { AlertLevel.GREEN -> Color(0xFFE6F4EC); AlertLevel.YELLOW -> Color(0xFFFDF1DC); AlertLevel.RED -> Color(0xFFFDE4E5) }

fun fmtDate(t: Long): String = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(t))
fun fmtTime(t: Long): String = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(t))

/** The MamaSignal mark: mother's head, her arm around the baby, and a signal ring. */
@Composable
fun Logo(size: Int = 36) {
    Canvas(Modifier.size(size.dp)) {
        val s = this.size.width / 120f
        drawRoundRect(Berry, cornerRadius = CornerRadius(28 * s))
        drawCircle(Pink, radius = 15 * s, center = Offset(66 * s, 72 * s), style = Stroke(3 * s))
        drawCircle(Color.White, radius = 11 * s, center = Offset(50 * s, 32 * s))
        val arm = Path().apply {
            moveTo(38 * s, 102 * s)
            cubicTo(28 * s, 74 * s, 38 * s, 52 * s, 60 * s, 50 * s)
            cubicTo(82 * s, 48 * s, 92 * s, 68 * s, 84 * s, 88 * s)
        }
        drawPath(arm, Color.White, style = Stroke(10 * s, cap = StrokeCap.Round))
        drawCircle(Pink, radius = 10 * s, center = Offset(66 * s, 72 * s))
    }
}

/** White top bar with a hairline underneath; the home screen shows the logo, other screens a back arrow. */
@Composable
fun Bar(title: String, onBack: (() -> Unit)? = null, actions: @Composable () -> Unit = {}) {
    Column {
        TopAppBar(
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (onBack == null) Logo(30)
                    Text(title, style = MaterialTheme.typography.titleLarge, color = if (onBack == null) Berry else Ink, maxLines = 1)
                }
            },
            navigationIcon = {
                if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t(Ui.BACK)) }
            },
            actions = { actions() },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.White, titleContentColor = Ink, navigationIconContentColor = Ink, actionIconContentColor = Berry,
            ),
        )
        HorizontalDivider(color = LineColor, thickness = 1.dp)
    }
}

/** A white card with a title, grouping related fields so a long form reads as a few short steps. */
@Composable
fun FormCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(Color.White)
            .border(1.dp, LineColor, MaterialTheme.shapes.medium).padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = Ink)
        content()
    }
}

@Composable
fun LevelBanner(level: AlertLevel, title: String, lines: List<String>, footer: String? = null) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(level.tint()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(title, color = level.color(), fontWeight = FontWeight.Bold, fontSize = 20.sp)
        lines.forEach { Text("• $it") }
        footer?.let { Text(it, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp)) }
    }
}

@Composable
fun Dot(level: AlertLevel, size: Int = 14) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(level.color()))
}

@Composable
fun Pill(text: String, fg: Color, bg: Color) {
    Text(text, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 10.dp, vertical = 4.dp))
}

/** Systolic (berry) and diastolic (grey) over time, with dashed lines at 140 and 90. */
@Composable
fun TrendChart(readings: List<ReadingEntity>) {
    if (readings.size < 2) {
        Text(t(Ui.TREND_NEEDS_TWO), color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    Canvas(Modifier.fillMaxWidth().height(180.dp).padding(vertical = 8.dp)) {
        val lo = 50f
        val hi = maxOf(170f, readings.maxOf { it.systolic } + 10f)
        val w = size.width; val h = size.height
        fun x(i: Int) = w * i / (readings.size - 1).toFloat()
        fun y(v: Float) = h * (1 - (v - lo) / (hi - lo))
        listOf(140f, 90f).forEach {
            drawLine(Red.copy(alpha = .5f), Offset(0f, y(it)), Offset(w, y(it)), 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f)))
        }
        fun series(value: (ReadingEntity) -> Int, color: Color) {
            for (i in 1 until readings.size) {
                drawLine(color, Offset(x(i - 1), y(value(readings[i - 1]).toFloat())), Offset(x(i), y(value(readings[i]).toFloat())), 5f, cap = StrokeCap.Round)
            }
            readings.forEachIndexed { i, r -> drawCircle(AlertLevel.valueOf(r.level).color(), 9f, Offset(x(i), y(value(r).toFloat()))) }
        }
        series({ it.systolic }, Berry)
        series({ it.diastolic }, Color.Gray)
    }
    Text(t(Ui.TREND_LEGEND), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
