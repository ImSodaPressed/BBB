package com.bbb.app

data class Resolution(val grams: Double, val note: String, val warn: Boolean)

/** Converts "2 large eggs" / "1 cup rice" into grams using the food's USDA portion data. */
object PortionResolver {
    val MASS = mapOf("g" to 1.0, "kg" to 1000.0, "oz" to 28.3495, "lb" to 453.592)
    val VOLUME_ML = mapOf(
        "ml" to 1.0, "l" to 1000.0, "cup" to 236.588, "tbsp" to 14.787, "tsp" to 4.929, "floz" to 29.574,
    )

    private val LABEL_VOLUME = listOf(
        Regex("\\bfl(?:uid)?\\.? ?oz\\b") to 29.574,
        Regex("\\bcups?\\b") to 236.588,
        Regex("\\b(?:tbsp|tablespoons?)\\b") to 14.787,
        Regex("\\b(?:tsp|teaspoons?)\\b") to 4.929,
        Regex("\\bml\\b") to 1.0,
    )
    private val LABEL_MASS = Regex("^[\\d./ ]*\\s*(?:oz|ounces?|g|grams?|lbs?|pounds?)\\b")
    private val LEADING_AMOUNT = Regex("^\\s*(\\d+(?:\\.\\d+)?)(?:\\s+(\\d+)/(\\d+)|/(\\d+))?")

    /** Leading number of a portion label: "1/2 cup" → 0.5, "1 1/2 cups" → 1.5, "large" → null. */
    fun leadingAmount(label: String): Double? {
        val m = LEADING_AMOUNT.find(label) ?: return null
        val whole = m.groupValues[1].toDouble()
        return when {
            m.groupValues[2].isNotEmpty() -> whole + m.groupValues[2].toDouble() / m.groupValues[3].toDouble()
            m.groupValues[4].isNotEmpty() -> whole / m.groupValues[4].toDouble()
            else -> whole
        }
    }

    /** Volume in ml described by a portion label, e.g. "1 cup, chopped" → 236.6. */
    /** Note when a product gives no cup/spoon size; [MealMatcher.fixVolumeAmount] then tries other listings. */
    const val NO_VOLUME_NOTE = "No volume data for this food, so 1 ml was treated as 1 g. Check the amount."

    fun labelVolumeMl(p: Portion): Double? {
        val l = p.label.lowercase()
        for ((rx, ml) in LABEL_VOLUME) {
            val m = rx.find(l) ?: continue
            // The number right before the unit ("1 can (12 fl oz)" → 12, "0.5 cup" → 0.5). Without one it
            // isn't a volume: "100 g / ml" is the plain 100 g entry, not 100 g per ml.
            val before = l.substring(0, m.range.first).trimEnd()
            val n = Regex("(\\d+(?:\\.\\d+)?)(?:/(\\d+))?$").find(before)?.let {
                val v = it.groupValues[1].toDouble()
                if (it.groupValues[2].isNotEmpty()) v / it.groupValues[2].toDouble() else v
            } ?: continue
            return ml * n
        }
        return null
    }

    private fun isMass(p: Portion): Boolean {
        val l = p.label.lowercase()
        return LABEL_MASS.containsMatchIn(l) && !LABEL_VOLUME[0].first.containsMatchIn(l)
    }

    private fun times(q: Double, p: Portion): String =
        "${fmt(q)} × ${p.label.removePrefix("1 ")} (${fmt(p.gramsPerUnit)} g each)"

    /** Count-type units that mean "one of them" and can stand in for each other. */
    val COUNT_UNITS = mapOf(
        "piece" to listOf("piece", "slice", "each", "item", "pc"),
        "slice" to listOf("slice", "piece", "each"),
        "each" to listOf("each", "piece", "item"),
        "bar" to listOf("bar", "piece", "each"),
        "stick" to listOf("stick", "piece", "each"),
        "fillet" to listOf("fillet", "piece", "each"),
        "scoop" to listOf("scoop"),
        "can" to listOf("can"),
        "bottle" to listOf("bottle"),
    )

    private val COUNT_IN_LABEL = Regex("(\\d+(?:\\.\\d+)?)\\s*([a-z]+)")

    private val SIZE_WORDS = setOf("small", "medium", "large", "jumbo")
    /** Measures a size word can describe instead of the food: "1 large or thick slice", "1 small cube". */
    private val MEASURE_NOUNS = setOf("slice", "piece", "cube", "strip", "stick", "chunk", "wedge", "ring", "inch",
        "cup", "oz", "tbsp", "tsp", "pat", "sheet", "scoop", "spoonful", "link", "quarter", "half")
    /** Words in a volume label that only say how much ("1 cup", "1 serving (0.5 cup (130 g))"). */
    private val VOLUME_LABEL_WORDS = setOf("cup", "tbsp", "tablespoon", "tsp", "teaspoon", "fl", "fluid", "oz", "ounce",
        "ml", "serving", "portion", "undetermined", "level", "heaping", "packed")

    private fun labelWords(label: String) =
        label.lowercase().split(Regex("[^a-z]+")).filter { it.length >= 2 }.map { SearchRank.root(it) }

    /** "1 large or thick slice" for a chicken breast: the size is of a slice, not of the breast. */
    private fun sizeOfOtherMeasure(label: String, food: String): Boolean {
        val foodWords = labelWords(food).toSet()
        return labelWords(label).any { it in MEASURE_NOUNS && it !in foodWords }
    }

    /**
     * Which volume portion to convert with when USDA lists several ("1 cup shells" 64 g … "1 cup elbows"
     * 122 g): one that names the food, a plain "1 cup", the shape this food is most often sold as
     * ([affinity] (food, word) = how many products name the food together with the word), or else the middle one.
     */
    private fun pickVolume(food: String, vols: List<Portion>, affinity: ((String, String) -> Int)?): Pair<Portion, String?> {
        if (vols.size == 1) return vols[0] to null
        val foodWords = labelWords(food).filter { it.length >= 3 }.toSet()
        fun quals(p: Portion) = labelWords(p.label).filter { it.length >= 3 && it !in VOLUME_LABEL_WORDS }
        vols.firstOrNull { p -> quals(p).any { it in foodWords } }?.let { return it to null }
        vols.firstOrNull { quals(it).isEmpty() }?.let { return it to null }
        val density = vols.associateWith { it.grams / labelVolumeMl(it)!! }
        if (density.values.max() <= density.values.min() * 1.25) return vols[0] to null
        val head = foodWords.lastOrNull() ?: labelWords(food).lastOrNull()
        if (affinity != null && head != null) {
            val scored = vols.map { p -> p to (quals(p).maxOfOrNull { w -> affinity(head, w) } ?: 0) }.sortedByDescending { it.second }
            val (top, n) = scored[0]
            if (n >= 3 && n >= 1.5 * scored[1].second) {
                return top to "USDA lists several cup sizes; “${quals(top).joinToString(" ")}” is the one most products of this food come in"
            }
        }
        val mid = vols.sortedBy { density[it] }[vols.size / 2]
        val lo = vols.minOf { density[it]!! } * 236.588
        val hi = vols.maxOf { density[it]!! } * 236.588
        return mid to "USDA lists cup sizes from ${fmt(lo)} to ${fmt(hi)} g for different shapes or cuts; the middle one was used. Check your package."
    }

    /**
     * Weight of one [unit] (e.g. one slice) read from serving labels like "1 serving (4 slices (52 g))"
     * → 13 g. [portions] may come from the product itself or from other listings of the same product.
     */
    fun perUnitFromLabels(unit: String, portions: List<Portion>): Pair<Double, String>? {
        val wanted = COUNT_UNITS[unit] ?: return null
        for (p in portions) {
            val label = p.label.lowercase()
            for (m in COUNT_IN_LABEL.findAll(label)) {
                val n = m.groupValues[1].toDoubleOrNull() ?: continue
                val word = m.groupValues[2]   // "slice", "slices", "pieces", "pcs"
                if (n > 0 && wanted.any { word == it || word == it + "s" || word == it + "es" || word.startsWith(it) }) {
                    // the portion's grams cover n units: "4 slices (52 g)" → 13 g each
                    return (p.grams / n) to p.label
                }
            }
        }
        return null
    }

    fun resolve(item: ParsedItem, portions: List<Portion>, affinity: ((String, String) -> Int)? = null): Resolution {
        val q = item.qty
        val u = item.unit

        if (u != null) {
            MASS[u]?.let { return Resolution(q * it, "Weighed amount: ${fmt(q)} $u", false) }
            VOLUME_ML[u]?.let { unitMl ->
                val ml = q * unitMl
                val vols = portions.filter { (labelVolumeMl(it) ?: 0.0) > 0 }
                return if (vols.isNotEmpty()) {
                    val (vp, why) = pickVolume(item.food, vols, affinity)
                    val density = vp.grams / labelVolumeMl(vp)!!
                    val note = "${fmt(q)} ${unitName(u)}, converted using USDA “${vp.label}” = ${fmt(vp.grams)} g"
                    Resolution(ml * density, if (why != null) "$note. $why" else note, why != null && why.endsWith("package."))
                } else {
                    Resolution(ml, NO_VOLUME_NOTE, true)
                }
            }
            perUnitFromLabels(u, portions)?.let { (each, label) ->
                return Resolution(q * each, "${fmt(q)} × ${fmt(each)} g per $u, from the label “$label”", false)
            }
            val word = Regex("\\b${Regex.escape(u)}(?:e?s)?\\b")
            val nonVolume = portions.filter { labelVolumeMl(it) == null || Regex("^\\d*\\.?\\d*\\s*${Regex.escape(u)}").containsMatchIn(it.label.lowercase()) }
            nonVolume.firstOrNull {
                word.containsMatchIn(it.label.lowercase()) && !(u in SIZE_WORDS && sizeOfOtherMeasure(it.label, item.food))
            }?.let {
                return Resolution(q * it.gramsPerUnit, "Matched as ${times(q, it)}", false)
            }
        }

        // Packaged foods: "1 serving (2 tbsp (31 g))" from the label is the natural unit.
        // (Not for "2 slices" etc. — a serving can be a whole container.)
        if (u == null || u == "serving") {
            portions.firstOrNull { it.label.lowercase().startsWith("1 serving") }?.let {
                return Resolution(q * it.grams, "Matched as ${fmt(q)} × ${it.label} = ${fmt(it.grams)} g each, from the label", false)
            }
        }

        val countable = portions.filter { labelVolumeMl(it) == null && !isMass(it) }
        // one of the food itself: "1 breast" for "1 large chicken breast" when no large one is listed
        val head = labelWords(item.food).lastOrNull()
        if (head != null && (u == null || u in SIZE_WORDS)) {
            countable.firstOrNull { p -> head in labelWords(p.label) && !sizeOfOtherMeasure(p.label, item.food) }?.let {
                val warn = u != null
                val prefix = if (warn) "No “$u” size listed; used " else "Matched as "
                return Resolution(q * it.gramsPerUnit, prefix + times(q, it), warn)
            }
        }
        // Eggs are conventionally "large"; most produce is listed as "medium".
        val sizeOrder = if (Regex("\\beggs?\\b").containsMatchIn(item.food)) listOf("large", "medium") else listOf("medium", "large")
        for (w in sizeOrder + listOf("whole", "each", "piece", "item", "serving", "small", "slice")) {
            countable.firstOrNull {
                Regex("\\b$w\\b").containsMatchIn(it.label.lowercase()) &&
                    // a size only counts when it is the food's size, not a slice's ("1 medium slice")
                    !(w in SIZE_WORDS && sizeOfOtherMeasure(it.label, item.food))
            }?.let {
                val warn = u != null
                val prefix = if (warn) "No “$u” size listed; used " else "Matched as "
                return Resolution(q * it.gramsPerUnit, prefix + times(q, it), warn)
            }
        }
        countable.firstOrNull()?.let {
            return Resolution(q * it.gramsPerUnit, "Assumed ${times(q, it)}. Check the amount.", true)
        }
        if (u == null) {
            portions.firstOrNull { labelVolumeMl(it) != null }?.let {
                return Resolution(q * it.gramsPerUnit, "Assumed ${times(q, it)}. Check the amount.", true)
            }
        }
        return Resolution(q * 100, "Couldn't tell the portion size, so ${fmt(q * 100)} g was used. Please check.", true)
    }

    private fun unitName(u: String) = when (u) {
        "floz" -> "fl oz"; "cup" -> "cup(s)"; else -> u
    }
}
