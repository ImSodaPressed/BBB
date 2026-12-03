package com.bbb.app

/** One food the user mentioned, e.g. "2 large eggs" → qty 2, unit "large", food "eggs". */
/** [joinedBy] = the word that came before this item ("with", "and", "on", ","), if any. */
data class ParsedItem(val original: String, val qty: Double, val unit: String?, val food: String, val joinedBy: String? = null)

/** [dish] = the meal the items make up ("sandwich" in "a sandwich with …"), used to group them. */
data class ParsedText(val meal: Meal?, val items: List<ParsedItem>, val dish: String? = null)

/** Turns "I'm gonna eat 2 eggs and a cup of rice for lunch" into a list of foods with amounts. */
object SpeechParser {

    private val NUMBERS = mapOf(
        "one" to 1.0, "single" to 1.0, "two" to 2.0, "three" to 3.0, "four" to 4.0, "five" to 5.0,
        "six" to 6.0, "seven" to 7.0, "eight" to 8.0, "nine" to 9.0, "ten" to 10.0, "eleven" to 11.0,
        "twelve" to 12.0, "fifteen" to 15.0, "twenty" to 20.0, "thirty" to 30.0, "forty" to 40.0,
        "fifty" to 50.0, "hundred" to 100.0, "half" to 0.5, "quarter" to 0.25, "couple" to 2.0,
        "dozen" to 12.0,
    )

    private val UNITS = mapOf(
        "g" to "g", "gram" to "g", "grams" to "g", "gm" to "g", "gms" to "g", "gr" to "g",
        "kg" to "kg", "kilo" to "kg", "kilos" to "kg", "kilogram" to "kg", "kilograms" to "kg",
        "oz" to "oz", "ounce" to "oz", "ounces" to "oz",
        "lb" to "lb", "lbs" to "lb", "pound" to "lb", "pounds" to "lb",
        "ml" to "ml", "milliliter" to "ml", "milliliters" to "ml", "millilitre" to "ml", "millilitres" to "ml",
        "l" to "l", "liter" to "l", "liters" to "l", "litre" to "l", "litres" to "l",
        "cup" to "cup", "cups" to "cup", "glass" to "cup", "glasses" to "cup", "mug" to "cup",
        "tbsp" to "tbsp", "tbs" to "tbsp", "tablespoon" to "tbsp", "tablespoons" to "tbsp",
        "tsp" to "tsp", "teaspoon" to "tsp", "teaspoons" to "tsp",
        "slice" to "slice", "slices" to "slice", "piece" to "piece", "pieces" to "piece",
        "serving" to "serving", "servings" to "serving", "scoop" to "scoop", "scoops" to "scoop",
        "can" to "can", "cans" to "can", "bottle" to "bottle", "bottles" to "bottle",
        "bar" to "bar", "bars" to "bar", "fillet" to "fillet", "fillets" to "fillet",
        "bowl" to "bowl", "bowls" to "bowl", "stick" to "stick", "sticks" to "stick",
        "strip" to "slice", "strips" to "slice", "handful" to "handful", "handfuls" to "handful",
    )

    /** Words that describe a whole made of the parts listed after them. */
    private val CONTAINER_DISHES = setOf("sandwich", "sandwiches", "sub", "hoagie", "panini", "plate", "meal", "dish", "combo")

    /**
     * Dishes that are cooked from ingredients ("a bowl of soup with 1 chicken breast, 2 cups of broth…").
     * Only treated as the group name when the ingredients that follow have their own amounts, so
     * "chicken noodle soup with crackers" or "a salad with ranch" stay real foods.
     */
    private val MADE_DISHES = setOf("soup", "stew", "chili", "chowder", "salad", "bowl", "burrito", "wrap",
        "taco", "tacos", "omelet", "omelette", "scramble", "smoothie", "shake", "casserole", "curry", "stirfry",
        "parfait", "skillet", "hash")
    private val AMOUNT_START = setOf("a", "an", "one", "some", "half", "couple", "few", "dozen", "single")

    /** The item was said with its own amount ("2 cups of …", "half a cup of …", "1 large …"). */
    private fun hasAmount(p: ParsedItem): Boolean {
        val first = p.original.trim().lowercase().substringBefore(' ')
        return p.unit != null || p.qty != 1.0 || first.firstOrNull()?.isDigit() == true || first in AMOUNT_START
    }

    private val SIZES = setOf("small", "medium", "large", "jumbo")
    private val STOPWORDS = setOf("of", "the", "my", "a", "an", "some", "and")

    /** Dishes whose name contains "and"/"with" and must not be split into two foods. */
    private val PROTECTED = listOf(
        "macaroni and cheese", "mac and cheese", "mac n cheese", "peanut butter and jelly", "salt and pepper",
        "fish and chips", "rice and beans", "red beans and rice", "sweet and sour", "half and half",
        "pork and beans", "biscuits and gravy", "bread and butter", "spaghetti and meatballs",
        "franks and beans", "chicken and waffles", "chicken and rice", "cookies and cream",
        "strawberries and cream", "cheese and crackers", "corned beef and cabbage",
    )

    private val MEAL_RX = Regex("\\b(?:for|at|with) (?:my |a |an )?(breakfast|brunch|lunch|dinner|supper|snack|dessert)\\b")

    private val FILLER = listOf(
        "\\b(?:i'?m|im|i am) (?:gonna|going to|about to) (?:eat|have|drink)\\b",
        "\\b(?:i'?ll|i will|i'?d|i would) (?:like to )?(?:eat|have|drink)\\b",
        "\\bi (?:just )?(?:ate|had|drank)\\b",
        "\\b(?:i'?m|im|i am) (?:eating|having|drinking)\\b",
        "\\bi want(?: to)? (?:eat|have|drink|log|add|track)\\b",
        "\\b(?:please )?(?:log|add|track)\\b",
        "\\b(?:today|tonight|this (?:morning|afternoon|evening)|right now|now)\\b",
        "\\b(?:about|around|approximately|roughly|like|maybe|probably|um|uh|so|okay|ok)\\b",
        // "Great Value brand white bread", "store brand cheese": the word "brand" is never part of the food
        "\\b(?:(?:store|name|generic|off)[ -])?brand(?:ed|s)?\\b",
    ).map { Regex(it) }

    private val SPLIT = Regex("\\s*(?:,|;|\\band then\\b|\\bthen\\b|\\band\\b|\\bplus\\b|\\balong with\\b|\\balso\\b|\\bas well as\\b|\\bfollowed by\\b|\\bafter that\\b|\\btogether with\\b|\\balongside\\b|\\btopped with\\b|\\bwith\\b|\\bon top of\\b|\\bon\\b|\\bover\\b|\\binside\\b)\\s*")
    private val COMBINED = Regex("^(\\d+(?:\\.\\d+)?)(g|gm|gr|kg|oz|lb|lbs|ml|l)$")
    private val FRACTION = Regex("^(\\d+)/(\\d+)$")

    fun parse(input: String): ParsedText {
        var t = " " + input.lowercase()
            .replace("’", "'")
            .replace("&", " and ")
            .replace("½", " 1/2 ").replace("¼", " 1/4 ").replace("¾", " 3/4 ")
            .replace(Regex("(?<!\\d)\\.|\\.(?!\\d)"), " ")
            .replace(Regex("[!?\"]"), " ") + " "

        var meal: Meal? = null
        MEAL_RX.find(t)?.let {
            meal = when (it.groupValues[1]) {
                "breakfast", "brunch" -> Meal.BREAKFAST
                "lunch" -> Meal.LUNCH
                "dinner", "supper" -> Meal.DINNER
                else -> Meal.SNACK
            }
            t = t.replace(MEAL_RX, " ")
        }
        FILLER.forEach { t = t.replace(it, " ") }
        t = fixMisheard(t)
        t = t.replace(Regex("\\band an? half\\b"), " andahalf ")
        PROTECTED.forEach { t = t.replace(it, it.replace(" ", "_")) }

        // split, remembering which word joined each part
        val parts = mutableListOf<Pair<String, String?>>()
        var last = 0
        var sep: String? = null
        for (m in SPLIT.findAll(t)) {
            parts += t.substring(last, m.range.first) to sep
            sep = m.value.trim().ifEmpty { "," }
            last = m.range.last + 1
        }
        parts += t.substring(last) to sep
        // speech has no commas: "…light mayo 2 slices of cheese" → split where a new amount starts
        val expanded = parts.flatMap { (text, joined) ->
            splitAtAmounts(text).mapIndexed { i, piece -> piece to (if (i == 0) joined else ",") }
        }
        val items = expanded
            .filter { it.first.isNotBlank() }
            .mapNotNull { (text, joined) -> parseItem(text.trim())?.copy(joinedBy = joined) }
        // "a sandwich with bread, cheese and mayo": the sandwich is just the parts listed after it
        var dish: String? = null
        var dishAt = -1
        for ((i, item) in items.withIndex()) {
            if (items.getOrNull(i + 1)?.joinedBy !in setOf("with", "on", "topped with")) continue
            val container = item.food in CONTAINER_DISHES
            // "bowl of soup with 1 chicken breast 2 cups of broth …": a dish made of the measured parts after it
            val parts = items.drop(i + 1)
            val made = item.food.substringAfterLast(' ').replace("-", "") in MADE_DISHES &&
                parts.size >= 2 && parts.count { hasAmount(it) } >= 2
            if (container || made) {
                dish = if (item.food == "sandwiches") "sandwich" else item.food
                dishAt = i
                break
            }
        }
        val dropped = items.filterIndexed { i, _ -> i != dishAt }
        return ParsedText(meal, dropped, dish)
    }

    /** Units that, after a number, mark the start of a new food ("2 slices of", "a cup of"). */
    private fun isUnitWord(t: String?) = t != null && (UNITS.containsKey(t) || t in SIZES || t == "fl" || t == "fluid")

    /**
     * Splits "2 slices of bread light mayo 2 slices of cheese" before each later amount that is
     * followed by a measure word: → ["2 slices of bread light mayo", "2 slices of cheese"].
     * Numbers inside names ("4 cheese pierogies", "2% milk") aren't followed by a measure, so stay.
     */
    fun splitAtAmounts(text: String): List<String> {
        val tokens = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.size < 4) return listOf(text)
        val cuts = mutableListOf(0)
        for (i in 1 until tokens.size) {
            val t = tokens[i]
            val prev = tokens[i - 1]
            val isAmount = number(t) != null || t == "a" || t == "an"
            if (!isAmount) continue
            if (number(prev) != null || prev in setOf("of", "a", "an", "andahalf", "and") || isUnitWord(prev)) continue
            // amount + measure, allowing "half a cup" / "a large"
            val next = tokens.getOrNull(i + 1)
            val next2 = tokens.getOrNull(i + 2)
            val measured = isUnitWord(next) || ((next == "a" || next == "an" || next == "dozen") && isUnitWord(next2))
            if (measured && i - cuts.last() >= 2) cuts += i
        }
        if (cuts.size == 1) return listOf(text)
        return cuts.mapIndexed { k, start -> tokens.subList(start, cuts.getOrElse(k + 1) { tokens.size }).joinToString(" ") }
    }

    /** Plural measures ("slices", "cups"): after "to"/"for" they can only be an amount. */
    private val PLURAL_MEASURES by lazy { UNITS.keys.filter { it.length > 3 && it.endsWith("s") && !it.endsWith("ss") } }

    /**
     * Speech-to-text mishearings that change the meaning: "to slices of bread" → two, "for strips of
     * bacon" → four (only before a plural measure, where they can't be anything else), "eggs an toast"
     * → and ("an" before a consonant isn't English), "a side of fries" → a serving of fries.
     */
    fun fixMisheard(text: String): String {
        var t = text
        val measures = PLURAL_MEASURES.joinToString("|") { Regex.escape(it) }
        t = t.replace(Regex("\\b(?:to|too)\\s+(?=(?:$measures)\\b)"), "two ")
        t = t.replace(Regex("\\bfor\\s+(?=(?:$measures)\\b)"), "four ")
        t = t.replace(Regex("(?<=\\w)\\s+an\\s+(?=[b-df-gj-np-tv-z])"), " and ")
        t = t.replace(Regex("\\b(?:a )?side of\\b"), " a ")
        t = t.replace("w/", " with ")
        return t
    }

    /** "sandwich", "soup", "salad", "burrito"…: a name ending in one is one dish ("turkey sandwich"). */
    fun isDishWord(w: String): Boolean = w in CONTAINER_DISHES || w in MADE_DISHES

    /** "2", "two", "1/2", "a", "an": a word that can start an amount. */
    fun isAmountWord(token: String): Boolean = number(token) != null || token == "a" || token == "an"

    private fun number(token: String): Double? {
        token.toDoubleOrNull()?.let { return it }
        FRACTION.matchEntire(token)?.let { m ->
            val d = m.groupValues[2].toDouble()
            if (d != 0.0) return m.groupValues[1].toDouble() / d
        }
        return NUMBERS[token]
    }

    fun parseItem(text: String): ParsedItem? {
        val tokens = mutableListOf<String>()
        for (raw in text.split(Regex("\\s+")).filter { it.isNotBlank() }) {
            val m = COMBINED.matchEntire(raw)
            if (m != null) { tokens += m.groupValues[1]; tokens += m.groupValues[2] } else tokens += raw
        }
        if (tokens.isEmpty()) return null

        var i = 0
        var qty: Double? = null
        var unit: String? = null

        // "a"/"an" as quantity 1, unless followed by "half", "couple", "dozen"...
        if (tokens[0] == "a" || tokens[0] == "an") {
            qty = 1.0; i = 1
            val next = tokens.getOrNull(1)?.let { number(it) }
            if (next != null) { qty = next; i = 2 }
        } else {
            number(tokens[0])?.let { qty = it; i = 1 }
        }
        if (qty != null) {
            // "two dozen", "1 and a half"
            if (tokens.getOrNull(i) == "dozen") { qty = qty!! * 12; i++ }
            if (tokens.getOrNull(i) == "andahalf") { qty = qty!! + 0.5; i++ }
            // "half a cup"
            if (tokens.getOrNull(i) == "a" || tokens.getOrNull(i) == "an") i++
        }

        // unit
        val t0 = tokens.getOrNull(i)
        val t1 = tokens.getOrNull(i + 1)
        if ((t0 == "fl" || t0 == "fluid") && (t1 == "oz" || t1 == "ounce" || t1 == "ounces")) {
            unit = "floz"; i += 2
        } else if (t0 != null && UNITS.containsKey(t0) && (qty != null || t0.length > 2)) {
            unit = UNITS[t0]; i++
        }
        if (unit == null) {
            val s = tokens.getOrNull(i)
            if (s == "extra" && tokens.getOrNull(i + 1) == "large") { unit = "large"; i += 2 }
            else if (s != null && s in SIZES) { unit = s; i++ }
        }

        var rest = tokens.drop(i).filter { it != "andahalf" }.toMutableList()

        // trailing amount: "chicken breast 200 grams"
        if (qty == null && rest.size >= 3) {
            val n = number(rest[rest.size - 2])
            val u = UNITS[rest.last()]
            if (n != null && u != null) { qty = n; unit = u; rest = rest.dropLast(2).toMutableList() }
        }

        while (rest.isNotEmpty() && rest.first() in STOPWORDS) rest.removeAt(0)
        while (rest.isNotEmpty() && rest.last() in STOPWORDS) rest.removeAt(rest.size - 1)
        val food = rest.joinToString(" ").replace("_", " ").trim()
        if (food.isBlank()) return null
        val original = text.replace("andahalf", "and a half").replace("_", " ").trim()
        return ParsedItem(original, qty ?: 1.0, unit, food)
    }
}
