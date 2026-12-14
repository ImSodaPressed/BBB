package com.bbb.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/**
 * Food card (concept H): picture in a square macro border, brand, name + amount, then calories and
 * protein / carbs / fat as coloured numbers. [n] is what's shown (the amount eaten, or per 100 g).
 */
@Composable
fun FoodCard(
    name: String,
    brand: String?,
    imageUrl: String?,
    n: Nutrients,
    amount: String,
    onClick: () -> Unit,
    gtin: String? = null,
    per100: Nutrients? = null,
    tag: (@Composable () -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        Modifier
            .fillMaxWidth()
            .pixelBox(fill = Lofi.Panel, pixel = 2.dp)
            .clickable(onClick = onClick)
            .padding(start = 8.dp, top = 8.dp, end = 10.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(70.dp), contentAlignment = Alignment.Center) {
            MacroFrame(n, Modifier.size(70.dp))
            FoodThumb(name, imageUrl, gtin, size = 56.dp, per100 = per100)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            if (!brand.isNullOrBlank() || tag != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!brand.isNullOrBlank()) {
                        Text(brand.uppercase(), style = MaterialTheme.typography.labelSmall, color = Lofi.Lavender,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    }
                    tag?.invoke()
                }
            }
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (amount.isNotBlank()) Text(amount, style = MaterialTheme.typography.bodySmall, color = Lofi.Muted, maxLines = 1)
            }
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MacroNumber(n.kcal.roundToInt().toString(), " kcal", Lofi.Peach)
                MacroNumber(gramsText(n.protein), "P", Lofi.Pink)
                MacroNumber(gramsText(n.carbs), "C", Lofi.Butter)
                MacroNumber(gramsText(n.fat), "F", Lofi.Mint)
            }
        }
        trailing()
    }
}

private fun gramsText(g: Double) = if (g > 0 && g < 10) fmtDec(g, 1).removeSuffix(".0") else g.roundToInt().toString()

@Composable
private fun MacroNumber(value: String, unit: String, color: Color) {
    Text(
        buildAnnotatedString {
            append(value)
            withStyle(SpanStyle(fontSize = 14.sp)) { append(unit) }
        },
        style = MaterialTheme.typography.titleMedium, color = color, maxLines = 1,
    )
}

/**
 * Square border split by where the calories come from (protein 4, carbs 4, fat 9 kcal per gram),
 * clockwise from the top middle: pink, yellow, green. Grey when there's nothing to split.
 */
@Composable
fun MacroFrame(n: Nutrients, modifier: Modifier = Modifier) {
    val parts = listOf(n.protein * 4 to Lofi.Pink, n.carbs * 4 to Lofi.Butter, n.fat * 9 to Lofi.Mint)
    val total = parts.sumOf { it.first }
    Canvas(modifier) {
        val sw = 5.dp.toPx()
        val i = sw / 2
        val path = Path().apply {
            moveTo(size.width / 2, i)
            lineTo(size.width - i, i)
            lineTo(size.width - i, size.height - i)
            lineTo(i, size.height - i)
            lineTo(i, i)
            close()
        }
        drawPath(path, Lofi.Line, style = Stroke(sw, join = StrokeJoin.Miter))
        if (total <= 0) return@Canvas
        val pm = PathMeasure().apply { setPath(path, false) }
        val len = pm.length
        val gap = 2.dp.toPx()
        var start = 0f
        for ((v, color) in parts) {
            val l = (v / total).toFloat() * len
            if (l > gap * 2) {
                val seg = Path()
                pm.getSegment(start + gap / 2, start + l - gap / 2, seg, true)
                drawPath(seg, color, style = Stroke(sw, cap = StrokeCap.Butt, join = StrokeJoin.Miter))
            }
            start += l
        }
    }
}

/** An entry's name without the "(Brand)" the app adds when logging a brand product. */
fun entryName(e: FoodEntry): String =
    e.brand?.takeIf { it.isNotBlank() && e.name.endsWith(" ($it)") }?.let { e.name.removeSuffix(" ($it)") } ?: e.name
