package com.bbb.app

/**
 * Remembers which foods you chose from search and what you had typed, so they come first next time.
 * Example: you typed "mrs t" and picked "Mrs. T's Classic Cheddar Pierogies" — typing "mrs" or "pier"
 * later shows that product at the top, marked as your pick.
 */
@kotlinx.serialization.Serializable
data class Pick(
    val food: FoodCandidate,
    val count: Int,
    val lastUsed: Long,
    val queries: List<String>,
)

object Picks {
    fun keyOf(c: FoodCandidate): String =
        (c.barcode ?: c.gtin)?.filter { it.isDigit() }?.trimStart('0')?.takeIf { it.length >= 6 }
            ?: c.fdcId?.let { "fdc$it" }
            ?: "${c.name}|${c.brand.orEmpty()}".lowercase()

    fun record(list: List<Pick>, food: FoodCandidate, query: String?, now: Long = nowMillis()): List<Pick> {
        val key = keyOf(food)
        val q = query?.let { SearchRank.normalize(it) }?.takeIf { it.length >= 2 }
        val existing = list.firstOrNull { keyOf(it.food) == key }
        val updated = if (existing == null) {
            Pick(food, 1, now, listOfNotNull(q))
        } else {
            existing.copy(
                food = food,
                count = existing.count + 1,
                lastUsed = now,
                queries = (listOfNotNull(q) + existing.queries).distinct().take(8),
            )
        }
        return (listOf(updated) + list.filter { keyOf(it.food) != key }).take(300)
    }

    /** How strongly a past pick matches what's typed now (0 = not at all). */
    fun score(p: Pick, typed: String): Int {
        val t = SearchRank.normalize(typed)
        if (t.length < 2) return 0
        val tc = t.filter { it.isLetterOrDigit() }
        var s = 0
        for (q in p.queries) {
            val qc = q.filter { it.isLetterOrDigit() }
            if (qc == tc) s = maxOf(s, 100)
            else if (qc.startsWith(tc) || tc.startsWith(qc)) s = maxOf(s, 60)
        }
        if (s == 0 && SearchRank.missingWords(t, p.food) == 0) s = 40
        return if (s == 0) 0 else s + minOf(p.count, 20) * 2
    }

    /** Puts your past picks that match [typed] first (adding them if a search missed them). */
    fun boost(results: List<FoodCandidate>, picks: List<Pick>, typed: String): List<FoodCandidate> {
        val matching = picks.map { it to score(it, typed) }.filter { it.second > 0 }.sortedByDescending { it.second }
        if (matching.isEmpty()) return results
        val keys = matching.map { keyOf(it.first.food) }.toSet()
        val fromResults = results.associateBy { keyOf(it) }
        val top = matching.map { (p, _) -> fromResults[keyOf(p.food)] ?: p.food }
        return top + results.filter { keyOf(it) !in keys }
    }
}
