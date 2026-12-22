package com.bbb.app

import kotlin.math.abs

/** One line of text the phone read off a photo, with where it sat (any units, top-left origin). */
data class TextLine(val text: String, val left: Float, val top: Float, val height: Float)

/**
 * What was read off a nutrition-facts label. Values are for one serving ([servingGrams]) or, on
 * labels that only give "per 100 g", for 100 g ([per100] = true). Anything not found is null, so
 * it's left for the user to type rather than guessed.
 */
data class LabelScan(
    val servingLabel: String?,
    val servingGrams: Double?,
    val kcal: Double?,
    val protein: Double?,
    val carbs: Double?,
    val fat: Double?,
    val per100: Boolean,
    val servingInMl: Boolean = false,
) {
    val found: Int get() = listOfNotNull(servingGrams, kcal, protein, carbs, fat).size
}

/**
 * Reads a US "Nutrition Facts" panel (and EU-style "per 100 g" tables): serving size with its grams,
 * calories, total fat, total carbohydrate and protein. Lines the camera split into columns are joined
 * back into rows by height first, so "Total Fat" and "8g" on the same row are read together.
 */
object NutritionLabel {
    fun parse(lines: List<TextLine>): LabelScan = parseRows(rows(lines))

    /** Joins lines that sit at the same height into one row, left to right. */
    fun rows(lines: List<TextLine>): List<String> {
        val ls = lines.filter { it.text.isNotBlank() }.sortedBy { it.top + it.height / 2 }
        val out = mutableListOf<MutableList<TextLine>>()
        for (l in ls) {
            val cy = l.top + l.height / 2
            val row = out.lastOrNull()
            val rcy = row?.let { r -> r.map { it.top + it.height / 2 }.average().toFloat() }
            val rh = row?.minOf { it.height } ?: 0f
            if (row != null && rcy != null && abs(cy - rcy) < 0.55f * minOf(rh, l.height).coerceAtLeast(1e-6f)) row += l else out += mutableListOf(l)
        }
        return out.map { r -> r.sortedBy { it.left }.joinToString(" ") { it.text.trim() } }
    }

    private val NUM = "(\\d+(?:[.,]\\d+)?)"
    private val GRAMS = Regex("(<\\s*)?$NUM\\s*(mg|g)\\b")
    private val KCAL = Regex("$NUM\\s*kcal")
    private val SERVING_GRAMS = Regex("\\(\\s*(?:about\\s*)?$NUM\\s*(g|ml)\\s*\\)")
    private val BARE_GRAMS = Regex("^$NUM\\s*(g|ml)$")

    fun parseRows(raw: List<String>): LabelScan {
        // common camera slips inside numbers: "1O" → "10", "8 g" stays, "2,5" → "2.5" later
        val rows = raw.map { r -> r.replace(Regex("(?<=\\d)[oO](?=\\d|\\b|g)"), "0").lowercase().replace('’', '\'') }

        // serving size
        var servingLabel: String? = null
        var servingGrams: Double? = null
        var inMl = false
        rows.firstOrNull { it.contains("serving size") || it.contains("serv. size") || it.contains("serv size") }?.let { r ->
            val after = r.substringAfter("size").trim().trimStart(':', '.', ' ')
            SERVING_GRAMS.find(after)?.let { m ->
                servingGrams = num(m.groupValues[1]); inMl = m.groupValues[2] == "ml"
                servingLabel = after.substring(0, m.range.first).trim().trim(',', ' ').ifBlank { null }
            } ?: BARE_GRAMS.find(after.trim())?.let { m ->
                servingGrams = num(m.groupValues[1]); inMl = m.groupValues[2] == "ml"; servingLabel = null
            }
        }
        val per100 = servingGrams == null && rows.any { Regex("(per|pour|pro|je)\\s*100\\s*(g|ml)|^100\\s*(g|ml)\\b|\\b100\\s*g\\b").containsMatchIn(it) }

        // calories
        var kcal: Double? = null
        for ((i, r) in rows.withIndex()) {
            if (r.contains("from fat") || r.contains("diet") || r.contains("per gram") || r.contains("2,000") || r.contains("2000")) continue
            KCAL.find(r)?.let { kcal = num(it.groupValues[1]) }
            if (kcal != null) break
            if (Regex("\\bcalories\\b|\\bcalorie\\b").containsMatchIn(r)) {
                val tail = r.substringAfter("calorie").substringAfter("s", "").ifBlank { r.substringAfter("calorie") }
                Regex("\\b(\\d{1,4})\\b").find(tail)?.let { kcal = it.groupValues[1].toDouble() }
                // big number on its own row just below ("Calories" ... "230")
                if (kcal == null) rows.drop(i + 1).take(2).firstOrNull { Regex("^\\d{1,4}$").matches(it.trim()) }?.let { kcal = it.trim().toDouble() }
                if (kcal != null) break
            }
        }

        fun gramsIn(match: (String) -> Boolean, exclude: List<String> = emptyList()): Double? {
            for (r in rows) {
                if (!match(r) || exclude.any { r.contains(it) }) continue
                val m = GRAMS.find(r) ?: continue
                if (m.groupValues[3] == "mg") continue
                val v = num(m.groupValues[2]) ?: continue
                return if (m.groupValues[1].isNotBlank()) v / 2 else v   // "<1g": under 1 g, call it half
            }
            return null
        }
        val fat = gramsIn({ Regex("\\b(total\\s+)?fat\\b|\\blipid").containsMatchIn(it) },
            listOf("saturated", "sat.", "trans", "poly", "mono", "from fat", "fatty", "free"))
        val carbs = gramsIn({ Regex("carbohydrate|\\bcarbs?\\b|total carb|\\bcarb\\.").containsMatchIn(it) },
            listOf("fiber", "fibre", "sugar"))
        val protein = gramsIn({ it.contains("protein") })

        return LabelScan(servingLabel, servingGrams, kcal, protein, carbs, fat, per100, inMl)
    }

    private fun num(s: String): Double? = s.replace(',', '.').toDoubleOrNull()
}
