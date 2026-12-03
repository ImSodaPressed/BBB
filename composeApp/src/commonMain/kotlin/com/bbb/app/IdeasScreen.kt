package com.bbb.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** Meal ideas that fit what's left of today, optionally from ingredients the user has. */
@Composable
fun IdeasScreen(vm: MainViewModel, onUse: () -> Unit) {
    val t = vm.targets
    val eaten = vm.sum(vm.dayEntries)
    val leftKcal = (t.calories - eaten.kcal).coerceAtLeast(0.0)
    val leftProtein = (t.protein - eaten.protein).coerceAtLeast(0.0)
    val hour = if (vm.date == today()) nowHour() else 12
    val mealsLeft = MealIdeas.mealsLeft(hour)
    val perMeal = (leftKcal / mealsLeft).roundToInt()

    var targetText by rememberSaveable { mutableStateOf("") }
    val target = targetText.toDoubleOrNull() ?: perMeal.toDouble()
    val proteinGoal = if (leftKcal > 0) leftProtein * (target / leftKcal).coerceAtMost(1.0) else 0.0
    var haveText by rememberSaveable { mutableStateOf("") }
    val have = remember(haveText) { MealIdeas.parseHave(haveText) }
    val haveItems = remember(haveText) { RecipeLibrary.haveItems(haveText) }
    var shown by rememberSaveable { mutableStateOf(10) }
    val library = vm.recipes + vm.onlineRecipes
    val ideas = remember(target, have, haveItems, proteinGoal, hour, vm.savedMeals, library, shown) {
        MealIdeas.suggest(target, proteinGoal, have, hour, vm.savedMeals, limit = shown, library = library, haveItems = haveItems)
    }

    val device = LocalDevice.current

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            PixelPanel(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Meal ideas", style = MaterialTheme.typography.titleMedium)
                    if (!vm.profile.configured) {
                        Text("Set up your calorie target in Settings to get ideas that fit it.", style = MaterialTheme.typography.bodySmall, color = Lofi.Pink)
                    }
                    Text("Left today: ${leftKcal.roundToInt()} kcal · ${leftProtein.roundToInt()} g protein",
                        style = MaterialTheme.typography.bodyLarge, color = Lofi.Peach)
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = { v -> targetText = v.filter { it.isDigit() }.take(4) },
                        label = { Text("Aim for (kcal)") },
                        placeholder = { Text("$perMeal") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    Text(
                        if (targetText.isBlank()) "What's left, split over ${if (mealsLeft == 1) "your last meal" else "$mealsLeft meals to go"}. Type a number to change it."
                        else "About ${proteinGoal.roundToInt()} g protein for this meal.",
                        style = MaterialTheme.typography.bodySmall, color = Lofi.Muted,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PixelButton("One meal", onClick = { targetText = "" }, outlined = true, color = Lofi.Lavender, modifier = Modifier.weight(1f))
                        PixelButton("All that's left", onClick = { targetText = leftKcal.roundToInt().toString() }, outlined = true, color = Lofi.Lavender, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        item {
            PixelPanel(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("What do you have? (optional)", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = haveText,
                        onValueChange = { haveText = it },
                        placeholder = { Text("e.g. chicken, rice, eggs, spinach") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        PixelButton("Say them", icon = Sprites.MIC, outlined = true, color = Lofi.Lavender, onClick = {
                            device.hearOnce("What ingredients do you have?", onText = { said ->
                                haveText = listOf(haveText.trim(), said).filter { it.isNotBlank() }.joinToString(", ")
                            }, onError = { vm.message = it })
                        })
                        if (haveText.isNotBlank()) PixelButton("Clear", onClick = { haveText = "" }, outlined = true, color = Lofi.Muted)
                    }
                    if (haveText.isNotBlank()) {
                        Text(
                            if (ideas.isEmpty()) "No recipe uses those yet; try simpler words (chicken, rice, eggs)."
                            else "Ideas use: " + haveItems.joinToString(", ") { it.joinToString(" ") } +
                                ". Salt, spices, oil and other seasonings are assumed.",
                            style = MaterialTheme.typography.bodySmall, color = if (ideas.isEmpty()) Lofi.Pink else Lofi.Muted,
                        )
                    }
                    if (vm.profile.spoonKey.isNotBlank()) {
                        PixelButton(
                            if (vm.onlineBusy) "Searching Spoonacular…" else "Search more recipes online",
                            onClick = { vm.searchOnlineRecipes(target, proteinGoal, haveText, hour < 11) },
                            enabled = !vm.onlineBusy && target >= 50, outlined = true, color = Lofi.Lavender,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        vm.onlineNote?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Lofi.Pink) }
                        if (vm.onlineRecipes.isNotEmpty()) Text("${vm.onlineRecipes.size} Spoonacular recipes added to the ideas below.",
                            style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
                    }
                }
            }
        }
        if (target < 50) {
            item { Text("You've reached today's calories. Type a number above to plan anyway.", style = MaterialTheme.typography.bodyMedium, color = Lofi.Muted) }
        } else if (ideas.isEmpty()) {
            item { Text("No ideas use those ingredients yet. Add a few more, like rice, eggs or chicken.", style = MaterialTheme.typography.bodyMedium, color = Lofi.Muted) }
        }
        items(ideas, key = { "idea_${it.recipe?.source}_${it.recipe?.id}_${it.name}_${it.saved?.id}" }) { idea ->
            IdeaCard(idea, onUse = {
                when {
                    idea.saved != null -> vm.reviewSavedMeal(idea.saved, idea.scale)
                    idea.recipe != null -> vm.reviewRecipe(idea.recipe, idea.scale)
                    else -> vm.describe(idea.asText(), groupName = idea.name)
                }
                onUse()
            })
        }
        if (ideas.size >= shown) {
            item {
                PixelButton("More ideas", onClick = { shown += 10 }, outlined = true, color = Lofi.Lavender, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            Text(
                "Recipes and photos: TheMealDB" + (if (vm.onlineRecipes.isNotEmpty()) " and Spoonacular" else "") + ". " +
                    "TheMealDB recipes don't say how many they serve, so ideas give the share of the whole recipe that fits; " +
                    "their calories are estimated from USDA foods for each ingredient line. Use this puts the meal in Check " +
                    "before adding, where you can change any food or amount.",
                style = MaterialTheme.typography.bodySmall, color = Lofi.Muted,
            )
        }
    }
}

@Composable
private fun IdeaCard(idea: MealIdeas.Idea, onUse: () -> Unit) {
    val uri = LocalUriHandler.current
    val r = idea.recipe
    PixelPanel(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                val photo = r?.thumb ?: idea.saved?.photo?.let { photoUri(it) }
                FoodThumb(idea.name, photo, size = if (r != null) 88.dp else 64.dp, per100 = null)
                Column(Modifier.weight(1f)) {
                    Text(idea.name, style = MaterialTheme.typography.bodyLarge)
                    Text("≈ ${idea.total.kcal.roundToInt()} kcal · P ${idea.total.protein.roundToInt()} · C ${idea.total.carbs.roundToInt()} · F ${idea.total.fat.roundToInt()}",
                        style = MaterialTheme.typography.bodyMedium, color = Lofi.Peach)
                    if (idea.saved != null) {
                        Text("Your meal" + if (idea.scale != 1.0) " × ${fmt(idea.scale)}" else "", style = MaterialTheme.typography.labelSmall, color = Lofi.Pink)
                    }
                    if (r != null) {
                        val share = RecipeLibrary.shareText(r, idea.scale)
                        val whole = if (r.source == RecipeLibrary.Source.MEALDB) " · whole recipe ≈ ${r.total.kcal.roundToInt()} kcal"
                            else " · ${r.servings} servings in the recipe"
                        Text("Eat $share$whole", style = MaterialTheme.typography.labelSmall, color = Lofi.Pink)
                        Text(listOf(r.category, r.area, r.source.label).filter { it.isNotBlank() }.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall, color = Lofi.Muted)
                    }
                }
            }
            val lines = when {
                idea.saved != null -> idea.saved.items.map { (c, g) -> "${fmt(if (idea.scale == 1.0) g else g * idea.scale)} g ${c.name}" }
                r != null && r.source == RecipeLibrary.Source.MEALDB -> r.lines.filter { it.grams != null && !it.pantry }
                    .map { "${fmt(roundForCard(it.grams!! * idea.scale))} g ${RecipeLibrary.cleanName(it.name)}" }
                r != null -> r.lines.filterNot { it.pantry }.map { l ->
                    val amt = l.measure.substringBefore(" ").toDoubleOrNull()
                    if (amt == null) l.name else "${fmt(amt * idea.scale)} ${l.measure.substringAfter(" ", "")} ${l.name}".replace("  ", " ")
                }
                else -> idea.parts.map { (lookup, g) -> "${g.roundToInt()} g $lookup" }
            }
            Text(lines.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
            if (idea.have.isNotEmpty()) Text("You have: " + idea.have.distinct().joinToString(", "), style = MaterialTheme.typography.bodySmall, color = Lofi.Mint)
            if (idea.need.isNotEmpty()) Text("Also need: " + idea.need.distinct().joinToString(", "), style = MaterialTheme.typography.bodySmall, color = Lofi.Pink)
            if (r != null && r.guessedShare >= 0.15) {
                Text("Some amounts are guesses (\"a handful\", \"1 knob\"), so calories may be off. Check them before adding.",
                    style = MaterialTheme.typography.bodySmall, color = Lofi.Muted)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (r != null && r.link.isNotBlank()) {
                    PixelButton("How to make it", outlined = true, color = Lofi.Lavender, modifier = Modifier.weight(1f), onClick = {
                        runCatching { uri.openUri(r.link) }
                    })
                }
                PixelButton("Use this ▸", onClick = onUse, modifier = Modifier.weight(1f))
            }
        }
    }
}

private fun roundForCard(g: Double): Double = if (g < 20) Math.round(g).coerceAtLeast(1).toDouble() else (Math.round(g / 5.0) * 5).toDouble()
