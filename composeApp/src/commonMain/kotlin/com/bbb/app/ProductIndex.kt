package com.bbb.app

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.driver.bundled.SQLITE_OPEN_READONLY
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.withContext

/**
 * Offline index of ~150,000 popular US products (Open Food Facts), searched instantly as you type.
 * Shipped with the app (built by tools/build_data.py); see productDbPath() for where it lives.
 */
class ProductIndex private constructor(private val db: SQLiteConnection) {

    /** [exact] = matched what was typed; otherwise spelling was corrected or a word was dropped. */
    data class Hits(val items: List<FoodCandidate>, val exact: Boolean, val usedQuery: String)

    /** One connection is shared by background lookups, so queries take turns. */
    private val lock = SynchronizedObject()

    private fun <T> query(sql: String, vararg args: Any, read: (SQLiteStatement) -> T): T = synchronized(lock) {
        db.prepare(sql).use { st ->
            args.forEachIndexed { i, a ->
                when (a) {
                    is String -> st.bindText(i + 1, a)
                    is Int -> st.bindLong(i + 1, a.toLong())
                    is Long -> st.bindLong(i + 1, a)
                    else -> st.bindText(i + 1, a.toString())
                }
            }
            read(st)
        }
    }

    companion object {
        /** Why the last open() failed, for the status line. */
        @kotlin.concurrent.Volatile var lastError: String? = null

        suspend fun open(): ProductIndex? = withContext(IO) {
            runCatching {
                val path = productDbPath() ?: run {
                    lastError = "product index not included in this build"
                    return@runCatching null
                }
                ProductIndex(BundledSQLiteDriver().open(path, SQLITE_OPEN_READONLY))
            }.onFailure {
                lastError = "${it::class.simpleName}: ${it.message}"
                logError("Product index failed to open", it)
            }.getOrNull()
        }

        private val STOP = setOf("and", "the", "of", "with", "a", "an", "in", "n")

        /** Open Food Facts photo URL from a barcode and stored image key ("front_en.20"). */
        fun photoUrl(code: String, imgKey: String): String? {
            if (imgKey.isBlank()) return null
            val c = if (code.length > 8) code.padStart(13, '0') else code
            val path = if (c.length == 13) "${c.substring(0, 3)}/${c.substring(3, 6)}/${c.substring(6, 9)}/${c.substring(9)}" else c
            return "https://images.openfoodfacts.org/images/products/$path/$imgKey.200.jpg"
        }
    }

    private fun matchQuery(tokens: List<String>): String? {
        val t = tokens.map { it.filter { ch -> ch.isLetterOrDigit() } }.filter { it.isNotEmpty() }
        val useful = t.filter { it !in STOP }.ifEmpty { t }
        if (useful.isEmpty()) return null
        return useful.joinToString(" ") { "$it*" }
    }

    private fun run(match: String, limit: Int): List<FoodCandidate> {
        val sql = "SELECT code, name, brand, kcal, protein, carbs, fat, serving_qty, serving_size, img, extra " +
            "FROM products WHERE id IN (SELECT docid FROM fts WHERE fts MATCH ?) ORDER BY scans DESC, id LIMIT ?"
        return query(sql, match, limit) { cur ->
            val out = ArrayList<FoodCandidate>()
            while (cur.step()) candidate(cur).takeUnless { SearchRank.isBrokenEntry(it) }?.let { out += it }
            out
        }
    }

    private fun candidate(c: SQLiteStatement): FoodCandidate {
        fun str(i: Int): String? = if (c.isNull(i)) null else c.getText(i)
        val code = str(0).orEmpty()
        val portions = mutableListOf<Portion>()
        if (!c.isNull(7)) {
            val sq = c.getDouble(7)
            val ss = str(8).orEmpty()
            portions += Portion("1 serving" + if (ss.isNotBlank()) " ($ss)" else "", sq)
        }
        portions += Portion("100 g / ml", 100.0)
        val raw = HashMap<String, Double>()
        str(10)?.split(';')?.forEach { kv ->
            val i = kv.indexOf('=')
            if (i > 0) kv.substring(i + 1).toDoubleOrNull()?.let { raw[kv.substring(0, i)] = it }
        }
        return FoodCandidate(
            name = str(1).orEmpty(),
            brand = str(2)?.ifBlank { null },
            source = "Open Food Facts",
            per100 = Nutrients(c.getDouble(3), c.getDouble(4), c.getDouble(5), c.getDouble(6)),
            portions = portions,
            barcode = code,
            imageUrl = photoUrl(code, str(9).orEmpty()),
            gtin = code,
            extra = Micros.fromOff { raw[it] },
        )
    }

    /** How many products name both words ("macaroni" + "elbow"): which shape or cut a food is usually sold as. */
    fun countWith(a: String, b: String): Int {
        val m = listOf(a, b).map { it.lowercase().filter { ch -> ch.isLetterOrDigit() } }.filter { it.length >= 2 }
        if (m.size < 2) return 0
        return runCatching {
            query("SELECT count(*) FROM fts WHERE fts MATCH ?", m.joinToString(" ") { "$it*" }) { c ->
                if (c.step()) c.getLong(0).toInt() else 0
            }
        }.getOrDefault(0)
    }

    /**
     * Of the products naming all these words, the share that name them as this exact phrase: food names
     * are high ("peanut butter" .99, "white bread" .59), foods said together are low ("chicken rice" .18,
     * "eggs bacon" 0). Null when too few products have them all to tell.
     */
    fun phraseRatio(words: List<String>): Double? {
        val w = words.map { it.lowercase().filter { ch -> ch.isLetterOrDigit() } }.filter { it.isNotEmpty() }
        if (w.size < 2) return null
        fun count(m: String) = runCatching {
            query("SELECT count(*) FROM fts WHERE fts MATCH ?", m) { c -> if (c.step()) c.getLong(0).toInt() else 0 }
        }.getOrDefault(0)
        val together = count(w.joinToString(" ") { "$it*" })
        if (together < 3) return null
        return count("\"" + w.joinToString(" ") { "$it*" } + "\"").toDouble() / together
    }

    /** Products containing every word said (as typed, or spelling-corrected) — never with a word left out. */
    fun strictSearch(typed: String, spell: SpellFix?, limit: Int = 30): Hits? {
        val tokens = SpellFix.tokenize(typed)
        if (tokens.isEmpty()) return null
        matchQuery(tokens)?.let { m -> run(m, limit).takeIf { it.isNotEmpty() }?.let { return Hits(it, true, typed) } }
        val fixed = spell?.correct(typed)?.query ?: return null
        val fixedTokens = SpellFix.tokenize(fixed)
        if (fixedTokens == tokens) return null
        return matchQuery(fixedTokens)?.let { m -> run(m, limit).takeIf { it.isNotEmpty() }?.let { Hits(it, false, fixed) } }
    }

    /**
     * Instant search. Tries, in order: exactly what was typed (each word as a prefix), spelling-
     * corrected words, then leaving out one word at a time — so a typo never means zero results.
     */
    fun search(typed: String, spell: SpellFix?, limit: Int = 30): Hits? {
        val tokens = SpellFix.tokenize(typed)
        if (tokens.isEmpty()) return null
        matchQuery(tokens)?.let { m -> run(m, limit).takeIf { it.isNotEmpty() }?.let { return Hits(it, true, typed) } }

        if (spell != null) {
            // complete words get corrected; the last (still being typed) word too if it finds nothing
            val fixed = spell.correct(typed).query
            val fixedTokens = SpellFix.tokenize(fixed)
            if (fixedTokens != tokens) {
                matchQuery(fixedTokens)?.let { m -> run(m, limit).takeIf { it.isNotEmpty() }?.let { return Hits(it, false, fixed) } }
            }
            val partial = tokens.dropLast(1).map { spell.correctWord(it) } + tokens.last()
            if (partial != tokens) {
                matchQuery(partial)?.let { m -> run(m, limit).takeIf { it.isNotEmpty() }?.let { return Hits(it, false, partial.joinToString(" ")) } }
            }
        }
        // leave one word out at a time (e.g. a word that isn't on the label)
        if (tokens.size >= 2) {
            val merged = LinkedHashMap<String, FoodCandidate>()
            for (skip in tokens.indices.reversed()) {
                val sub = tokens.filterIndexed { i, _ -> i != skip }
                matchQuery(sub)?.let { m -> run(m, limit).forEach { val k = it.barcode ?: it.name; if (k !in merged) merged[k] = it } }
                if (merged.size >= limit) break
            }
            if (merged.isNotEmpty()) return Hits(merged.values.take(limit), false, typed)
        }
        return Hits(emptyList(), true, typed)
    }
}
