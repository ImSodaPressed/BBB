package com.bbb.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import kotlin.math.max
import kotlin.math.min

/** One line: values by day. */
class ChartLine(val label: String, val color: Color, val points: List<Pair<LocalDate, Double>>, val dots: Boolean = true)

/**
 * Pixel-style line chart over days. Lines share one y scale; a dashed zero line is drawn when the
 * range crosses zero (for "change since start" charts).
 */
@Composable
fun DayLineChart(lines: List<ChartLine>, from: LocalDate, to: LocalDate, unitLabel: String, modifier: Modifier = Modifier) {
    val all = lines.flatMap { it.points }.filter { it.first in from..to }
    if (all.isEmpty()) {
        Text("No data yet.", style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
        return
    }
    var lo = all.minOf { it.second }
    var hi = all.maxOf { it.second }
    if (hi - lo < 2) { val mid = (hi + lo) / 2; lo = mid - 1; hi = mid + 1 }
    val pad = (hi - lo) * 0.1
    lo -= pad; hi += pad
    val span = (to.toEpochDays() - from.toEpochDays()).coerceAtLeast(1)

    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text("${fmt(hi)} $unitLabel", style = MaterialTheme.typography.labelSmall, color = Lofi.Muted, modifier = Modifier.weight(1f))
        }
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            val p = 2.dp.toPx()
            fun x(d: LocalDate) = (d.toEpochDays() - from.toEpochDays()).toFloat() / span * (size.width - 4 * p) + 2 * p
            fun y(v: Double) = (size.height - 2 * p) - ((v - lo) / (hi - lo)).toFloat() * (size.height - 4 * p)
            // frame + grid
            drawRect(Lofi.Shadow, Offset.Zero, size)
            for (i in 1..3) drawRect(Lofi.PanelHi, Offset(0f, size.height * i / 4f), Size(size.width, p / 2))
            if (lo < 0 && hi > 0) {
                val zy = y(0.0)
                var xx = 0f
                while (xx < size.width) { drawRect(Lofi.Muted.copy(alpha = 0.6f), Offset(xx, zy), Size(3 * p, p / 1.5f)); xx += 6 * p }
            }
            lines.forEach { line ->
                val pts = line.points.filter { it.first in from..to }.sortedBy { it.first }
                for (i in 1 until pts.size) {
                    val (d0, v0) = pts[i - 1]; val (d1, v1) = pts[i]
                    // chunky line: step along it drawing small squares
                    val x0 = x(d0); val y0 = y(v0); val x1 = x(d1); val y1 = y(v1)
                    val steps = max(1, (max(kotlin.math.abs(x1 - x0), kotlin.math.abs(y1 - y0)) / p).toInt())
                    for (s in 0..steps) {
                        val t = s.toFloat() / steps
                        drawRect(line.color.copy(alpha = 0.85f), Offset(x0 + (x1 - x0) * t - p / 2, y0 + (y1 - y0) * t - p / 2), Size(p, p))
                    }
                }
                if (line.dots) pts.forEach { (d, v) ->
                    drawRect(line.color, Offset(x(d) - 1.5f * p, y(v) - 1.5f * p), Size(3 * p, 3 * p))
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("${fmt(lo)} $unitLabel", style = MaterialTheme.typography.labelSmall, color = Lofi.Muted, modifier = Modifier.weight(1f))
            Text("${from.short()} – ${to.short()}", style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
        }
        if (lines.size > 1 || lines.any { it.label.isNotBlank() }) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                lines.forEach { l ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Canvas(Modifier.size(10.dp)) { drawRect(l.color) }
                        Text(l.label, style = MaterialTheme.typography.labelMedium, color = l.color)
                    }
                }
            }
        }
    }
}

/** 7-day moving average of weigh-ins (smooths out water-weight swings). */
fun movingAverage(points: List<Pair<LocalDate, Double>>, days: Int = 7): List<Pair<LocalDate, Double>> {
    val sorted = points.sortedBy { it.first }
    return sorted.map { (d, _) ->
        val window = sorted.filter { it.first.toEpochDays() in (d.toEpochDays() - days + 1)..d.toEpochDays() }
        d to window.sumOf { it.second } / window.size
    }
}

@Suppress("unused") private fun clamp(v: Float, a: Float, b: Float) = min(max(v, a), b)
