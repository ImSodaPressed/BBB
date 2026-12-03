package com.bbb.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.bbb.json.JSONArray
import com.bbb.json.JSONObject

/**
 * Real recipes with photos for meal ideas.
 *
 *  - Built in: every TheMealDB recipe we could estimate (assets/meals.json.gz, made by
 *    tools/build_meals.py). Each ingredient line was weighed and matched to a USDA SR Legacy food,
 *    so the whole recipe has a calorie / macro total. TheMealDB gives no serving count, so the app
 *    suggests a share of the recipe ("about ⅓") that fits the calories asked for.
 *  - Online (optional): Spoonacular, with the user's own free key. Its nutrition is per serving.
 */
object RecipeLibrary {

    /** One ingredient line. [grams]/[kcal] are null when the line had no amount ("to taste"). */
    data class Line(
        val name: String, val measure: String, val grams: Double?, val usda: String?, val kcal: Double?,
        val guessed: Boolean,
        val per100: Nutrients? = null,   // the USDA food's values per 100 g
        val fdcId: Long? = null,
        val how: String = "",            // where the grams came from ("tbsp (USDA density)")
    ) {
        /** Seasonings and other lines that barely change the total (salt, a bay leaf, water). */
        val pantry: Boolean get() = kcal == null || kcal < 15.0
    }

    data class Recipe(
        val id: String,
        val name: String,
        val category: String,
        val area: String,
        val image: String,
        val total: Nutrients,          // whole recipe (TheMealDB) or one serving (Spoonacular)
        val lines: List<Line>,
        val guessedShare: Double,      // part of the calories that came from a guessed amount
        val source: Source,
        val servings: Int = 0,         // Spoonacular only
        val url: String = "",
    ) {
        val thumb: String get() = if (source == Source.MEALDB && image.isNotBlank()) "$image/small" else image
        val link: String get() = url.ifBlank { if (source == Source.MEALDB) "https://www.themealdb.com/meal/$id" else "" }
        val isDessert: Boolean get() = category.equals("Dessert", true)
        val isBreakfast: Boolean get() = category.equals("Breakfast", true)
        val isSide: Boolean get() = category.equals("Side", true) || category.equals("Starter", true)
    }

    enum class Source(val label: String) { MEALDB("TheMealDB"), SPOONACULAR("Spoonacular") }

    @kotlin.concurrent.Volatile var all: List<Recipe> = emptyList()
        private set

    /** Loads the built-in recipes once (fast: ~500 recipes, under 100 KB). */
    suspend fun load(): List<Recipe> {
        if (all.isNotEmpty()) return all
        val text = readResourceText("files/meals.json") ?: return emptyList()
        all = parseLibrary(text)
        return all
    }

    fun parseLibrary(text: String): List<Recipe> {
        val arr = JSONArray(text)
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val ing = o.optJSONArray("ing") ?: JSONArray()
            val lines = (0 until ing.length()).mapNotNull { j ->
                val l = ing.optJSONObject(j) ?: return@mapNotNull null
                Line(
                    name = l.optString("n").trim(),
                    measure = l.optString("m").trim(),
                    grams = if (l.has("g")) l.optDouble("g") else null,
                    usda = l.optString("u").ifBlank { null },
                    kcal = if (l.has("k")) l.optDouble("k") else null,
                    guessed = l.optInt("a", 0) == 1,
                    per100 = l.optJSONArray("per")?.let { p ->
                        if (p.length() == 4) Nutrients(p.optDouble(0), p.optDouble(1), p.optDouble(2), p.optDouble(3)) else null
                    },
                    fdcId = if (l.has("fdc") && !l.isNull("fdc")) l.optLong("fdc") else null,
                    how = l.optString("h"),
                )
            }
            Recipe(
                id = o.optString("id"),
                name = o.optString("name").trim(),
                category = o.optString("cat"),
                area = o.optString("area"),
                image = o.optString("img"),
                total = Nutrients(o.optDouble("kcal"), o.optDouble("p"), o.optDouble("c"), o.optDouble("f")),
                lines = lines,
                guessedShare = o.optDouble("approx", 0.0),
                source = Source.MEALDB,
            )
        }.filter { it.total.kcal > 0 && it.name.isNotBlank() }
    }

    // ------------------------------------------------------------------ share of a recipe

    /** Kitchen-friendly shares, largest first. */
    val SHARES = listOf(1.0, 3.0 / 4, 2.0 / 3, 1.0 / 2, 1.0 / 3, 1.0 / 4, 1.0 / 5, 1.0 / 6, 1.0 / 8, 1.0 / 10, 1.0 / 12)

    /** The share of [r] closest to [targetKcal], or null when no share is sensible (recipe too
     *  small to be a meal, or so big that the portion would be under a twelfth). */
    fun shareFor(r: Recipe, targetKcal: Double): Double? {
        if (r.source == Source.SPOONACULAR) {
            // whole servings (or half of one): what the recipe itself calls a portion
            val per = r.total.kcal
            if (per <= 0) return null
            val n = ((targetKcal / per) * 2).let { Math.round(it) / 2.0 }.coerceIn(0.5, 3.0)
            return n
        }
        val whole = r.total.kcal
        if (whole <= 0 || whole < targetKcal * 0.6) return null
        val best = SHARES.minByOrNull { kotlin.math.abs(whole * it - targetKcal) } ?: return null
        if (whole * best > targetKcal * 1.6 || whole * best < targetKcal * 0.55) return null
        return best
    }

    /** "⅓ of the recipe", "the whole recipe", "1½ servings". */
    fun shareText(r: Recipe, share: Double): String {
        if (r.source == Source.SPOONACULAR) {
            val whole = share.toInt()
            val half = share - whole >= 0.5
            val n = (if (whole > 0) "$whole" else "") + (if (half) "½" else "")
            return "$n serving" + if (share > 1.0) "s" else ""
        }
        if (share >= 0.999) return "the whole recipe"
        val names = mapOf(3.0 / 4 to "¾", 2.0 / 3 to "⅔", 1.0 / 2 to "½", 1.0 / 3 to "⅓", 1.0 / 4 to "¼",
            1.0 / 5 to "⅕", 1.0 / 6 to "⅙", 1.0 / 8 to "⅛", 1.0 / 10 to "1/10", 1.0 / 12 to "1/12")
        val key = names.keys.minByOrNull { kotlin.math.abs(it - share) }!!
        return "${names.getValue(key)} of the recipe"
    }

    /** Text for the normal lookup: the recipe's own ingredients at [share], seasonings left out. */
    fun asText(r: Recipe, share: Double): String =
        r.lines.filter { it.grams != null && it.grams > 0 && !(it.kcal != null && it.kcal < 5) }
            .joinToString(", ") { l ->
                val g = l.grams!! * share
                val grams = if (g < 20) Math.round(g).coerceAtLeast(1).toString() else (Math.round(g / 5.0) * 5).toString()
                "$grams g ${cleanName(l.name)}"
            }

    /** "Freshly Chopped Parsley" → "parsley"; amounts and preparation words don't belong in a food name. */
    fun cleanName(name: String): String {
        val prep = setOf("freshly", "chopped", "finely", "roughly", "minced", "diced", "sliced", "grated", "melted",
            "softened", "beaten", "large", "small", "medium", "fresh", "raw", "peeled", "crushed", "thinly")
        return name.lowercase().split(Regex("\\s+")).filter { it.isNotBlank() && it !in prep }.joinToString(" ").ifBlank { name.lowercase() }
    }

    // ------------------------------------------------------------------ what the user has

    private val SKIP = setOf("and", "or", "with", "some", "the", "a", "an", "of", "fresh", "i", "have", "got")

    /** "chicken, rice and spinach" → ["chicken", "rice", "spinach"] (each a list of word roots). */
    fun haveItems(text: String): List<List<String>> =
        text.lowercase().split(Regex(",|\\band\\b|\\n|;|\\+|&"))
            .map { part -> part.split(Regex("[^a-z]+")).filter { it.length > 1 && it !in SKIP }.map { SearchRank.root(it) } }
            .filter { it.isNotEmpty() }

    /** Words naming a piece of a food: "chicken thighs" is chicken, "egg yolks" are egg. Any other
     *  last word means a different thing ("chicken stock", "egg plants", "beef gravy"). */
    private val PIECES = setOf("breast", "thigh", "leg", "wing", "drumstick", "fillet", "steak", "mince", "chop",
        "loin", "shoulder", "brisket", "yolk", "white", "clove", "leaf", "stalk", "cut", "piece", "tail", "shank",
        "rib", "belly", "cheek", "cube", "chunk", "slice", "strip", "floret", "spear", "head", "bulb", "half")
        .map { SearchRank.root(it) }.toSet()

    private fun covers(lineWords: List<String>, item: List<String>): Boolean {
        if (!lineWords.containsAll(item)) return false
        val head = lineWords.lastOrNull() ?: return false
        return head in item || head in PIECES
    }

    /** Which of the recipe's main ingredients the user listed, and which they would still need.
     *  "beef potatoes" said without a comma still counts as beef and potatoes. */
    fun haveAndNeed(r: Recipe, have: List<List<String>>): Pair<List<String>, List<String>> {
        val main = r.lines.filterNot { it.pantry }
        val lineWords = main.map { l -> l.name.lowercase().split(Regex("[^a-z]+")).filter { it.length > 1 }.map { SearchRank.root(it) } }
        // an item that names no line as a whole is tried word by word
        val items = have.flatMap { item ->
            if (item.size > 1 && lineWords.none { covers(it, item) }) item.map { listOf(it) } else listOf(item)
        }
        val got = mutableListOf<String>()
        val need = mutableListOf<String>()
        main.forEachIndexed { i, l ->
            if (items.any { covers(lineWords[i], it) }) got += cleanName(l.name) else need += cleanName(l.name)
        }
        return got.distinct() to need.distinct()
    }

    // ------------------------------------------------------------------ Spoonacular (optional)

    private val spoonCache = ConcurrentHashMap<String, List<Recipe>>()

    /**
     * Recipes around [targetKcal] per serving (±25%), with at least [minProtein] g protein, using
     * [ingredients] when given. Needs the user's own free key from spoonacular.com/food-api.
     */
    suspend fun searchSpoonacular(key: String, targetKcal: Double, minProtein: Double, ingredients: List<String>, breakfast: Boolean): List<Recipe> =
        withContext(IO) {
            val params = buildList {
                add("apiKey" to key)
                add("number" to "12")
                add("addRecipeNutrition" to "true")
                add("addRecipeInformation" to "true")
                add("instructionsRequired" to "true")
                add("minCalories" to (targetKcal * 0.75).toInt().toString())
                add("maxCalories" to (targetKcal * 1.25).toInt().toString())
                if (minProtein >= 5) add("minProtein" to (minProtein * 0.7).toInt().toString())
                if (ingredients.isNotEmpty()) {
                    add("includeIngredients" to ingredients.joinToString(","))
                    add("sort" to "max-used-ingredients")
                    add("fillIngredients" to "true")
                } else add("sort" to "popularity")
                add("type" to if (breakfast) "breakfast" else "main course")
            }
            val url = "https://api.spoonacular.com/recipes/complexSearch?" +
                params.joinToString("&") { (k, v) -> k + "=" + urlEncode(v) }
            val cacheKey = url.replace(key, "")
            spoonCache[cacheKey]?.let { return@withContext it }
            val body = request(url)
            parseSpoonacular(body).also { spoonCache[cacheKey] = it }
        }

    fun parseSpoonacular(body: String): List<Recipe> {
        val results = JSONObject(body).optJSONArray("results") ?: return emptyList()
        return (0 until results.length()).mapNotNull { i ->
            val o = results.optJSONObject(i) ?: return@mapNotNull null
            val nutrition = o.optJSONObject("nutrition") ?: return@mapNotNull null
            val nutrients = nutrition.optJSONArray("nutrients") ?: return@mapNotNull null
            fun amount(name: String): Double? = (0 until nutrients.length()).asSequence()
                .mapNotNull { nutrients.optJSONObject(it) }
                .firstOrNull { it.optString("name").equals(name, true) }?.optDouble("amount")
            val kcal = amount("Calories") ?: return@mapNotNull null
            val servings = o.optInt("servings", 1).coerceAtLeast(1)
            // nutrition.ingredients: amounts for ONE serving, like the nutrients
            val ings = nutrition.optJSONArray("ingredients") ?: JSONArray()
            val lines = (0 until ings.length()).mapNotNull { j ->
                val l = ings.optJSONObject(j) ?: return@mapNotNull null
                val amt = l.optDouble("amount", Double.NaN)
                val unit = l.optString("unit").trim()
                val name = l.optString("name").trim()
                if (name.isBlank()) return@mapNotNull null
                val lk = l.optJSONArray("nutrients")?.let { ns ->
                    (0 until ns.length()).mapNotNull { ns.optJSONObject(it) }.firstOrNull { it.optString("name").equals("Calories", true) }?.optDouble("amount")
                }
                val grams = when {
                    amt.isNaN() -> null
                    unit.equals("g", true) -> amt
                    unit.equals("ml", true) -> amt
                    else -> null
                }
                Line(name, if (amt.isNaN()) "" else (fmt(amt) + " " + unit).trim(), grams, null, lk, false)
            }
            Recipe(
                id = o.optString("id"),
                name = o.optString("title").trim(),
                category = if (o.optJSONArray("dishTypes")?.toString()?.contains("breakfast") == true) "Breakfast" else "",
                area = o.optJSONArray("cuisines")?.optString(0).orEmpty(),
                image = o.optString("image"),
                total = Nutrients(kcal, amount("Protein") ?: 0.0, amount("Carbohydrates") ?: 0.0, amount("Fat") ?: 0.0),
                lines = lines,
                guessedShare = 0.0,
                source = Source.SPOONACULAR,
                servings = servings,
                url = o.optString("sourceUrl").ifBlank { o.optString("spoonacularSourceUrl") },
            )
        }
    }

    /** Spoonacular lines as lookup text, for [servingsEaten] servings ("0.5 cup rice, 120 g chicken"). */
    fun spoonText(r: Recipe, servingsEaten: Double): String =
        r.lines.filter { it.measure.isNotBlank() && !(it.kcal != null && it.kcal < 5) }.joinToString(", ") { l ->
            val parts = l.measure.split(" ", limit = 2)
            val amt = parts[0].toDoubleOrNull()
            if (amt == null) "${l.measure} ${l.name}"
            else "${fmt(amt * servingsEaten)} ${parts.getOrElse(1) { "" }} ${l.name}".replace(Regex("\\s+"), " ").trim()
        }

    private fun request(url: String): String {
        try {
            val res = Http.request(url, headers = mapOf("Accept" to "application/json"))
            return when (val code = res.code) {
                200 -> res.body
                401, 403 -> throw FoodApiException("Spoonacular rejected the key. Check it in Settings.")
                402 -> throw FoodApiException("Spoonacular's free daily limit is used up. It resets tomorrow; the built-in recipes still work.")
                429 -> throw FoodApiException("Spoonacular says too many searches at once. Try again in a minute.")
                else -> throw FoodApiException("Spoonacular returned an error ($code). Try again.")
            }
        } catch (e: FoodApiException) {
            throw e
        } catch (e: NetworkException) {
            throw FoodApiException("Network error — check your internet connection.")
        }
    }
}
