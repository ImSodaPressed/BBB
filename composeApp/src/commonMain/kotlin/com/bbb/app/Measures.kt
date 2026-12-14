package com.bbb.app

import kotlin.math.abs

/**
 * A unit the amount can be counted in on the amount screen, e.g. "tbsp" = 16 g.
 * [source] says where that weight comes from, so it can be shown and checked.
 */
data class Measure(val name: String, val gramsEach: Double, val source: String, val kind: Kind) {
    enum class Kind { MASS, VOLUME, COUNT }
}

/**
 * Builds the units for one food, only from facts:
 * - grams and ounces always (1 oz = 28.349523125 g, exact by definition);
 * - every serving the food's own data lists, as is ("cup, chopped", "slice", "medium", "serving (2 tbsp)");
 * - cup / tbsp / tsp (and fl oz / ml for drinks) worked out from a listed cup or spoon weight, using the exact
 *   US kitchen measures 1 cup = 16 tbsp = 48 tsp = 8 fl oz = 236.5882365 ml. Only when every volume the food
 *   lists agrees on its weight (within 10 %), since "1 cup, chopped" and "1 cup, sliced" weigh different amounts;
 * - one slice / piece / cookie… from a package label like "1 serving (4 slices (52 g))" → 13 g.
 * No volume or piece unit is invented for a food whose data doesn't give its weight.
 */
object Measures {
    const val G_PER_OZ = 28.349523125
    const val ML_PER_CUP = 236.5882365
    private val SPOONS = listOf("cup" to ML_PER_CUP, "tbsp" to ML_PER_CUP / 16, "tsp" to ML_PER_CUP / 48)
    private val LIQUID = listOf("fl oz" to ML_PER_CUP / 8, "ml" to 1.0)

    /** Words that only say how much, not which cut or shape ("1 cup", "1 serving (2 tbsp)"). */
    private val AMOUNT_WORDS = setOf(
        "cup", "cups", "tbsp", "tablespoon", "tablespoons", "tsp", "teaspoon", "teaspoons", "fl", "fluid", "oz",
        "ounce", "ounces", "ml", "serving", "servings", "portion", "undetermined", "level", "g", "grm", "grams", "nfs",
    )
    private val UNIT_NAMES = mapOf(
        "cups" to "cup", "tablespoon" to "tbsp", "tablespoons" to "tbsp", "tbs" to "tbsp", "teaspoon" to "tsp",
        "teaspoons" to "tsp", "slices" to "slice", "pieces" to "piece", "pcs" to "piece", "pc" to "piece",
    )
    private val MASS_LABEL = Regex("^[\\d./ ]*\\s*(?:g|grams?|oz|ounces?|lbs?|pounds?|kg)\\b(?!.*\\bfl)")
    private val COUNT_IN_LABEL = Regex(
        "(\\d+(?:\\.\\d+)?)\\s*(slices?|pieces?|pcs?|cookies?|crackers?|chips?|bars?|nuggets?|links?|strips?|wafers?|" +
            "pretzels?|pancakes?|waffles?|tortillas?|muffins?|patty|patties|sticks?|biscuits?|rolls?|buns?|bagels?|" +
            "candies|candy|pieces?|tablets?|scoops?|eggs?|wings?|meatballs?|dumplings?|rings?|cakes?)\\b"
    )
    private val DRINK_WORDS = Regex(
        "\\b(milk|juice|water|drink|soda|cola|broth|stock|soup|oil|syrup|coffee|tea|beer|wine|smoothie|shake|kefir|" +
            "creamer|vinegar|lemonade|kombucha|liquor|spirits|vodka|whiskey|rum|gin|nectar|beverage)\\b"
    )

    fun forFood(food: FoodCandidate): List<Measure> {
        val who = when {
            food.source == CUSTOM_SOURCE -> "your custom food"
            food.source.startsWith("USDA") && !food.source.contains("Branded") -> "USDA"
            else -> "the package label"
        }
        val out = mutableListOf(
            Measure("g", 1.0, "grams", Measure.Kind.MASS),
            Measure("oz", G_PER_OZ, "1 oz = 28.35 g", Measure.Kind.MASS),
        )
        val portions = food.portions.filter { it.grams > 0 && !isMass(it.label) }

        // cup / tbsp / tsp from listed volumes, only when they all agree
        val vols = portions.mapNotNull { p -> PortionResolver.labelVolumeMl(p)?.takeIf { it > 0 }?.let { p to it } }
        if (vols.isNotEmpty()) {
            val densities = vols.map { (p, ml) -> p.grams / ml }
            val ref = vols.firstOrNull { (p, _) -> qualifiers(p.label).isEmpty() } ?: vols.first()
            if (densities.max() <= densities.min() * 1.10) {
                val density = ref.first.grams / ref.second
                val units = SPOONS + if (qualifiers(ref.first.label).isEmpty() && DRINK_WORDS.containsMatchIn(food.name.lowercase())) LIQUID else emptyList()
                for ((u, ml) in units) {
                    val direct = vols.firstOrNull { (p, _) -> unitOf(p.label) == u && qualifiers(p.label).isEmpty() }
                    out += if (direct != null) {
                        Measure(u, direct.first.grams / (direct.second / ml), "From $who: “${direct.first.label}” = ${fmt(direct.first.grams)} g", Measure.Kind.VOLUME)
                    } else {
                        Measure(u, density * ml, "From $who: “${ref.first.label}” = ${fmt(ref.first.grams)} g" + convNote(unitOf(ref.first.label), u), Measure.Kind.VOLUME)
                    }
                }
            }
        }

        // every listed serving, as is
        for (p in portions) {
            val name = nameOf(p)
            if (name.isBlank()) continue
            val kind = if (PortionResolver.labelVolumeMl(p) != null) Measure.Kind.VOLUME else Measure.Kind.COUNT
            out += Measure(name, p.gramsPerUnit, "From $who: “${p.label}” = ${fmt(p.grams)} g", kind)
        }

        // one slice / piece / cookie from "1 serving (4 slices (52 g))"
        for (p in portions) {
            for (m in COUNT_IN_LABEL.findAll(p.label.lowercase())) {
                val n = m.groupValues[1].toDoubleOrNull()?.takeIf { it > 0 } ?: continue
                if (m.range.first == 0) continue   // "2 slices" itself is already listed above
                val unit = singular(m.groupValues[2])
                out += Measure(unit, p.grams / n, "From $who: “${p.label}” = ${fmt(p.grams)} g for ${fmt(n)}", Measure.Kind.COUNT)
            }
        }
        return out.distinctBy { it.name }
    }

    /** Picks the unit to open with: the serving [grams] already is (custom food, label serving), else grams. */
    fun startWith(measures: List<Measure>, grams: Double): Pair<Measure, Double> {
        measures.firstOrNull { it.kind != Measure.Kind.MASS && abs(it.gramsEach - grams) < 0.05 }?.let { return it to 1.0 }
        return measures.first() to grams
    }

    private fun isMass(label: String) = MASS_LABEL.containsMatchIn(label.lowercase().trim()) ||
        label.lowercase().startsWith("100 g")

    private fun words(label: String) = label.lowercase().split(Regex("[^a-z]+")).filter { it.isNotBlank() }

    private fun qualifiers(label: String) = words(label).filter { it !in AMOUNT_WORDS && it.length > 1 }

    /** "1 cup, chopped" → "cup"; "1 serving (2 tbsp)" → "tbsp". */
    private fun unitOf(label: String): String? =
        words(label).map { UNIT_NAMES[it] ?: it }.firstOrNull { it == "cup" || it == "tbsp" || it == "tsp" }

    private fun convNote(from: String?, to: String): String {
        if (from == null || from == to) return ""
        val ml = (SPOONS + LIQUID).toMap()
        val ratio = ml[from]!! / ml[to]!!
        return if (ratio >= 1) " · 1 $from = ${fmt(ratio)} $to" else " · 1 $to = ${fmt(1 / ratio)} $from"
    }

    /** "1 cup, chopped" → "cup, chopped"; "0.5 cup" → "cup"; "2 slices" → "slice"; "medium (7\" long)" stays. */
    private fun nameOf(p: Portion): String {
        val l = p.label.trim()
        val rest = l.replace(Regex("^\\s*\\d+(?:\\.\\d+)?(?:\\s+\\d+/\\d+|/\\d+)?\\s*"), "")
        if (rest.isBlank()) return ""
        val first = rest.substringBefore(' ').substringBefore(',')
        val norm = UNIT_NAMES[first.lowercase()] ?: singular(first.lowercase()).takeIf { p.amount > 1 && it != first.lowercase() }
        return if (norm != null) norm + rest.substring(first.length) else rest
    }

    private fun singular(w: String): String = when {
        UNIT_NAMES.containsKey(w) -> UNIT_NAMES[w]!!
        w == "patties" -> "patty"
        w == "candies" -> "candy"
        w.endsWith("ches") || w.endsWith("shes") -> w.dropLast(2)
        w.endsWith("s") && !w.endsWith("ss") -> w.dropLast(1)
        else -> w
    }
}
