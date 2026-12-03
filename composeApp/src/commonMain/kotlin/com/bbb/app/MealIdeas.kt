package com.bbb.app

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Meal ideas that fit what's left of the day's calories (and protein), optionally using only
 * ingredients the user has. Each idea is a simple recipe scaled to the target.
 *
 * Nutrition here is an estimate from USDA averages (per 100 g, cooked where it says so), only used to
 * pick and scale ideas. "Use this" sends the amounts through the normal lookup, so what's logged comes
 * from USDA / the label like any other food, with the usual notes.
 */
object MealIdeas {

    /** [lookup] = what the normal search is given ("cooked white rice"); [words] = how a user may list it. */
    data class Ingredient(val key: String, val lookup: String, val per100: Nutrients, val words: List<String>, val pantry: Boolean = false)

    enum class Kind { BREAKFAST, MEAL, SNACK }

    data class Recipe(val name: String, val kind: Kind, val parts: List<Pair<String, Double>>)

    data class Idea(
        val name: String,
        val parts: List<Pair<String, Double>>,       // lookup text → grams (for recipes)
        val saved: SavedMeal? = null,                 // or one of the user's saved meals
        val scale: Double,
        val total: Nutrients,
        val have: List<String> = emptyList(),
        val need: List<String> = emptyList(),
        val score: Double,
        val recipe: RecipeLibrary.Recipe? = null,     // or a real recipe (TheMealDB / Spoonacular)
    ) {
        /** Text for the normal lookup: "150 g chicken breast, 180 g cooked white rice, …". */
        fun asText(): String = when {
            recipe == null -> parts.joinToString(", ") { (lookup, g) -> "${g.roundToInt()} g $lookup" }
            recipe.source == RecipeLibrary.Source.SPOONACULAR -> RecipeLibrary.spoonText(recipe, scale)
            else -> RecipeLibrary.asText(recipe, scale)
        }
    }

    private fun n(kcal: Double, p: Double, c: Double, f: Double) = Nutrients(kcal, p, c, f)

    // USDA FoodData Central (SR Legacy / FNDDS) averages per 100 g
    val INGREDIENTS: Map<String, Ingredient> = listOf(
        Ingredient("chicken", "cooked chicken breast", n(165.0, 31.0, 0.0, 3.6), listOf("chicken")),
        Ingredient("beef", "cooked 90% lean ground beef", n(217.0, 26.1, 0.0, 11.8), listOf("beef", "ground beef", "hamburger")),
        Ingredient("salmon", "cooked salmon", n(206.0, 22.1, 0.0, 12.4), listOf("salmon")),
        Ingredient("tuna", "canned tuna in water", n(116.0, 25.5, 0.0, 0.8), listOf("tuna")),
        Ingredient("shrimp", "cooked shrimp", n(99.0, 24.0, 0.2, 0.3), listOf("shrimp", "prawns")),
        Ingredient("eggs", "eggs", n(143.0, 12.6, 0.7, 9.5), listOf("egg", "eggs")),
        Ingredient("tofu", "firm tofu", n(144.0, 17.3, 2.8, 8.7), listOf("tofu")),
        Ingredient("bacon", "cooked bacon", n(541.0, 37.0, 1.4, 41.8), listOf("bacon")),
        Ingredient("black_beans", "cooked black beans", n(132.0, 8.9, 23.7, 0.5), listOf("black beans", "beans")),
        Ingredient("chickpeas", "cooked chickpeas", n(164.0, 8.9, 27.4, 2.6), listOf("chickpeas", "garbanzo")),
        Ingredient("lentils", "cooked lentils", n(116.0, 9.0, 20.1, 0.4), listOf("lentils", "lentil")),
        Ingredient("white_rice", "cooked white rice", n(130.0, 2.7, 28.2, 0.3), listOf("rice", "white rice")),
        Ingredient("brown_rice", "cooked brown rice", n(123.0, 2.7, 25.6, 1.0), listOf("brown rice", "rice")),
        Ingredient("pasta", "cooked pasta", n(158.0, 5.8, 30.9, 0.9), listOf("pasta", "spaghetti", "noodles", "penne", "macaroni")),
        Ingredient("quinoa", "cooked quinoa", n(120.0, 4.4, 21.3, 1.9), listOf("quinoa")),
        Ingredient("oats", "rolled oats", n(379.0, 13.2, 67.7, 6.5), listOf("oats", "oatmeal")),
        Ingredient("bread", "whole wheat bread", n(252.0, 12.4, 42.7, 3.5), listOf("bread", "toast")),
        Ingredient("tortilla", "flour tortilla", n(312.0, 8.3, 51.6, 8.1), listOf("tortilla", "tortillas", "wrap", "wraps")),
        Ingredient("corn_tortilla", "corn tortillas", n(218.0, 5.7, 44.6, 2.9), listOf("corn tortilla", "corn tortillas", "tortillas")),
        Ingredient("potato", "baked potato", n(93.0, 2.5, 21.2, 0.1), listOf("potato", "potatoes")),
        Ingredient("sweet_potato", "baked sweet potato", n(90.0, 2.0, 20.7, 0.2), listOf("sweet potato", "sweet potatoes")),
        Ingredient("broccoli", "cooked broccoli", n(35.0, 2.4, 7.2, 0.4), listOf("broccoli")),
        Ingredient("spinach", "raw spinach", n(23.0, 2.9, 3.6, 0.4), listOf("spinach")),
        Ingredient("lettuce", "romaine lettuce", n(17.0, 1.2, 3.3, 0.3), listOf("lettuce", "romaine", "salad greens", "greens")),
        Ingredient("tomato", "tomato", n(18.0, 0.9, 3.9, 0.2), listOf("tomato", "tomatoes")),
        Ingredient("pepper", "red bell pepper", n(31.0, 1.0, 6.0, 0.3), listOf("pepper", "peppers", "bell pepper")),
        Ingredient("onion", "onion", n(40.0, 1.1, 9.3, 0.1), listOf("onion", "onions")),
        Ingredient("carrot", "carrots", n(41.0, 0.9, 9.6, 0.2), listOf("carrot", "carrots")),
        Ingredient("cucumber", "cucumber", n(15.0, 0.7, 3.6, 0.1), listOf("cucumber", "cucumbers")),
        Ingredient("green_beans", "cooked green beans", n(35.0, 1.9, 7.9, 0.3), listOf("green beans")),
        Ingredient("peas", "cooked green peas", n(84.0, 5.4, 15.6, 0.2), listOf("peas")),
        Ingredient("corn", "cooked sweet corn", n(96.0, 3.4, 21.0, 1.5), listOf("corn")),
        Ingredient("avocado", "avocado", n(160.0, 2.0, 8.5, 14.7), listOf("avocado", "avocados")),
        Ingredient("banana", "banana", n(89.0, 1.1, 22.8, 0.3), listOf("banana", "bananas")),
        Ingredient("apple", "apple", n(52.0, 0.3, 13.8, 0.2), listOf("apple", "apples")),
        Ingredient("blueberries", "blueberries", n(57.0, 0.7, 14.5, 0.3), listOf("blueberries", "berries")),
        Ingredient("strawberries", "strawberries", n(32.0, 0.7, 7.7, 0.3), listOf("strawberries", "berries")),
        Ingredient("greek_yogurt", "plain nonfat greek yogurt", n(59.0, 10.2, 3.6, 0.4), listOf("yogurt", "greek yogurt")),
        Ingredient("milk", "2% milk", n(50.0, 3.3, 4.8, 2.0), listOf("milk")),
        Ingredient("cottage", "2% cottage cheese", n(84.0, 11.0, 4.3, 2.3), listOf("cottage cheese")),
        Ingredient("cheddar", "cheddar cheese", n(403.0, 24.9, 1.3, 33.1), listOf("cheese", "cheddar")),
        Ingredient("mozzarella", "part skim mozzarella cheese", n(254.0, 24.3, 2.8, 15.9), listOf("cheese", "mozzarella")),
        Ingredient("feta", "feta cheese", n(264.0, 14.2, 4.1, 21.3), listOf("feta", "cheese")),
        Ingredient("peanut_butter", "peanut butter", n(588.0, 25.0, 20.0, 50.0), listOf("peanut butter")),
        Ingredient("almonds", "almonds", n(579.0, 21.2, 21.6, 49.9), listOf("almonds", "nuts")),
        Ingredient("granola", "granola", n(489.0, 13.7, 53.9, 24.3), listOf("granola")),
        Ingredient("hummus", "hummus", n(166.0, 7.9, 14.3, 9.6), listOf("hummus")),
        Ingredient("salsa", "salsa", n(36.0, 1.5, 7.0, 0.2), listOf("salsa")),
        Ingredient("marinara", "marinara sauce", n(50.0, 1.4, 8.0, 1.5), listOf("marinara", "pasta sauce", "tomato sauce")),
        Ingredient("mayo", "mayonnaise", n(680.0, 1.0, 0.6, 75.0), listOf("mayo", "mayonnaise")),
        Ingredient("honey", "honey", n(304.0, 0.3, 82.4, 0.0), listOf("honey"), pantry = true),
        Ingredient("olive_oil", "olive oil", n(884.0, 0.0, 0.0, 100.0), listOf("olive oil", "oil"), pantry = true),
        Ingredient("butter", "butter", n(717.0, 0.9, 0.1, 81.1), listOf("butter"), pantry = true),
    ).associateBy { it.key }

    private val B = Kind.BREAKFAST
    private val M = Kind.MEAL
    private val S = Kind.SNACK

    val RECIPES: List<Recipe> = listOf(
        Recipe("Scrambled eggs on toast", B, listOf("eggs" to 100.0, "bread" to 56.0, "butter" to 5.0)),
        Recipe("Oatmeal with banana & peanut butter", B, listOf("oats" to 40.0, "milk" to 240.0, "banana" to 100.0, "peanut_butter" to 16.0)),
        Recipe("Greek yogurt parfait", B, listOf("greek_yogurt" to 200.0, "granola" to 30.0, "blueberries" to 75.0, "honey" to 10.0)),
        Recipe("Veggie omelette", B, listOf("eggs" to 150.0, "spinach" to 30.0, "pepper" to 40.0, "onion" to 30.0, "cheddar" to 20.0, "olive_oil" to 5.0)),
        Recipe("Avocado toast with egg", B, listOf("bread" to 56.0, "avocado" to 70.0, "eggs" to 50.0)),
        Recipe("Cottage cheese & berries", B, listOf("cottage" to 200.0, "strawberries" to 100.0, "almonds" to 15.0)),
        Recipe("Breakfast burrito", B, listOf("tortilla" to 70.0, "eggs" to 100.0, "black_beans" to 60.0, "cheddar" to 20.0, "salsa" to 30.0)),
        Recipe("Peanut butter banana toast", B, listOf("bread" to 56.0, "peanut_butter" to 32.0, "banana" to 100.0)),
        Recipe("Bacon & eggs", B, listOf("eggs" to 100.0, "bacon" to 16.0, "bread" to 28.0)),
        Recipe("Chicken, rice & broccoli", M, listOf("chicken" to 150.0, "white_rice" to 180.0, "broccoli" to 150.0, "olive_oil" to 5.0)),
        Recipe("Salmon, sweet potato & green beans", M, listOf("salmon" to 140.0, "sweet_potato" to 200.0, "green_beans" to 100.0, "olive_oil" to 5.0)),
        Recipe("Chicken burrito bowl", M, listOf("chicken" to 120.0, "brown_rice" to 150.0, "black_beans" to 80.0, "corn" to 50.0, "salsa" to 50.0, "avocado" to 40.0, "cheddar" to 20.0)),
        Recipe("Tuna salad sandwich", M, listOf("tuna" to 100.0, "mayo" to 15.0, "bread" to 56.0, "lettuce" to 20.0, "tomato" to 40.0)),
        Recipe("Chicken pasta marinara", M, listOf("pasta" to 200.0, "marinara" to 125.0, "chicken" to 100.0, "mozzarella" to 20.0)),
        Recipe("Beef & veggie stir fry", M, listOf("beef" to 120.0, "white_rice" to 150.0, "pepper" to 75.0, "broccoli" to 75.0, "onion" to 40.0, "olive_oil" to 5.0)),
        Recipe("Shrimp tacos", M, listOf("corn_tortilla" to 52.0, "shrimp" to 120.0, "avocado" to 40.0, "lettuce" to 20.0, "salsa" to 40.0)),
        Recipe("Chickpea salad", M, listOf("chickpeas" to 150.0, "cucumber" to 80.0, "tomato" to 80.0, "feta" to 30.0, "olive_oil" to 10.0)),
        Recipe("Lentil & rice bowl", M, listOf("lentils" to 200.0, "brown_rice" to 150.0, "spinach" to 40.0, "olive_oil" to 5.0)),
        Recipe("Tofu stir fry", M, listOf("tofu" to 150.0, "brown_rice" to 150.0, "broccoli" to 100.0, "pepper" to 60.0, "olive_oil" to 10.0)),
        Recipe("Grilled chicken salad", M, listOf("chicken" to 120.0, "lettuce" to 100.0, "tomato" to 60.0, "cucumber" to 60.0, "avocado" to 50.0, "olive_oil" to 10.0)),
        Recipe("Quinoa power bowl", M, listOf("quinoa" to 185.0, "chickpeas" to 100.0, "spinach" to 40.0, "avocado" to 50.0, "feta" to 20.0, "olive_oil" to 5.0)),
        Recipe("Egg fried rice", M, listOf("white_rice" to 200.0, "eggs" to 100.0, "peas" to 60.0, "carrot" to 40.0, "olive_oil" to 10.0)),
        Recipe("Chicken quesadilla", M, listOf("tortilla" to 70.0, "chicken" to 90.0, "cheddar" to 40.0, "pepper" to 40.0, "salsa" to 30.0)),
        Recipe("Salmon rice bowl", M, listOf("salmon" to 120.0, "white_rice" to 150.0, "cucumber" to 50.0, "avocado" to 40.0)),
        Recipe("Bean & cheese burrito", M, listOf("tortilla" to 70.0, "black_beans" to 120.0, "brown_rice" to 80.0, "cheddar" to 30.0, "salsa" to 40.0)),
        Recipe("Loaded baked potato", M, listOf("potato" to 250.0, "black_beans" to 80.0, "cheddar" to 30.0, "greek_yogurt" to 50.0, "salsa" to 30.0)),
        Recipe("Apple & peanut butter", S, listOf("apple" to 180.0, "peanut_butter" to 32.0)),
        Recipe("Hummus & veggies", S, listOf("hummus" to 60.0, "carrot" to 80.0, "cucumber" to 80.0, "pepper" to 60.0)),
        Recipe("Greek yogurt & berries", S, listOf("greek_yogurt" to 170.0, "blueberries" to 75.0)),
        Recipe("Banana & almonds", S, listOf("banana" to 120.0, "almonds" to 28.0)),
    )

    private fun words(s: String) = s.lowercase().split(Regex("[^a-z]+")).filter { it.length > 1 }.map { SearchRank.root(it) }

    /** "chicken, rice and spinach" → the ingredients it names (multi-word ones like "sweet potato" first). */
    fun parseHave(text: String): Set<String> {
        val said = " " + words(text).joinToString(" ") + " "
        if (said.isBlank()) return emptySet()
        return INGREDIENTS.values.filter { ing ->
            ing.words.any { w -> said.contains(" " + words(w).joinToString(" ") + " ") }
        }.map { it.key }.toSet()
    }

    /** Main meals left today by the clock (to split what's left between them). */
    fun mealsLeft(hour: Int): Int = when { hour < 10 -> 3; hour < 15 -> 2; else -> 1 }

    /**
     * Ideas for [targetKcal] (and about [targetProtein] g protein), best first. With [have], only ideas
     * that use something listed, ranked by how little else they need (oil, butter, honey are assumed).
     */
    fun suggest(
        targetKcal: Double, targetProtein: Double, have: Set<String>, hour: Int, saved: List<SavedMeal>, limit: Int = 10,
        library: List<RecipeLibrary.Recipe> = emptyList(), haveItems: List<List<String>> = emptyList(),
    ): List<Idea> {
        if (targetKcal < 50) return emptyList()
        val preferred = when { hour < 11 -> B; targetKcal < 350 -> S; else -> M }
        val out = mutableListOf<Idea>()
        for (r in RECIPES) {
            val base = r.parts.fold(Nutrients.ZERO) { a, (k, g) -> a + INGREDIENTS.getValue(k).per100.forGrams(g) }
            val s = scaleFor(targetKcal, base.kcal)
            val parts = r.parts.map { (k, g) -> k to roundGrams(g * s) }
            val total = parts.fold(Nutrients.ZERO) { a, (k, g) -> a + INGREDIENTS.getValue(k).per100.forGrams(g) }
            val needed = r.parts.map { it.first }.filterNot { INGREDIENTS.getValue(it).pantry }
            val has = needed.filter { it in have }
            if (have.isNotEmpty() && has.isEmpty()) continue
            val need = if (have.isEmpty()) emptyList() else needed.filterNot { it in have }
            var score = fitScore(total, targetKcal, targetProtein) + abs(1 - s) * 6 + need.size * 25
            if (r.kind != preferred) score += 12
            out += Idea(r.name, parts.map { (k, g) -> INGREDIENTS.getValue(k).lookup to g }, null, s, total,
                has.map { label(it) }, need.map { label(it) }, score)
        }
        // real recipes: the share of the recipe that fits ("⅓ of the recipe")
        for (r in library) {
            val share = RecipeLibrary.shareFor(r, targetKcal) ?: continue
            val total = Nutrients(r.total.kcal * share, r.total.protein * share, r.total.carbs * share, r.total.fat * share)
            val (got, need) = if (haveItems.isEmpty()) emptyList<String>() to emptyList() else RecipeLibrary.haveAndNeed(r, haveItems)
            if (haveItems.isNotEmpty() && got.isEmpty()) continue
            var score = fitScore(total, targetKcal, targetProtein) + r.guessedShare * 20
            if (haveItems.isNotEmpty()) score += need.size.toDouble() / (need.size + got.size) * 60 - got.size * 4
            score += when {
                r.isBreakfast -> if (preferred == B) -8.0 else 14.0
                r.isDessert -> if (preferred == S) 4.0 else 22.0
                r.isSide -> if (preferred == M) 8.0 else 0.0
                else -> if (preferred == B) 10.0 else 0.0
            }
            if (r.source == RecipeLibrary.Source.MEALDB && share < 1.0 / 6) score += 4   // a big batch for one meal
            out += Idea(r.name, emptyList(), null, share, total, got, need, score, recipe = r)
        }
        // the user's own saved meals, scaled the same way (exact nutrition from their foods)
        if (have.isEmpty()) for (m in saved) {
            val base = m.totals
            if (base.kcal <= 0) continue
            val s = scaleFor(targetKcal, base.kcal)
            val total = m.items.fold(Nutrients.ZERO) { a, (c, g) -> a + c.per100.forGrams(roundGrams(g * s)) }
            out += Idea(m.name, emptyList(), m, s, total, score = fitScore(total, targetKcal, targetProtein) + abs(1 - s) * 6 - 5)
        }
        return out.sortedBy { it.score }.take(limit)
    }

    /** Portion change to reach the target, kept between half and double so it's still that meal. */
    private fun scaleFor(target: Double, kcal: Double): Double {
        val raw = (target / kcal).coerceIn(0.5, 2.0)
        return (raw * 4).roundToInt() / 4.0
    }

    private fun roundGrams(g: Double): Double = if (g < 20) g.roundToInt().toDouble() else ((g / 5).roundToInt() * 5).toDouble()

    private fun fitScore(t: Nutrients, kcal: Double, protein: Double): Double {
        val off = abs(t.kcal - kcal) / kcal * 100
        val short = if (protein > 0) maxOf(0.0, protein - t.protein) / protein * 30 else 0.0
        return off + short
    }

    private fun label(key: String) = INGREDIENTS.getValue(key).lookup
        .removePrefix("cooked ").removePrefix("raw ").removePrefix("plain nonfat ").removePrefix("canned ")
}
