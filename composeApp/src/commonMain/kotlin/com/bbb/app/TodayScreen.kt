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

/** Galley › Meals: the day's food by meal. Tap a food to change the amount, + to add to a meal. */
@Composable
fun GalleyMeals(vm: MainViewModel, onAdd: () -> Unit) {
    val entries = vm.dayEntries
    val total = vm.sum(entries)
    val targets = vm.targets
    var editing by remember { mutableStateOf<FoodEntry?>(null) }
    var expanded by remember { mutableStateOf(setOf<Long>()) }
    var saving by remember { mutableStateOf<Meal?>(null) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { MealsSummary(total, targets, vm.profile.configured) }
        Meal.entries.forEach { meal ->
            val list = entries.filter { it.meal == meal }
            item(key = "header_${meal.name}") {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(meal.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    if (list.isNotEmpty()) {
                        TextButton(onClick = { saving = meal }) { Text("★ Save meal", style = MaterialTheme.typography.labelMedium, color = Lofi.Lavender) }
                    }
                    Text("${vm.sum(list).kcal.roundToInt()} kcal", style = MaterialTheme.typography.labelLarge, color = Lofi.Peach)
                    IconButton(onClick = { vm.meal = meal; onAdd() }) {
                        Sprite(Sprites.PLUS, Modifier.size(14.dp), tint = Lofi.Peach)
                    }
                }
            }
            if (list.isEmpty()) {
                item(key = "empty_${meal.name}") {
                    Text("Nothing yet · tap + to add", style = MaterialTheme.typography.bodySmall, color = Lofi.Muted, modifier = Modifier.padding(start = 4.dp))
                }
            }
            // grouped meals ("Sandwich") first as one expandable row, then single foods
            list.filter { it.groupId != null }.groupBy { it.groupId!! }.forEach { (gid, members) ->
                item(key = "group_$gid") {
                    val open = expanded.contains(gid)
                    val n = vm.sum(members)
                    FoodRow(
                        name = members.first().groupName ?: "Meal",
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

    saving?.let { meal ->
        val list = entries.filter { it.meal == meal }
        SaveMealDialog(
            meal = meal,
            foods = list,
            startName = list.firstNotNullOfOrNull { it.groupName } ?: meal.label,
            onDismiss = { saving = null },
            onSave = { name -> vm.saveMealFrom(name, list); saving = null },
        )
    }

    editing?.let { e ->
        EditEntryDialog(
            entry = e,
            onDismiss = { editing = null },
            onSave = { g -> vm.updateGrams(e.id, g); editing = null },
            onDelete = { vm.deleteEntry(e.id); editing = null },
        )
    }
}

/** Name what you ate for one meal and keep it as a custom meal (Galley › Add, one tap next time). */
@Composable
private fun SaveMealDialog(meal: Meal, foods: List<FoodEntry>, startName: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf(startName) }
    val n = foods.fold(Nutrients.ZERO) { a, e -> a + e.totals }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Lofi.Panel,
        title = { Text("Save ${meal.label.lowercase()} as a custom meal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Meal name") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodyLarge)
                foods.forEach { e ->
                    Row {
                        Text(e.name, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        Text(if (e.manual) "custom" else "${fmt(e.grams)} g", style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${n.kcal.roundToInt()} kcal", style = MaterialTheme.typography.labelLarge, color = Lofi.Peach)
                    Text("P ${n.protein.roundToInt()}", style = MaterialTheme.typography.labelLarge, color = Lofi.Pink)
                    Text("C ${n.carbs.roundToInt()}", style = MaterialTheme.typography.labelLarge, color = Lofi.Butter)
                    Text("F ${n.fat.roundToInt()}", style = MaterialTheme.typography.labelLarge, color = Lofi.Mint)
                }
                Text("It'll show under Custom meals on the Add tab. Same name = replaces that meal.",
                    style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onSave(name) }) { Text("Save", color = if (name.isNotBlank()) Lofi.Peach else Lofi.Muted) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Lofi.Muted) } },
    )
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
        TextButton(onClick = { vm.date = vm.date.minusDays(1) }) { Text("◀", style = MaterialTheme.typography.titleSmall, color = Lofi.Muted) }
        Text(
            if (label == "TODAY" || label == "YESTERDAY" || label == "TOMORROW") label.lowercase().replaceFirstChar { it.uppercase() } + " · " + vm.date.pretty() else vm.date.pretty(),
            style = MaterialTheme.typography.titleSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).clickable { vm.date = today() },
        )
        TextButton(onClick = { vm.date = vm.date.plusDays(1) }) { Text("▶", style = MaterialTheme.typography.titleSmall, color = Lofi.Muted) }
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

/** One line of the day's totals above the meals. */
@Composable
private fun MealsSummary(total: Nutrients, t: Targets, configured: Boolean) {
    PixelPanel(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${total.kcal.roundToInt()}", style = MaterialTheme.typography.headlineSmall)
            Text(if (configured) " / ${t.calories} kcal" else " kcal", style = MaterialTheme.typography.bodySmall, color = Lofi.Muted,
                modifier = Modifier.weight(1f))
            Text("P ${total.protein.roundToInt()}", style = MaterialTheme.typography.labelMedium, color = Lofi.Pink)
            Text(" · ", style = MaterialTheme.typography.labelMedium, color = Lofi.Muted)
            Text("C ${total.carbs.roundToInt()}", style = MaterialTheme.typography.labelMedium, color = Lofi.Butter)
            Text(" · ", style = MaterialTheme.typography.labelMedium, color = Lofi.Muted)
            Text("F ${total.fat.roundToInt()}", style = MaterialTheme.typography.labelMedium, color = Lofi.Mint)
        }
    }
}
