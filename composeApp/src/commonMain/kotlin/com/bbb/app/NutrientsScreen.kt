package com.bbb.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt

/** Full-screen "stats" page: label nutrients for the day with % Daily Value. */
@Composable
fun NutrientsScreen(vm: MainViewModel, onClose: () -> Unit) {
    val entries = vm.dayEntries
    val macros = vm.sum(entries)
    val (totals, counts) = vm.dayMicros(entries)
    val foods = entries.size
    val fromOff = entries.any { it.source.startsWith("Open Food Facts") }
    val manual = entries.count { it.manual }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Lofi.Night).systemBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Sprite(Sprites.HEART, Modifier.size(22.dp), tint = Lofi.Pink)
                Text(
                    "  NUTRIENT STATS",
                    style = MaterialTheme.typography.titleLarge,
                    color = Lofi.Peach,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onClose) { Text("CLOSE", style = MaterialTheme.typography.titleSmall) }
            }
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Text(
                        "${vm.date} · $foods food${if (foods == 1) "" else "s"} logged",
                        style = MaterialTheme.typography.bodyMedium, color = Lofi.Muted,
                    )
                }
                if (foods == 0) {
                    item { Text("Nothing logged yet for this day.", style = MaterialTheme.typography.bodyLarge) }
                    return@LazyColumn
                }
                item {
                    StatGroup("MACROS") {
                        StatRow("Total fat", macros.fat, "g", Micros.DV_FAT, foods, foods, Lofi.Mint)
                        StatRow("Total carbs", macros.carbs, "g", Micros.DV_CARBS, foods, foods, Lofi.Butter)
                        StatRow("Protein", macros.protein, "g", Micros.DV_PROTEIN, foods, foods, Lofi.Pink)
                    }
                }
                Micros.ALL.groupBy { it.group }.forEach { (group, defs) ->
                    item {
                        StatGroup(group) {
                            defs.forEach { d ->
                                StatRow(
                                    d.label, totals[d.key], d.unit, d.dv, counts[d.key] ?: 0, foods,
                                    if (group.startsWith("VITAMINS")) Lofi.Lavender else Lofi.Peach,
                                    limit = d.key in setOf("satfat", "chol", "sodium", "addsugar"),
                                )
                            }
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "% Daily Value uses the FDA Nutrition Facts label values for a 2,000-calorie diet. " +
                                "Bars for sodium, saturated fat, cholesterol and added sugars are limits — staying under 100% is the goal.",
                            style = MaterialTheme.typography.bodySmall, color = Lofi.Muted,
                        )
                        Text(
                            "Totals only count foods that list that nutrient. “x of y foods” shows how complete each number is" +
                                (if (manual > 0) "; quick-add entries have no vitamin data" else "") + ".",
                            style = MaterialTheme.typography.bodySmall, color = Lofi.Muted,
                        )
                        if (fromOff) {
                            Text(
                                "Some foods come from Open Food Facts, which is user-entered — check the package if a number looks off.",
                                style = MaterialTheme.typography.bodySmall, color = Lofi.Muted,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatGroup(title: String, content: @Composable () -> Unit) {
    PixelPanel(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("▸ $title", style = MaterialTheme.typography.titleMedium, color = Lofi.Peach)
            content()
        }
    }
}

@Composable
private fun StatRow(
    label: String,
    value: Double?,
    unit: String,
    dv: Double?,
    covered: Int,
    total: Int,
    color: Color,
    limit: Boolean = false,
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            if (value == null || covered == 0) {
                Text("no data", style = MaterialTheme.typography.bodyMedium, color = Lofi.Border)
            } else {
                Text(Micros.format(value, unit), style = MaterialTheme.typography.bodyLarge)
                if (dv != null) {
                    val pct = (value / dv * 100).roundToInt()
                    Text(
                        "  $pct%",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (limit && pct > 100) Lofi.Red else color,
                    )
                }
            }
        }
        if (value != null && covered > 0 && dv != null) {
            PixelBar((value / dv).toFloat(), if (limit) Lofi.Peach else color, segments = 25)
        }
        if (covered in 1 until total) {
            Text("from $covered of $total foods", style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
        }
    }
}
