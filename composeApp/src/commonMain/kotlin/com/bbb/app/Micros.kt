package com.bbb.app

/**
 * A label nutrient beyond calories/protein/carbs/fat.
 * [dv] = FDA Daily Value for adults and children 4+ (2016 Nutrition Facts rule), null if none.
 */
data class MicroDef(
    val key: String,
    val label: String,
    val unit: String,          // "g", "mg" or "µg"
    val dv: Double?,
    val usdaIds: List<Int>,    // FoodData Central nutrient ids, in order of preference
    val offKey: String,        // Open Food Facts nutriment name (values stored in grams)
    val group: String,
)

object Micros {
    val ALL = listOf(
        MicroDef("satfat", "Saturated fat", "g", 20.0, listOf(1258), "saturated-fat", "FATS & SUGARS"),
        MicroDef("transfat", "Trans fat", "g", null, listOf(1257), "trans-fat", "FATS & SUGARS"),
        MicroDef("chol", "Cholesterol", "mg", 300.0, listOf(1253), "cholesterol", "FATS & SUGARS"),
        MicroDef("sodium", "Sodium", "mg", 2300.0, listOf(1093), "sodium", "FATS & SUGARS"),
        MicroDef("fiber", "Dietary fiber", "g", 28.0, listOf(1079), "fiber", "FATS & SUGARS"),
        MicroDef("sugars", "Total sugars", "g", null, listOf(2000, 1063), "sugars", "FATS & SUGARS"),
        MicroDef("addsugar", "Added sugars", "g", 50.0, listOf(1235), "added-sugars", "FATS & SUGARS"),
        MicroDef("vitd", "Vitamin D", "µg", 20.0, listOf(1114, 1110), "vitamin-d", "VITAMINS & MINERALS"),
        MicroDef("calcium", "Calcium", "mg", 1300.0, listOf(1087), "calcium", "VITAMINS & MINERALS"),
        MicroDef("iron", "Iron", "mg", 18.0, listOf(1089), "iron", "VITAMINS & MINERALS"),
        MicroDef("potassium", "Potassium", "mg", 4700.0, listOf(1092), "potassium", "VITAMINS & MINERALS"),
        MicroDef("vita", "Vitamin A", "µg", 900.0, listOf(1106), "vitamin-a", "VITAMINS & MINERALS"),
        MicroDef("vitc", "Vitamin C", "mg", 90.0, listOf(1162), "vitamin-c", "VITAMINS & MINERALS"),
        MicroDef("mag", "Magnesium", "mg", 420.0, listOf(1090), "magnesium", "VITAMINS & MINERALS"),
        MicroDef("zinc", "Zinc", "mg", 11.0, listOf(1095), "zinc", "VITAMINS & MINERALS"),
        MicroDef("b12", "Vitamin B12", "µg", 2.4, listOf(1178), "vitamin-b12", "VITAMINS & MINERALS"),
    )
    val BY_KEY = ALL.associateBy { it.key }

    /**
     * Your own daily target for a nutrient, from the US Dietary Reference Intakes (National Academies; NIH Office
     * of Dietary Supplements fact sheets) for your sex and age, instead of the one-size label Daily Value:
     * RDA where there is one, otherwise the Adequate Intake (potassium: 2019 update). Limits: sodium 2,300 mg
     * (Chronic Disease Risk Reduction intake); saturated fat and added sugars under 10% of your calories
     * (Dietary Guidelines for Americans); fiber 14 g per 1,000 kcal of your target. Falls back to the label
     * Daily Value when there's no profile.
     */
    fun target(key: String, p: Profile?, kcal: Int?): Double? {
        val def = BY_KEY[key] ?: return null
        if (p == null || !p.configured) return def.dv
        val m = p.sex == Sex.MALE
        val a = p.age
        val teen = a < 19
        return when (key) {
            "fiber" -> kcal?.let { 14.0 * it / 1000.0 } ?: if (m) (if (a > 50) 30.0 else 38.0) else (if (a > 50) 21.0 else 25.0)
            "satfat" -> kcal?.let { it * 0.10 / 9.0 } ?: def.dv
            "addsugar" -> kcal?.let { it * 0.10 / 4.0 } ?: def.dv
            "sodium" -> 2300.0
            "chol" -> def.dv
            "vitd" -> if (a > 70) 20.0 else 15.0
            "calcium" -> when { teen -> 1300.0; a > 70 -> 1200.0; !m && a > 50 -> 1200.0; else -> 1000.0 }
            "iron" -> when { teen -> if (m) 11.0 else 15.0; m || a > 50 -> 8.0; else -> 18.0 }
            "potassium" -> if (teen) (if (m) 3000.0 else 2300.0) else if (m) 3400.0 else 2600.0
            "vita" -> if (m) 900.0 else 700.0
            "vitc" -> if (teen) (if (m) 75.0 else 65.0) else if (m) 90.0 else 75.0
            "mag" -> when { teen -> if (m) 410.0 else 360.0; a <= 30 -> if (m) 400.0 else 310.0; else -> if (m) 420.0 else 320.0 }
            "zinc" -> if (m) 11.0 else if (teen) 9.0 else 8.0
            "b12" -> 2.4
            else -> def.dv
        }
    }

    /** Daily Values for the main macros (FDA). */
    const val DV_FAT = 78.0
    const val DV_CARBS = 275.0
    const val DV_PROTEIN = 50.0

    private fun toGrams(v: Double, unit: String): Double? = when (unit.uppercase()) {
        "G" -> v
        "MG" -> v / 1000
        "UG", "µG", "MCG" -> v / 1_000_000
        else -> null
    }

    private fun fromGrams(g: Double, unit: String): Double = when (unit) {
        "mg" -> g * 1000
        "µg" -> g * 1_000_000
        else -> g
    }

    /**
     * USDA nutrients (id → value, unit) per 100 g → our map per 100 g.
     * Vitamin D in IU is converted (40 IU = 1 µg); vitamin A in IU is skipped because it can't be
     * converted to µg RAE reliably.
     */
    fun fromUsda(nutrients: Map<Int, Pair<Double, String>>): Map<String, Double> {
        val out = HashMap<String, Double>()
        for (def in ALL) {
            for (id in def.usdaIds) {
                val (v, unit) = nutrients[id] ?: continue
                if (v.isNaN() || v < 0) continue
                val value = if (unit.uppercase() == "IU") {
                    if (def.key == "vitd") v / 40.0 else null
                } else {
                    toGrams(v, unit)?.let { fromGrams(it, def.unit) }
                }
                if (value != null) { out[def.key] = value; break }
            }
        }
        return out
    }

    /** Open Food Facts stores "<name>_100g" in grams. */
    fun fromOff(get100g: (String) -> Double?): Map<String, Double> {
        val out = HashMap<String, Double>()
        for (def in ALL) {
            val g = get100g(def.offKey) ?: continue
            if (g.isNaN() || g < 0) continue
            out[def.key] = fromGrams(g, def.unit)
        }
        return out
    }

    fun scale(per100: Map<String, Double>, grams: Double): Map<String, Double> =
        per100.mapValues { it.value * grams / 100.0 }

    fun format(v: Double, unit: String): String = when {
        v >= 100 -> "${v.toInt()} $unit"
        v >= 10 -> "${fmt(v)} $unit"
        v >= 1 -> fmtDec(v, 1) + " $unit"
        v > 0 -> fmtDec(v, 2).trimEnd('0').trimEnd('.') + " $unit"
        else -> "0 $unit"
    }

    /** Short line for a portion: "Fiber 3 g · Sugars 5 g · Sodium 400 mg". */
    fun summary(amount: Map<String, Double>): String? {
        val parts = listOf("fiber" to "Fiber", "sugars" to "Sugars", "sodium" to "Sodium").mapNotNull { (k, l) ->
            amount[k]?.let { "$l ${format(it, BY_KEY.getValue(k).unit)}" }
        }
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
    }
}
