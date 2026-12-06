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

/** The day's label nutrients with % of your target (or % Daily Value): macros, then every vitamin and mineral. */
@Composable
fun NutrientsContent(vm: MainViewModel, modifier: Modifier = Modifier) {
    val entries = vm.dayEntries
    val macros = vm.sum(entries)
    val (totals, counts) = vm.dayMicros(entries)
    val foods = entries.size
    val fromOff = entries.any { it.source.startsWith("Open Food Facts") }
    val manual = entries.count { it.manual }
    val prof = vm.profile.takeIf { it.configured }
    val t = vm.targets
    LazyColumn(
        modifier.fillMaxSize(),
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
                StatRow("Total fat", macros.fat, "g", if (prof != null) t.fat.toDouble() else Micros.DV_FAT, foods, foods, Lofi.Mint)
                StatRow("Total carbs", macros.carbs, "g", if (prof != null) t.carbs.toDouble() else Micros.DV_CARBS, foods, foods, Lofi.Butter)
                StatRow("Protein", macros.protein, "g", if (prof != null) t.protein.toDouble() else Micros.DV_PROTEIN, foods, foods, Lofi.Pink)
            }
        }
        Micros.ALL.groupBy { it.group }.forEach { (group, defs) ->
            item {
                StatGroup(group) {
                    defs.forEach { d ->
                        StatRow(
                            d.label, totals[d.key], d.unit, Micros.target(d.key, prof, if (prof != null) t.calories else null), counts[d.key] ?: 0, foods,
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
                    (if (prof != null)
                        "% is of YOUR daily target: protein, carbs and fat from your plan; vitamins and minerals from the US " +
                            "Dietary Reference Intakes for a ${if (prof.sex == Sex.MALE) "man" else "woman"} aged ${prof.age}; fiber 14 g per " +
                            "1,000 kcal; saturated fat and added sugars under 10% of your calories. "
                    else "% Daily Value uses the FDA Nutrition Facts label values for a 2,000-calorie diet (set up your profile for personal targets). ") +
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
