package com.bbb.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
fun TodayScreen(vm: MainViewModel, onGoSettings: () -> Unit, onAdd: () -> Unit, onTrain: () -> Unit) {
    val entries = vm.dayEntries
    val total = vm.sum(entries)
    val targets = vm.targets
    var editing by remember { mutableStateOf<FoodEntry?>(null) }
    var showStats by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(setOf<Long>()) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { Header() }
        item { DateRow(vm) }
        if (!vm.profile.configured) {
            item {
                PixelPanel(Modifier.fillMaxWidth(), border = Lofi.Peach) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("NEW GAME", style = MaterialTheme.typography.titleMedium, color = Lofi.Peach)
                        Text("Set up your profile to unlock your daily calorie and macro targets.", style = MaterialTheme.typography.bodyMedium)
                        PixelButton("Open settings", onClick = onGoSettings)
                    }
                }
            }
        }
        item { SummaryCard(total, targets, vm.profile.configured, onStats = { showStats = true }) }
        item { TrainingCard(vm, onTrain) }
        Meal.entries.forEach { meal ->
            val list = entries.filter { it.meal == meal }
            item(key = "header_${meal.name}") {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("▸ ${meal.label.uppercase()}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Text("${vm.sum(list).kcal.roundToInt()} kcal", style = MaterialTheme.typography.labelLarge, color = Lofi.Muted)
                    IconButton(onClick = { vm.meal = meal; onAdd() }) {
                        Sprite(Sprites.PLUS, Modifier.size(16.dp), tint = Lofi.Peach)
                    }
                }
            }
            if (list.isEmpty()) {
                item(key = "empty_${meal.name}") {
                    Text("— empty slot —", style = MaterialTheme.typography.bodySmall, color = Lofi.Border, modifier = Modifier.padding(start = 4.dp))
                }
            }
            // grouped meals ("Sandwich") first as one expandable row, then single foods
            list.filter { it.groupId != null }.groupBy { it.groupId!! }.forEach { (gid, members) ->
                item(key = "group_$gid") {
                    val open = expanded.contains(gid)
                    val n = vm.sum(members)
                    FoodRow(
                        name = "🍽 ${members.first().groupName ?: "Meal"}",
                        imageUrl = members.firstNotNullOfOrNull { it.groupPhoto }?.let { photoUri(it) }
                            ?: members.firstNotNullOfOrNull { it.imageUrl },
                        subtitle = "${members.size} items · P ${fmt(n.protein)} · C ${fmt(n.carbs)} · F ${fmt(n.fat)}  ${if (open) "▲" else "▼"}",
                        onClick = { expanded = if (open) expanded - gid else expanded + gid },
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${n.kcal.roundToInt()}", style = MaterialTheme.typography.titleSmall, color = Lofi.Peach)
                                IconButton(onClick = { vm.deleteGroup(gid) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete meal", tint = Lofi.Muted)
                                }
                            }
                        },
                    )
                }
                if (expanded.contains(gid)) {
                    items(members, key = { it.id }) { e ->
                        val n = e.totals
                        Row(Modifier.padding(start = 24.dp)) {
                            FoodRow(
                                name = e.name,
                                imageUrl = e.imageUrl,
                                per100 = e.per100.takeUnless { e.manual },
                                subtitle = (if (e.manual) "custom" else "${fmt(e.grams)} g") + " · ${n.kcal.roundToInt()} kcal",
                                onClick = { editing = e },
                                trailing = {
                                    IconButton(onClick = { vm.deleteEntry(e.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = Lofi.Muted)
                                    }
                                },
                            )
                        }
                    }
                }
            }
            items(list.filter { it.groupId == null }, key = { it.id }) { e ->
                val n = e.totals
                FoodRow(
                    name = e.name,
                    imageUrl = e.imageUrl,
                    per100 = e.per100.takeUnless { e.manual },
                    subtitle = (if (e.manual) "custom" else "${fmt(e.grams)} g") +
                        " · P ${fmt(n.protein)} · C ${fmt(n.carbs)} · F ${fmt(n.fat)}",
                    onClick = { editing = e },
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${n.kcal.roundToInt()}", style = MaterialTheme.typography.titleSmall, color = Lofi.Peach)
                            IconButton(onClick = { vm.deleteEntry(e.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = Lofi.Muted)
                            }
                        }
                    },
                )
            }
        }
    }

    if (showStats) NutrientsScreen(vm, onClose = { showStats = false })

    editing?.let { e ->
        EditEntryDialog(
            entry = e,
            onDismiss = { editing = null },
            onSave = { g -> vm.updateGrams(e.id, g); editing = null },
            onDelete = { vm.deleteEntry(e.id); editing = null },
        )
    }
}

@Composable
private fun Header() {
    val greeting = when (nowHour()) {
        in 5..11 -> "good morning, commander"
        in 12..16 -> "afternoon, commander"
        in 17..21 -> "evening, commander"
        else -> "midnight snack in orbit?"
    }
    NightBanner {
        Column {
            Text("BROKEBACK BROTHERS", style = MaterialTheme.typography.headlineSmall, color = Lofi.Cream)
            Text("✦ $greeting", style = MaterialTheme.typography.bodyLarge, color = Lofi.Muted)
        }
    }
}

@Composable
fun DateRow(vm: MainViewModel) {
    val today = com.bbb.app.today()
    val label = when (vm.date) {
        today -> "TODAY"
        today.minusDays(1) -> "YESTERDAY"
        today.plusDays(1) -> "TOMORROW"
        else -> vm.date.pretty().uppercase()
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { vm.date = vm.date.minusDays(1) }) { Text("◀", style = MaterialTheme.typography.titleMedium) }
        Text(
            label,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).clickable { vm.date = today() },
        )
        TextButton(onClick = { vm.date = vm.date.plusDays(1) }) { Text("▶", style = MaterialTheme.typography.titleMedium) }
    }
}

@Composable
private fun SummaryCard(total: Nutrients, t: Targets, configured: Boolean, onStats: () -> Unit) {
    PixelPanel(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (configured) {
                val remaining = t.calories - total.kcal.roundToInt()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Sprite(Sprites.HEART, Modifier.size(26.dp), tint = if (remaining >= 0) Lofi.Pink else Lofi.Red)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            if (remaining >= 0) "$remaining kcal left" else "${-remaining} kcal over",
                            style = MaterialTheme.typography.headlineMedium,
                            color = if (remaining >= 0) Lofi.Cream else Lofi.Red,
                        )
                        Text("${total.kcal.roundToInt()} / ${t.calories} eaten", style = MaterialTheme.typography.bodyMedium, color = Lofi.Muted)
                    }
                }
                StatBar("ENERGY", total.kcal, t.calories.toDouble(), "kcal", Lofi.Peach)
                StatBar("PROTEIN", total.protein, t.protein.toDouble(), "g", Lofi.Pink)
                StatBar("CARBS", total.carbs, t.carbs.toDouble(), "g", Lofi.Butter)
                StatBar("FAT", total.fat, t.fat.toDouble(), "g", Lofi.Mint)
                PixelButton("Vitamins & minerals", onClick = onStats, icon = Sprites.HEART, color = Lofi.Lavender, modifier = Modifier.fillMaxWidth())
            } else {
                Text("${total.kcal.roundToInt()} kcal eaten", style = MaterialTheme.typography.headlineMedium)
                Text("Protein ${fmt(total.protein)} g · Carbs ${fmt(total.carbs)} g · Fat ${fmt(total.fat)} g", style = MaterialTheme.typography.bodyMedium)
                PixelButton("Vitamins & minerals", onClick = onStats, icon = Sprites.HEART, color = Lofi.Lavender, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun StatBar(label: String, value: Double, target: Double, unit: String, color: Color) {
    val frac = if (target > 0) (value / target).toFloat() else 0f
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row {
            Text(label, style = MaterialTheme.typography.titleSmall, color = color, modifier = Modifier.weight(1f))
            Text("${value.roundToInt()} / ${target.roundToInt()} $unit", style = MaterialTheme.typography.labelLarge)
        }
        PixelBar(frac, color)
    }
}

@Composable
private fun EditEntryDialog(entry: FoodEntry, onDismiss: () -> Unit, onSave: (Double) -> Unit, onDelete: () -> Unit) {
    var grams by remember(entry.id) { mutableStateOf(fmt(entry.grams)) }
    val g = grams.num()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                FoodThumb(entry.name, entry.imageUrl, size = 140.dp, per100 = entry.per100.takeUnless { entry.manual })
                Text(entry.name, style = MaterialTheme.typography.titleMedium)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Source: ${entry.source}", style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
                if (entry.manual) {
                    Text(entry.totals.shortText(), style = MaterialTheme.typography.bodyLarge)
                } else {
                    Text("Per 100 g: ${entry.per100.shortText()}", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = grams,
                        onValueChange = { grams = it },
                        label = { Text("Amount (g)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        textStyle = MaterialTheme.typography.bodyLarge,
                    )
                    if (g != null) {
                        Text("= ${entry.per100.forGrams(g).shortText()}", style = MaterialTheme.typography.bodyLarge, color = Lofi.Peach)
                        Micros.summary(Micros.scale(entry.extra, g))?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Lofi.Muted) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = entry.manual || (g != null && g > 0),
                onClick = { if (entry.manual) onDismiss() else onSave(g!!) },
            ) { Text("SAVE", style = MaterialTheme.typography.titleSmall) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDelete) { Text("DELETE", color = Lofi.Red, style = MaterialTheme.typography.titleSmall) }
                Spacer(Modifier.width(4.dp))
                TextButton(onClick = onDismiss) { Text("CANCEL", style = MaterialTheme.typography.titleSmall) }
            }
        },
    )
}

/** Today's workouts, calories burned and weigh-in, with a shortcut to the Train tab. */
@Composable
private fun TrainingCard(vm: MainViewModel, onTrain: () -> Unit) {
    val day = vm.date.toString()
    val ws = vm.dayWorkouts
    val weight = vm.weightOn(day)
    val metric = vm.profile.metric
    PixelPanel(Modifier.fillMaxWidth().clickable(onClick = onTrain)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Sprite(Sprites.DUMBBELL, Modifier.size(22.dp), tint = Lofi.Lavender)
                Spacer(Modifier.width(10.dp))
                Text("TRAINING", style = MaterialTheme.typography.titleMedium, color = Lofi.Lavender, modifier = Modifier.weight(1f))
                val burned = ws.sumOf { it.kcal }
                if (burned > 0) Text("${burned.roundToInt()} kcal burned", style = MaterialTheme.typography.labelLarge, color = Lofi.Mint)
            }
            if (ws.isEmpty()) {
                Text("No workout logged. Tap to train or log a run.", style = MaterialTheme.typography.bodyMedium, color = Lofi.Muted)
            } else ws.forEach { w ->
                val parts = buildList {
                    if (w.lifts.isNotEmpty()) add("${w.lifts.size} exercises · ${w.setCount} sets")
                    w.cardio.forEach { add(Exercises.describe(it, metric)) }
                }
                Text("${w.name}: ${parts.joinToString(" · ")}", style = MaterialTheme.typography.bodyMedium)
            }
            weight?.let { Text("Weigh-in: ${weightText(it.kg, metric)}", style = MaterialTheme.typography.bodyMedium, color = Lofi.Butter) }
        }
    }
}
