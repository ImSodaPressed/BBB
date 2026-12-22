package com.bbb.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import kotlinx.coroutines.delay
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CutCornerShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import coil3.compose.AsyncImage
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddScreen(vm: MainViewModel, onIdeas: () -> Unit = {}) {
    val device = LocalDevice.current
    var editingMeal by remember { mutableStateOf<SavedMeal?>(null) }
    var text by rememberSaveable { mutableStateOf("") }
    var barcode by rememberSaveable { mutableStateOf("") }
    var showQuick by remember { mutableStateOf(false) }
    // custom food dialog: a new one (with a starting name) or one being edited
    var customNew by remember { mutableStateOf<String?>(null) }
    var showRecent by rememberSaveable { mutableStateOf(true) }
    var showMeals by rememberSaveable { mutableStateOf(true) }
    var showMine by rememberSaveable { mutableStateOf(true) }
    var query by rememberSaveable { mutableStateOf("") }
    var searchedText by rememberSaveable { mutableStateOf("") }
    val focus = LocalFocusManager.current
    fun runSearch(text: String, exact: Boolean = false) {
        query = text
        searchedText = text
        focus.clearFocus()
        vm.search(text, exact)
    }
    // Type-ahead suggestions from the food/brand dictionary, after a short pause in typing.
    val suggestions by produceState(emptyList<String>(), query, searchedText, vm.spellStatus) {
        value = emptyList()
        if (query.trim().length >= 2 && query != searchedText) {
            delay(200)
            value = vm.suggest(query)
        }
    }

    val typing = query.isNotBlank() && query != searchedText

    // listening that keeps going through pauses until Done
    var listening by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { if (listening) device.stopListening() } }
    fun startListening() {
        text = ""
        listening = true
        device.startListening(
            onText = { text = it },
            onDone = { said -> listening = false; text = said; if (said.isNotBlank()) vm.describe(said) },
            onError = { listening = false; vm.message = it },
        )
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it; vm.live(it) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search or say a food…") },
                leadingIcon = { Sprite(Sprites.SEARCH, Modifier.size(20.dp), tint = Lofi.Muted) },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (vm.searching) {
                            PixelLoader(Modifier.size(26.dp))
                        } else if (query.isNotEmpty()) {
                            IconButton(onClick = { query = ""; searchedText = ""; vm.clearSearch(); vm.live("") }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                        IconButton(onClick = {
                            // speech recognition spells brand names correctly for you
                            device.hearOnce("Say a food or product name", onText = { runSearch(it) }, onError = { vm.message = it })
                        }) {
                            Sprite(Sprites.MIC, Modifier.size(20.dp), tint = Lofi.Peach)
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { runSearch(query) }),
                textStyle = MaterialTheme.typography.bodyLarge,
            )
        }

        if (suggestions.isNotEmpty()) {
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    suggestions.take(4).forEach { s ->
                        AssistChip(
                            onClick = { runSearch(s) },
                            label = { Text(s, style = MaterialTheme.typography.bodyMedium) },
                            leadingIcon = { Sprite(Sprites.SEARCH, Modifier.size(14.dp), tint = Lofi.Muted) },
                        )
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("▸ ADDING TO", style = MaterialTheme.typography.labelLarge, color = Lofi.Muted)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Meal.entries.forEach { m ->
                        FilterChip(
                            selected = vm.meal == m,
                            onClick = { vm.meal = m },
                            label = { Text(m.label, style = MaterialTheme.typography.labelLarge) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Lofi.Peach,
                                selectedLabelColor = Lofi.Night,
                            ),
                        )
                    }
                }
            }
        }

        if (typing && (vm.indexStatus != "ready" || vm.spellStatus != "ready")) {
            item {
                val text = when {
                    vm.indexStatus == "loading" || vm.spellStatus == "loading" -> "Instant search is loading… (first open after an update takes a few seconds)"
                    else -> "Instant search: index ${vm.indexStatus} · dictionary ${vm.spellStatus}. Press search to look online."
                }
                Text(text, style = MaterialTheme.typography.bodySmall, color = if (text.contains("off") || text.contains("error")) Lofi.Red else Lofi.Muted)
            }
        } else if (typing && vm.liveFor == query && vm.liveResults.isEmpty()) {
            item { Text("No instant matches — press search to look online.", style = MaterialTheme.typography.bodySmall, color = Lofi.Muted) }
        }

        if (typing && vm.liveResults.isNotEmpty()) {
            item {
                Column {
                    Text("Instant matches · press search for more", style = MaterialTheme.typography.titleSmall, color = Lofi.Muted)
                    vm.liveMatched?.let {
                        Text("Showing matches for “$it”", style = MaterialTheme.typography.bodySmall, color = Lofi.Mint)
                    }
                }
            }
            itemsIndexed(vm.liveResults, key = { i, c -> "live_${i}_${c.barcode}" }) { _, c ->
                SearchResultRow(c, isPick = vm.isPick(c), onClick = { vm.pickResult(c, typed = query) }, onEdit = { vm.editCustomFood(c) })
            }
        }

        if (!typing) vm.searchedFor?.let { searched ->
            val results = vm.searchResults
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        when {
                            results.isNotEmpty() -> "${results.size} matches" + if (vm.searching) "…" else ""
                            vm.searching -> "Searching…"
                            else -> "No matches for “$searched”"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { query = ""; searchedText = ""; vm.clearSearch() }) { Text("CLOSE", style = MaterialTheme.typography.titleSmall) }
                }
            }
            vm.correctedFrom?.let { typed ->
                item {
                    Column {
                        Text("Showing results for “$searched”", style = MaterialTheme.typography.bodyMedium, color = Lofi.Mint)
                        TextButton(onClick = { runSearch(typed, exact = true) }, contentPadding = PaddingValues(0.dp)) {
                            Text("Search for “$typed” instead", style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
                        }
                    }
                }
            }
            if (results.isEmpty() && !vm.searching) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Try fewer or different words, scan the barcode, or make it yourself from the label.", style = MaterialTheme.typography.bodySmall)
                        PixelButton("+ Make “$searched” a custom food", onClick = { customNew = searched }, color = Lofi.Peach, outlined = true, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            itemsIndexed(results, key = { i, c -> "search_${i}_${c.fdcId}" }) { _, c ->
                SearchResultRow(c, isPick = vm.isPick(c), onClick = { vm.pickResult(c, typed = searchedText) }, onEdit = { vm.editCustomFood(c) })
            }
        }

        item {
            PixelPanel(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Say or type what you're eating", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "e.g. “2 large eggs, a slice of toast and a cup of orange juice for breakfast”",
                        style = MaterialTheme.typography.bodySmall, color = Lofi.Muted,
                    )
                    PixelButton(
                        text = if (listening) "Done · listening…" else "Speak",
                        icon = Sprites.MIC,
                        modifier = Modifier.fillMaxWidth(),
                        color = if (listening) Lofi.Pink else Lofi.Peach,
                        onClick = {
                            if (listening) device.stopListening() else startListening()
                        },
                    )
                    if (listening) {
                        Text("Say the whole meal, pauses are fine. Tap Done when you're finished.",
                            style = MaterialTheme.typography.bodySmall, color = Lofi.Pink)
                    }
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text("What are you eating?") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        textStyle = MaterialTheme.typography.bodyLarge,
                    )
                    PixelButton("Look up nutrition", onClick = { vm.describe(text) }, enabled = text.isNotBlank(), color = Lofi.Mint)
                }
            }
        }

        if (vm.review.isNotEmpty()) {
            item {
                // these foods as one meal ("Sandwich") — named, grouped on Today, and saved for next time
                PixelPanel(Modifier.fillMaxWidth(), fill = Lofi.PanelHi) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(checked = vm.reviewGroupName != null, onCheckedChange = { on ->
                                vm.reviewGroupName = if (on) (vm.reviewGroupName ?: "My meal") else null
                            })
                            Spacer(Modifier.width(10.dp))
                            Text("Group as one meal", style = MaterialTheme.typography.bodyLarge)
                        }
                        vm.reviewGroupName?.let { name ->
                            OutlinedTextField(
                                value = name,
                                onValueChange = { vm.reviewGroupName = it },
                                label = { Text("Meal name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = MaterialTheme.typography.bodyLarge,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Switch(checked = vm.reviewSaveMeal, onCheckedChange = { vm.reviewSaveMeal = it })
                                Spacer(Modifier.width(10.dp))
                                Text("Save to My Meals", style = MaterialTheme.typography.bodyMedium)
                            }
                            MealPhotoPicker(photo = vm.reviewPhoto, onPhoto = { vm.reviewPhoto = it }, onError = { vm.message = it })
                        }
                    }
                }
            }
            item {
                Column {
                    Text("Check before adding", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Nutrition from USDA FoodData Central. Tap the food name to pick a better match, or fix the grams.",
                        style = MaterialTheme.typography.bodySmall, color = Lofi.Muted,
                    )
                }
            }
            itemsIndexed(vm.review) { i, r ->
                ReviewCard(
                    item = r,
                    onSelect = { choice -> vm.selectCandidate(i, choice) },
                    onGrams = { vm.setReviewGrams(i, it) },
                    onRemove = { vm.removeReview(i) },
                    onSplit = { vm.splitReview(i) },
                    onEdit = { vm.editReview(i, it) },
                    onEditPick = { text, c -> vm.editReviewPick(i, text, c) },
                    isPick = { vm.isPick(it) },
                    search = { vm.quickSearch(it) },
                    onPickNew = { c -> vm.useNewCandidate(i, c) },
                )
            }
            item {
                val t = vm.reviewTotal()
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Total: ${t.shortText()}", style = MaterialTheme.typography.bodyLarge, color = Lofi.Peach)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PixelButton("Clear", onClick = { vm.review.clear(); vm.reviewPhoto = null }, outlined = true, color = Lofi.Muted)
                        PixelButton(
                            vm.reviewGroupName?.takeIf { it.isNotBlank() }?.let { "Add $it" } ?: "Add all to ${vm.meal.label}",
                            onClick = { vm.commitReview() },
                            enabled = vm.review.any { it.candidate != null && it.grams != null },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        item {
            PixelButton("Meal ideas that fit your macros", onClick = onIdeas, icon = Sprites.BULB, color = Lofi.Butter, modifier = Modifier.fillMaxWidth())
        }
        item {
            PixelPanel(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Scan a barcode", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Looks the product up in Open Food Facts, then USDA branded foods as a backup.",
                        style = MaterialTheme.typography.bodySmall, color = Lofi.Muted,
                    )
                    PixelButton("Scan barcode", icon = Sprites.CAMERA, onClick = {
                        device.scanBarcode(
                            onCode = { vm.scanned(it) },
                            onError = { vm.message = "Scanner unavailable ($it). You can type the barcode number instead." },
                        )
                    }, modifier = Modifier.fillMaxWidth(), color = Lofi.Lavender)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = barcode,
                            onValueChange = { v -> barcode = v.filter { it.isDigit() } },
                            label = { Text("…or type the number") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            textStyle = MaterialTheme.typography.bodyLarge,
                        )
                        TextButton(onClick = { vm.scanned(barcode) }, enabled = barcode.length >= 6) {
                            Text("LOOK UP", style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelButton("+ Custom food", onClick = { customNew = query.trim() }, color = Lofi.Peach, modifier = Modifier.weight(1f))
                    PixelButton("Quick add", onClick = { showQuick = true }, modifier = Modifier.weight(1f), outlined = true)
                }
                Text(
                    "Can't find it? Custom food saves it from the label so you can search it next time. Quick add logs numbers once.",
                    style = MaterialTheme.typography.bodySmall, color = Lofi.Muted,
                )
            }
        }

        val recents = vm.recentFoods()
        if (recents.isNotEmpty()) {
            item { FoldHeader("RECENT", recents.size, showRecent) { showRecent = !showRecent } }
            if (showRecent) items(recents, key = { "recent_${it.id}" }) { e ->
                FoodCard(
                    name = entryName(e),
                    brand = e.brand,
                    imageUrl = e.imageUrl,
                    per100 = e.per100.takeUnless { e.manual },
                    n = e.totals,
                    amount = if (e.manual) "" else "${fmt(e.grams)} g",
                    onClick = { vm.readd(e) },
                    trailing = { Text("+", style = MaterialTheme.typography.headlineSmall, color = Lofi.Peach) },
                )
            }
        }

        // custom meals: typing filters them; otherwise the most recently used show
        val allMeals = vm.savedMeals.filter { query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) }
        val meals = allMeals.sortedByDescending { it.lastUsed }.take(if (typing) 3 else 20)
        if (meals.isNotEmpty()) {
            item { FoldHeader("CUSTOM MEALS", allMeals.size, showMeals || typing) { showMeals = !showMeals } }
            if (showMeals || typing) items(meals, key = { "meal_${it.id}" }) { m ->
                FoodCard(
                    name = m.name,
                    brand = null,
                    imageUrl = m.photo?.let { photoUri(it) } ?: m.items.firstNotNullOfOrNull { it.first.imageUrl },
                    n = m.totals,
                    amount = "${m.items.size} items",
                    onClick = { vm.addSavedMeal(m) },
                    trailing = {
                        Column(horizontalAlignment = Alignment.End) {
                            Text("+ ADD", style = MaterialTheme.typography.titleSmall, color = Lofi.Peach)
                            TextButton(onClick = { editingMeal = m }) { Text("✎ edit", style = MaterialTheme.typography.labelMedium, color = Lofi.Lavender) }
                        }
                    },
                )
            }
        }

        if (vm.customFoods.isNotEmpty()) {
            item { FoldHeader("MY CUSTOM FOODS", vm.customFoods.size, showMine) { showMine = !showMine } }
            if (showMine) items(vm.customFoods, key = { "mine_${it.name}" }) { c ->
                val serving = c.portions.firstOrNull()
                FoodCard(
                    name = c.name,
                    brand = c.brand,
                    imageUrl = c.imageUrl,
                    per100 = c.per100,
                    n = c.per100.forGrams(serving?.grams ?: 100.0),
                    amount = serving?.label ?: "per 100 g",
                    onClick = { vm.pickCustom(c) },
                    trailing = {
                        Column(horizontalAlignment = Alignment.End) {
                            Text("+ ADD", style = MaterialTheme.typography.titleSmall, color = Lofi.Peach)
                            TextButton(onClick = { vm.editingCustom = c }) { Text("✎ edit", style = MaterialTheme.typography.labelMedium, color = Lofi.Lavender) }
                        }
                    },
                )
            }
        }
    }

    if (customNew != null) {
        CustomFoodDialog(
            initial = null,
            startName = customNew.orEmpty(),
            onDismiss = { customNew = null },
            onSave = { c, addNow ->
                vm.saveCustomFood(c)
                customNew = null
                if (addNow) {
                    vm.pickCustom(c)
                } else {
                    vm.message = "Saved ${c.name} to your custom foods"
                }
            },
            onDelete = null,
        )
    }

    editingMeal?.let { m ->
        EditMealDialog(
            meal = m,
            search = { vm.quickSearch(it) },
            onSave = { vm.updateSavedMeal(it); editingMeal = null },
            onDelete = { vm.deleteSavedMeal(m); editingMeal = null },
            onDismiss = { editingMeal = null },
        )
    }

    if (showQuick) {
        QuickAddDialog(
            onDismiss = { showQuick = false },
            onAdd = { name, n ->
                vm.addManual(name, n)
                showQuick = false
                vm.message = "+1 added to ${vm.meal.label}"
            },
        )
    }
}

/** A tappable food row in a pixel panel: picture, name, details, trailing slot. */
@Composable
fun FoodRow(
    name: String,
    imageUrl: String?,
    subtitle: String,
    onClick: () -> Unit,
    gtin: String? = null,
    extra: (@Composable () -> Unit)? = null,
    per100: Nutrients? = null,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        Modifier
            .fillMaxWidth()
            .pixelBox(fill = Lofi.Panel, pixel = 2.dp)
            .clickable(onClick = onClick)
            .padding(start = 8.dp, top = 8.dp, end = 12.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FoodThumb(name, imageUrl, gtin, per100 = per100)
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Lofi.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            extra?.invoke()
        }
        trailing()
    }
}

@Composable
private fun SearchResultRow(c: FoodCandidate, isPick: Boolean = false, onClick: () -> Unit, onEdit: (() -> Unit)? = null) {
    val branded = c.source.endsWith("Branded") || c.source == "Open Food Facts"
    FoodCard(
        name = c.name,
        brand = c.brand,
        imageUrl = c.imageUrl,
        gtin = c.gtin,
        per100 = c.per100,
        n = c.per100,
        amount = "per 100 g",
        onClick = onClick,
        tag = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isPick) Text("♥ PICK", style = MaterialTheme.typography.labelSmall, color = Lofi.Pink)
                when {
                    c.source == CUSTOM_SOURCE -> Text("✎ CUSTOM", style = MaterialTheme.typography.labelSmall, color = Lofi.Peach)
                    !branded -> Text("◆ GENERIC", style = MaterialTheme.typography.labelSmall, color = Lofi.Mint)
                    c.brand.isNullOrBlank() -> Text("★ BRAND", style = MaterialTheme.typography.labelSmall, color = Lofi.Lavender)
                }
            }
        },
        trailing = {
            if (onEdit != null && c.source == CUSTOM_SOURCE) {
                TextButton(onClick = onEdit) { Text("✎ edit", style = MaterialTheme.typography.labelMedium, color = Lofi.Lavender) }
            }
        },
    )
}

/**
 * Saved-meal editor: rename, change grams, remove foods, add foods (instant matches as you type),
 * or delete the meal.
 */
@Composable
private fun EditMealDialog(
    meal: SavedMeal,
    search: suspend (String) -> List<FoodCandidate>,
    onSave: (SavedMeal) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(meal.name) }
    val items = remember { mutableStateListOf<Pair<FoodCandidate, String>>().apply { addAll(meal.items.map { it.first to fmt(it.second) }) } }
    var adding by remember { mutableStateOf("") }
    var matches by remember { mutableStateOf<List<FoodCandidate>>(emptyList()) }
    var confirmDelete by remember { mutableStateOf(false) }
    LaunchedEffect(adding) {
        if (adding.trim().length < 2) { matches = emptyList(); return@LaunchedEffect }
        delay(150)
        matches = runCatching { search(adding.trim()) }.getOrDefault(emptyList()).take(8)
    }
    val total = items.fold(Nutrients.ZERO) { a, (c, g) -> a + c.per100.forGrams(g.toDoubleOrNull() ?: 0.0) }
    val valid = name.isNotBlank() && items.isNotEmpty() && items.all { (it.second.toDoubleOrNull() ?: 0.0) > 0 }
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        containerColor = Lofi.Panel,
        title = { Text("Edit meal") },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Meal name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Total: ${total.shortText()}", style = MaterialTheme.typography.bodyLarge, color = Lofi.Peach)
                for (i in items.indices) {
                    val (c, g) = items[i]
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FoodThumb(c.name, c.imageUrl, c.gtin, size = 44.dp, per100 = c.per100)
                        Column(Modifier.weight(1f)) {
                            Text(c.name, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                            c.brand?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = Lofi.Lavender) }
                            Text("${c.per100.forGrams(g.toDoubleOrNull() ?: 0.0).kcal.roundToInt()} kcal", style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
                        }
                        OutlinedTextField(
                            value = g,
                            onValueChange = { v -> items[i] = c to v.filter { it.isDigit() || it == '.' }.take(6) },
                            label = { Text("g") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.width(86.dp),
                        )
                        IconButton(onClick = { items.removeAt(i) }) { Icon(Icons.Filled.Close, contentDescription = "Remove ${c.name}") }
                    }
                }
                Text("Add a food", style = MaterialTheme.typography.titleSmall, color = Lofi.Muted)
                OutlinedTextField(value = adding, onValueChange = { adding = it }, placeholder = { Text("e.g. banana") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                matches.forEach { c ->
                    SearchResultRow(c, onClick = {
                        val g = c.portions.firstOrNull { it.label.startsWith("1 serving") && it.grams > 0 }?.grams ?: 100.0
                        items += c to fmt(g)
                        adding = ""
                    })
                }
                TextButton(onClick = { confirmDelete = true }) { Text("DELETE THIS MEAL", color = Lofi.Pink) }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { onSave(meal.copy(name = name.trim(), items = items.map { it.first to it.second.toDouble() })) }) {
                Text("SAVE", color = if (valid) Lofi.Peach else Lofi.Muted)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("CANCEL", color = Lofi.Muted) } },
    )
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = Lofi.Panel,
            title = { Text("Delete “${meal.name}”?") },
            text = { Text("It's removed from My Meals. Meals you already logged stay.") },
            confirmButton = { TextButton(onClick = onDelete) { Text("DELETE", color = Lofi.Pink) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("CANCEL", color = Lofi.Muted) } },
        )
    }
}

/**
 * "Take a photo of this meal": opens the phone's camera app (no camera permission needed), then
 * shows the photo with Retake / Remove. The photo is shrunk before it's kept.
 */
@Composable
private fun MealPhotoPicker(photo: String?, onPhoto: (String?) -> Unit, onError: (String) -> Unit) {
    val device = LocalDevice.current
    fun take() = device.takePhoto(onPath = { onPhoto(it) }, onError = onError)
    if (photo == null) {
        PixelButton("📷 Take a photo of this meal", onClick = { take() }, modifier = Modifier.fillMaxWidth(), outlined = true, color = Lofi.Lavender)
    } else {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AsyncImage(
                model = photoUri(photo),
                contentDescription = "Meal photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(112.dp).clip(CutCornerShape(4.dp)),
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                Text("Meal photo", style = MaterialTheme.typography.bodyLarge)
                PixelButton("Retake", onClick = { take() }, modifier = Modifier.fillMaxWidth(), outlined = true, color = Lofi.Lavender)
                PixelButton("Remove", onClick = { onPhoto(null) }, modifier = Modifier.fillMaxWidth(), outlined = true, color = Lofi.Muted)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReviewCard(
    item: ReviewItem,
    onSelect: (Int) -> Unit,
    onGrams: (String) -> Unit,
    onRemove: () -> Unit,
    onSplit: () -> Unit,
    onEdit: (String) -> Unit,
    onEditPick: (String, FoodCandidate) -> Unit,
    isPick: (FoodCandidate) -> Boolean,
    search: suspend (String) -> List<FoodCandidate>,
    onPickNew: (FoodCandidate) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var editOpen by remember { mutableStateOf(false) }
    PixelPanel(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FoodThumb(item.candidate?.name ?: item.parsed.food, item.candidate?.imageUrl, item.candidate?.gtin, size = 72.dp, per100 = item.candidate?.per100)
                Text("“${item.parsed.original}”", style = MaterialTheme.typography.bodyLarge, color = Lofi.Peach, modifier = Modifier.weight(1f))
                IconButton(onClick = { editOpen = true }) { Icon(Icons.Filled.Edit, contentDescription = "Edit what was said", tint = Lofi.Lavender) }
                IconButton(onClick = onRemove) { Icon(Icons.Filled.Close, contentDescription = "Remove") }
            }
            if (editOpen) {
                var text by remember { mutableStateOf(item.parsed.original) }
                var matches by remember { mutableStateOf<List<FoodCandidate>>(emptyList()) }
                // instant matches as you type, like the search bar (offline; the amount isn't searched)
                LaunchedEffect(text) {
                    delay(150)
                    val food = SpeechParser.parseItem(text.trim())?.food ?: text
                    matches = runCatching { search(food) }.getOrDefault(emptyList()).take(10)
                }
                AlertDialog(
                    onDismissRequest = { editOpen = false },
                    properties = DialogProperties(usePlatformDefaultWidth = false),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    title = { Text("Edit this food") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Fix the amount, brand or food. Tap a match, or LOOK UP to search everything.",
                                style = MaterialTheme.typography.bodyMedium, color = Lofi.Muted)
                            OutlinedTextField(
                                value = text,
                                onValueChange = { text = it },
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = MaterialTheme.typography.bodyLarge,
                                placeholder = { Text("e.g. 1/4 cup great value green beans") },
                            )
                            if (matches.isNotEmpty()) {
                                Text("Instant matches", style = MaterialTheme.typography.titleSmall, color = Lofi.Muted)
                                Column(
                                    Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    matches.forEach { c ->
                                        SearchResultRow(c, isPick = isPick(c), onClick = { editOpen = false; onEditPick(text, c) })
                                    }
                                }
                            } else if (text.trim().length >= 2) {
                                Text("No instant matches. Tap LOOK UP to search online.", style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(enabled = text.isNotBlank(), onClick = { editOpen = false; onEdit(text.trim()) }) {
                            Text("LOOK UP", color = Lofi.Peach)
                        }
                    },
                    dismissButton = { TextButton(onClick = { editOpen = false }) { Text("CANCEL", color = Lofi.Muted) } },
                    containerColor = Lofi.Panel,
                )
            }
            // several foods heard as one: one tap makes a card for each
            item.split?.takeIf { it.size >= 2 }?.let { pieces ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .pixelBox(fill = Lofi.Panel, border = Lofi.Lavender, pixel = 2.dp, shadow = false)
                        .clickable { onSplit() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("More than one food?", style = MaterialTheme.typography.bodyMedium, color = Lofi.Lavender)
                        Text(pieces.joinToString("  +  "), style = MaterialTheme.typography.bodyLarge)
                    }
                    Text("SPLIT ▸", style = MaterialTheme.typography.titleSmall, color = Lofi.Lavender)
                }
            }
            val c = item.candidate
            if (c == null) {
                Text(item.note ?: "No match found.", color = MaterialTheme.colorScheme.error)
            } else {
                // tap to open the full-screen chooser
                Row(
                    Modifier
                        .fillMaxWidth()
                        .pixelBox(fill = Lofi.PanelHi, border = Lofi.Peach, pixel = 2.dp, shadow = false)
                        .clickable { menuOpen = true }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(c.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (!c.brand.isNullOrBlank()) Text(c.brand, style = MaterialTheme.typography.bodyMedium, color = Lofi.Lavender, maxLines = 1)
                    }
                    Text("CHANGE ▸", style = MaterialTheme.typography.titleSmall, color = Lofi.Peach)
                }
                if (menuOpen) {
                    MatchPicker(
                        said = item.parsed.original,
                        candidates = item.candidates,
                        selected = item.selected,
                        search = search,
                        onPick = onSelect,
                        onPickNew = onPickNew,
                        onClose = { menuOpen = false },
                    )
                }
                Text("Per 100 g: ${c.per100.shortText()} · ${c.source}", style = MaterialTheme.typography.bodySmall)
                c.per100.sanityWarning()?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                if (item.portions.isNotEmpty()) {
                    val u = item.parsed.unit
                    val multiplier = if (u == null) item.parsed.qty else 1.0
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item.portions.forEach { p ->
                            val label = if (multiplier != 1.0) "${fmt(multiplier)} × ${p.label}" else p.label
                            AssistChip(
                                onClick = { onGrams(fmt(p.grams * multiplier)) },
                                label = { Text("$label (${fmt(p.grams * multiplier)} g)") },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = item.gramsText,
                    onValueChange = onGrams,
                    label = { Text("Amount (g)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.width(160.dp),
                )
                item.note?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (item.warn) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                item.grams?.let { g ->
                    Text("= ${c.per100.forGrams(g).shortText()}", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/** The amount screen ("nutrition label" look): picture, amount + unit, then a label with the numbers for that amount. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun PortionDialog(
    food: FoodCandidate,
    initialGrams: Double,
    meal: Meal,
    onDismiss: () -> Unit,
    onConfirm: (FoodCandidate, Double) -> Unit,
    targets: Targets? = null,
    onEditCustom: (() -> Unit)? = null,
) {
    val measures = remember(food) { Measures.forFood(food) }
    val start = remember(food) { Measures.startWith(measures, initialGrams) }
    var unit by remember(food) { mutableStateOf(start.first) }
    var qty by remember(food) { mutableStateOf(fmt(start.second)) }
    var editing by remember(food) { mutableStateOf(false) }
    var kcal by remember(food) { mutableStateOf("") }
    var protein by remember(food) { mutableStateOf("") }
    var carbs by remember(food) { mutableStateOf("") }
    var fat by remember(food) { mutableStateOf("") }

    val g = qty.num()?.takeIf { it > 0 }?.let { it * unit.gramsEach }
    val grams = g?.let { fmt(it) }.orEmpty()
    // When correcting, the user types the values for the amount eaten (e.g. one serving from the label).
    val per100 = if (editing && g != null) {
        Nutrients(
            (kcal.num() ?: 0.0) * 100 / g, (protein.num() ?: 0.0) * 100 / g,
            (carbs.num() ?: 0.0) * 100 / g, (fat.num() ?: 0.0) * 100 / g,
        )
    } else food.per100
    val n = g?.let { per100.forGrams(it) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Lofi.Panel,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FoodThumb(food.name, food.imageUrl, food.gtin, size = 104.dp, per100 = food.per100)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(food.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Text(
                        food.source + (food.barcode?.let { " · $it" } ?: ""),
                        style = MaterialTheme.typography.bodySmall, color = Lofi.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onEditCustom != null) {
                    TextButton(onClick = onEditCustom) { Text("✎ Edit this custom food", color = Lofi.Lavender) }
                }
                Text("AMOUNT", style = MaterialTheme.typography.labelLarge, color = Lofi.Muted)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qty,
                        onValueChange = { qty = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleLarge,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.width(110.dp),
                    )
                    Text(unit.name, style = MaterialTheme.typography.titleMedium, color = Lofi.Lavender, modifier = Modifier.weight(1f),
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    measures.forEach { m ->
                        FilterChip(
                            selected = m == unit,
                            onClick = {
                                if (m != unit) {
                                    val now = g
                                    qty = if (m.kind == Measure.Kind.MASS && now != null) fmt(now / m.gramsEach) else "1"
                                    unit = m
                                }
                            },
                            label = { Text(m.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        )
                    }
                }
                if (unit.kind != Measure.Kind.MASS) {
                    Text("1 ${unit.name} = ${fmt(unit.gramsEach)} g · ${unit.source}", style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
                }
                if (measures.none { it.kind != Measure.Kind.MASS }) {
                    Text("No cup, spoon or piece weights listed for this food, so only grams and ounces.",
                        style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
                }

                // the nutrition label for this amount
                Column(
                    Modifier.fillMaxWidth().border(2.dp, Lofi.Cream, RoundedCornerShape(4.dp)).background(Lofi.Night)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text("NUTRITION", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        if (g == null) "enter an amount" else "for $grams g" + if (unit.name != "g") " · ${qty.trim()} ${unit.name}" else "",
                        style = MaterialTheme.typography.bodySmall, color = Lofi.Muted,
                    )
                    Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(5.dp).background(Lofi.Cream))
                    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 2.dp)) {
                        Text("Calories", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                        Text(n?.kcal?.roundToInt()?.toString() ?: "–", style = MaterialTheme.typography.displaySmall, color = Lofi.Peach)
                    }
                    Box(Modifier.fillMaxWidth().height(2.dp).background(Lofi.Line))
                    if (targets != null) {
                        Text("% of your day", style = MaterialTheme.typography.labelSmall, color = Lofi.Muted,
                            modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                    }
                    LabelRow("Protein", n?.protein, targets?.protein, Lofi.Pink)
                    LabelRow("Carbs", n?.carbs, targets?.carbs, Lofi.Butter)
                    LabelRow("Fat", n?.fat, targets?.fat, Lofi.Mint)
                    if (g != null) Micros.summary(Micros.scale(food.extra, g))?.let {
                        Box(Modifier.fillMaxWidth().height(2.dp).background(Lofi.Line))
                        Text(it, style = MaterialTheme.typography.bodySmall, color = Lofi.Muted, modifier = Modifier.padding(top = 4.dp))
                    }
                }
                Text("Per 100 g: ${per100.shortText()}", style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
                per100.sanityWarning()?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = Lofi.Red)
                }
                TextButton(
                    enabled = g != null,
                    onClick = {
                        if (!editing && g != null) {
                            val v = food.per100.forGrams(g)
                            kcal = fmt(v.kcal); protein = fmt(v.protein); carbs = fmt(v.carbs); fat = fmt(v.fat)
                        }
                        editing = !editing
                    },
                ) { Text(if (editing) "✓ Done fixing" else "Fix numbers to match the package label", color = Lofi.Lavender) }
                if (editing) {
                    Text("Enter the numbers for $grams g:", style = MaterialTheme.typography.bodySmall)
                    MacroField("Calories (kcal)", kcal, Lofi.Peach) { kcal = it }
                    MacroField("Protein (g)", protein, Lofi.Pink) { protein = it }
                    MacroField("Carbs (g)", carbs, Lofi.Butter) { carbs = it }
                    MacroField("Fat (g)", fat, Lofi.Mint) { fat = it }
                }
            }
        },
        confirmButton = {
            PixelButton(
                "Add to ${meal.label}" + (n?.let { " · ${it.kcal.roundToInt()} kcal" } ?: ""),
                enabled = g != null,
                onClick = { onConfirm(food.copy(per100 = per100, source = if (editing) "${food.source} (corrected)" else food.source), g!!) },
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Lofi.Muted) } },
    )
}

/** One macro line on the nutrition label: colour square, name, grams, % of today's target. */
@Composable
private fun LabelRow(name: String, grams: Double?, target: Int?, color: androidx.compose.ui.graphics.Color) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 5.dp)) {
            Box(Modifier.size(12.dp).background(color))
            Spacer(Modifier.width(10.dp))
            Text(name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(grams?.let { "${fmtDec(it, if (it < 10) 1 else 0)} g" } ?: "–", style = MaterialTheme.typography.titleMedium, color = color)
            if (target != null && target > 0) {
                Text(
                    grams?.let { "${(it / target * 100).roundToInt()}%" } ?: "",
                    style = MaterialTheme.typography.titleMedium, color = Lofi.Muted,
                    modifier = Modifier.width(56.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End,
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Lofi.Line))
    }
}

/** "▾ RECENT (12)": a section title that folds its list away. */
@Composable
private fun FoldHeader(title: String, count: Int, open: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onToggle).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("${if (open) "▾" else "▸"} $title", style = MaterialTheme.typography.titleMedium, color = Lofi.Muted, modifier = Modifier.weight(1f))
        Text(if (open) "$count · hide" else "$count · show", style = MaterialTheme.typography.labelMedium, color = Lofi.Lavender)
    }
}

/**
 * Make (or edit) a food from its package label: the numbers are for one serving, saved per 100 g
 * with the serving as its first portion, so it shows up in search next time.
 */
@Composable
fun CustomFoodDialog(
    initial: FoodCandidate?,
    startName: String,
    onDismiss: () -> Unit,
    onSave: (FoodCandidate, Boolean) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val p0 = initial?.portions?.firstOrNull()
    val n0 = initial?.let { c -> c.per100.forGrams(p0?.grams ?: 100.0) }
    var name by remember { mutableStateOf(initial?.name ?: startName) }
    var brand by remember { mutableStateOf(initial?.brand.orEmpty()) }
    var serving by remember { mutableStateOf(p0?.label ?: "1 serving") }
    // the serving's weight/volume as on the label, in the unit the label uses
    var unit by remember { mutableStateOf(initial?.servingUnit ?: "g") }
    var amount by remember { mutableStateOf(fmt(initial?.servingAmount ?: p0?.grams ?: 100.0)) }
    var kcal by remember { mutableStateOf(n0?.let { fmt(it.kcal) }.orEmpty()) }
    var protein by remember { mutableStateOf(n0?.let { fmt(it.protein) }.orEmpty()) }
    var carbs by remember { mutableStateOf(n0?.let { fmt(it.carbs) }.orEmpty()) }
    var fat by remember { mutableStateOf(n0?.let { fmt(it.fat) }.orEmpty()) }
    var photo by remember { mutableStateOf(initial?.imageUrl) }
    var scanNote by remember { mutableStateOf<String?>(null) }
    var scanning by remember { mutableStateOf(false) }
    val device = LocalDevice.current
    val g = amount.num()?.takeIf { it > 0 }?.let { it * (NutritionLabel.UNIT_GRAMS[unit] ?: 1.0) }
    val k = kcal.num()?.takeIf { it >= 0 }
    val ok = name.isNotBlank() && g != null && k != null

    // Photo of the Nutrition Facts panel → read on the phone → fill in what was found, leave the rest blank.
    fun scanLabel() = device.takePhoto(
        onPath = { path ->
            scanning = true
            scanNote = null
            device.readText(
                path,
                onLines = { lines ->
                    scanning = false
                    val s = NutritionLabel.parse(lines)
                    if (s.found == 0) {
                        scanNote = "Couldn't find the numbers. Hold the phone straight over the Nutrition Facts panel, in good light, and try again."
                    } else {
                        if (s.servingAmount != null && s.servingUnit != null) {
                            amount = fmt(s.servingAmount); unit = s.servingUnit
                            serving = s.servingLabel ?: "1 serving"
                        } else if (s.servingLabel != null) {
                            serving = s.servingLabel; amount = ""   // e.g. "1 cup" with no weight printed
                        }
                        s.kcal?.let { kcal = fmt(it) }
                        s.protein?.let { protein = fmt(it) }
                        s.carbs?.let { carbs = fmt(it) }
                        s.fat?.let { fat = fmt(it) }
                        val missing = listOfNotNull(
                            "serving weight (g, oz or mL)".takeIf { s.servingGrams == null }, "calories".takeIf { s.kcal == null },
                            "protein".takeIf { s.protein == null }, "carbs".takeIf { s.carbs == null }, "fat".takeIf { s.fat == null },
                        )
                        scanNote = "Read from the label — check each number against the package before saving." +
                            (if (s.per100) " This label gives values per ${s.servingLabel ?: "100 g"}." else "") +
                            (if (s.kcalFromKj) " Calories worked out from kJ (1 kcal = 4.184 kJ)." else "") +
                            (if (missing.isNotEmpty()) " Not found, type it in: ${missing.joinToString(", ")}." else "")
                    }
                },
                onError = { scanning = false; scanNote = it },
            )
        },
        onError = { scanNote = it },
    )
    fun build(): FoodCandidate {
        val f = 100.0 / g!!
        val label = serving.trim().ifBlank { "1 serving" }
        val count = label.substringBefore(' ').num()?.takeIf { it > 0 } ?: 1.0
        return FoodCandidate(
            name = name.trim(), brand = brand.trim().ifBlank { null }, source = CUSTOM_SOURCE,
            per100 = Nutrients(k!! * f, (protein.num() ?: 0.0) * f, (carbs.num() ?: 0.0) * f, (fat.num() ?: 0.0) * f),
            portions = listOf(Portion(label, g, count)),
            imageUrl = photo,
            servingAmount = amount.num(), servingUnit = unit,
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Lofi.Panel,
        title = { Text(if (initial == null) "New custom food" else "Edit custom food") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FoodThumb(name.ifBlank { "food" }, photo, size = 76.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        PixelButton(if (scanning) "Reading label…" else "Scan nutrition label", enabled = !scanning,
                            onClick = { scanLabel() }, color = Lofi.Peach, modifier = Modifier.fillMaxWidth())
                        PixelButton(if (photo == null) "Take food photo" else "Retake food photo",
                            onClick = { device.takePhoto(onPath = { photo = photoUri(it) }, onError = { scanNote = it }) },
                            color = Lofi.Lavender, outlined = true, modifier = Modifier.fillMaxWidth())
                    }
                }
                scanNote?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Lofi.Butter) }
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(brand, { brand = it }, label = { Text("Brand (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("ONE SERVING", style = MaterialTheme.typography.labelLarge, color = Lofi.Muted)
                OutlinedTextField(serving, { serving = it }, label = { Text("Serving (as on the label)") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), placeholder = { Text("1 bar, 2/3 cup, 3 cookies") })
                OutlinedTextField(amount, { amount = it }, label = { Text("Serving weighs (${if (unit == "ml") "mL" else unit})") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("g", "oz", "ml", "fl oz").forEach { u ->
                        FilterChip(selected = unit == u, onClick = { unit = u }, label = { Text(if (u == "ml") "mL" else u) })
                    }
                }
                if (g != null && unit != "g") Text(
                    "= ${fmt(g)} g" + if (unit == "ml" || unit == "fl oz") " (mL counted as grams, like drink labels)" else "",
                    style = MaterialTheme.typography.bodySmall, color = Lofi.Muted,
                )
                Text(
                    "Write the serving like the label does (2 tbsp, 1 cup, 3 cookies) and the app works out tbsp, tsp, cups or one cookie from it.",
                    style = MaterialTheme.typography.bodySmall, color = Lofi.Muted,
                )
                Text("Numbers for that serving, from the label:", style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
                MacroField("Calories (kcal)", kcal, Lofi.Peach) { kcal = it }
                MacroField("Protein (g)", protein, Lofi.Pink) { protein = it }
                MacroField("Carbs (g)", carbs, Lofi.Butter) { carbs = it }
                MacroField("Fat (g)", fat, Lofi.Mint) { fat = it }
                if (ok) build().per100.sanityWarning()?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Lofi.Red) }
                if (onDelete != null) TextButton(onClick = onDelete) { Text("Delete this food", color = Lofi.Red) }
            }
        },
        confirmButton = {
            TextButton(enabled = ok, onClick = { onSave(build(), true) }) { Text("Save & add", color = if (ok) Lofi.Peach else Lofi.Muted) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDismiss) { Text("Cancel", color = Lofi.Muted) }
                TextButton(enabled = ok, onClick = { onSave(build(), false) }) { Text("Save", color = if (ok) Lofi.Lavender else Lofi.Muted) }
            }
        },
    )
}

/** A number field whose label is in its macro's colour. */
@Composable
private fun MacroField(label: String, value: String, color: androidx.compose.ui.graphics.Color, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = onChange,
        label = { Text(label, color = color) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
fun NumberField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun QuickAddDialog(onDismiss: () -> Unit, onAdd: (String, Nutrients) -> Unit) {
    var name by remember { mutableStateOf("") }
    var kcal by remember { mutableStateOf("") }
    var protein by remember { mutableStateOf("") }
    var carbs by remember { mutableStateOf("") }
    var fat by remember { mutableStateOf("") }
    val k = kcal.num()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Quick add") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                NumberField("Calories (kcal)", kcal) { kcal = it }
                NumberField("Protein (g)", protein) { protein = it }
                NumberField("Carbs (g)", carbs) { carbs = it }
                NumberField("Fat (g)", fat) { fat = it }
            }
        },
        confirmButton = {
            TextButton(enabled = k != null && k >= 0, onClick = {
                onAdd(name, Nutrients(k ?: 0.0, protein.num() ?: 0.0, carbs.num() ?: 0.0, fat.num() ?: 0.0))
            }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
