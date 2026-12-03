package com.bbb.app

import kotlin.math.abs
import kotlin.math.ln

/**
 * Spelling correction and type-ahead suggestions for food searches, using a dictionary of
 * real US product words and brand names from Open Food Facts (assets/vocab.tsv.gz).
 *
 *  "MrsTs purgies"  → "mrs. t's pierogies"
 *  "bushes baked beens" → "bush's baked beans"
 *
 * Words are matched by spelling (edit distance) and by sound (a Metaphone-style key), and each
 * candidate is weighted by how common it is on real products.
 */
class SpellFix(
    words: Map<String, Int>,
    brands: Map<String, Int>,
    /** Words that name a food by themselves ("pea", "cheese", "broth"), not describing words ("sweet", "elbow"). */
    private val foods: Set<String> = emptySet(),
    /** Broader kinds of a food, from the Open Food Facts taxonomy: "macaroni" → {"pasta"}. */
    private val kinds: Map<String, Set<String>> = emptyMap(),
) {

    data class Brand(val display: String, val compact: String, val count: Int)

    private val words: Map<String, Int> = words
    private val byLength: Map<Int, List<String>> = words.keys.groupBy { it.length }
    private val bySound: Map<String, List<String>> = words.keys.groupBy { soundKey(it) }
    private val brandList: List<Brand> = brands.entries
        .map { Brand(it.key, compact(it.key), it.value) }
        .filter { it.compact.length >= 2 }
        .sortedByDescending { it.count }
    private val brandByCompact: Map<String, Brand> = brandList.groupBy { it.compact }.mapValues { it.value.first() }
    private val brandsByFirst: Map<Char, List<Brand>> = brandList.groupBy { it.compact.first() }
    /** Most popular spelling of each brand family (Hellmann's over Hellmans). */
    private val familyBest: Map<String, Brand> = brandList.groupBy { SearchRank.familyKey(it.display) }
        .mapValues { (_, v) -> v.maxBy { it.count } }
    private fun best(b: Brand): Brand = familyBest[SearchRank.familyKey(b.display)]?.takeIf { it.count > b.count } ?: b
    /** Popular brands by sound, so "helman" finds Hellmann's and "kelogs" finds Kellogg's. */
    private val brandsBySound: Map<String, List<Brand>> = brandList.filter { it.count >= 20 && it.compact.length >= 4 }
        .groupBy { soundKey(it.compact).trimEnd('S') }

    data class Result(val query: String, val changed: Boolean)

    fun isKnown(w: String) = (words[w] ?: 0) >= 5

    /** True when [w] (any form: "peas", "pea") names a food on its own. */
    fun isFood(w: String): Boolean = SearchRank.root(w) in foods

    /** Broader kinds of food [w] is ("macaroni" → pasta). */
    fun kindsOf(w: String): Set<String> = kinds[SearchRank.root(w)].orEmpty()

    /** False with an older dictionary that has no food/kind sections. */
    val hasFoodData: Boolean get() = foods.isNotEmpty()

    /** Corrects a whole search. Brand names (1–3 words, any spacing) are matched first. */
    fun correct(query: String): Result {
        val tokens = tokenize(query)
        if (tokens.isEmpty()) return Result(query, false)
        val out = mutableListOf<String>()
        var i = 0
        var changed = false
        while (i < tokens.size) {
            val brand = matchBrand(tokens, i)
            if (brand != null) {
                val (b, used) = brand
                out += b.display.lowercase().replace("’", "'").filter { it.code < 128 }
                if (compact(tokens.subList(i, i + used).joinToString("")) != b.compact) changed = true
                else if (b.display.lowercase() != tokens.subList(i, i + used).joinToString(" ")) changed = true
                i += used
                continue
            }
            val t = tokens[i]
            val fixed = correctWord(t)
            if (fixed != t) changed = true
            out += fixed
            i++
        }
        return Result(out.joinToString(" "), changed)
    }

    /** Looks for a brand spelled by tokens[i ..< i+n] (n = 3, 2, 1), allowing small misspellings. */
    private fun matchBrand(tokens: List<String>, i: Int): Pair<Brand, Int>? =
        matchBrandRaw(tokens, i)?.let { (b, n) -> best(b) to n }

    private fun matchBrandRaw(tokens: List<String>, i: Int): Pair<Brand, Int>? {
        for (n in minOf(3, tokens.size - i) downTo 1) {
            val c = compact(tokens.subList(i, i + n).joinToString(""))
            if (c.length < 4) continue
            brandByCompact[c]?.let { if (it.count >= 3 && (n > 1 || !isKnown(c) || it.count >= 20)) return it to n }
            familyBest[SearchRank.familyKey(c)]?.let { if (it.count >= 10 && c.length >= 5 && !(n == 1 && isKnown(c))) return it to n }
            if (n == 1 && isKnown(c)) continue            // a normal word, not a misspelled brand
            if (c.length >= 6) {
                val maxD = if (c.length >= 8) 2 else 1
                val near = (brandsByFirst[c.first()] ?: emptyList()).asSequence()
                    .filter { it.count >= 10 && abs(it.compact.length - c.length) <= maxD }
                    .firstOrNull { distance(it.compact, c) <= maxD }
                if (near != null) return near to n
            }
            // sounds like a popular brand (letters can differ more: "helman" → Hellmann's)
            if (c.length >= 4 && !(n == 1 && isKnown(c))) {
                val bySound = brandsBySound[soundKey(c).trimEnd('S')].orEmpty()
                    .filter { distance(it.compact, c) <= maxOf(2, c.length / 2) }
                    .maxByOrNull { it.count }
                if (bySound != null) return bySound to n
            }
        }
        return null
    }

    /**
     * Best dictionary word for [w]. Unknown words get the closest common match. Known words are
     * also replaced when a far more common word looks or sounds almost the same — real product
     * labels contain typos too ("beens", "chese"), so "known" alone isn't enough.
     */
    fun correctWord(w: String): String {
        if (w.length < 3 || w.any { it.isDigit() }) return w
        val own = words[w] ?: 0
        if (own >= 5 && w.length < 4) return w
        var best = w
        var bestScore = Double.MAX_VALUE
        var bestCount = 0
        var bestD = 99
        var bestSound = false
        fun consider(cand: String, d: Int, sound: Boolean) {
            if (cand == w) return
            val count = words[cand] ?: return
            if (count < 5) return
            val score = d * 1.0 - (if (sound) 1.5 else 0.0) - ln(count.toDouble()) * 0.25
            if (score < bestScore) { bestScore = score; best = cand; bestCount = count; bestD = d; bestSound = sound }
        }
        val key = soundKey(w)
        for (k in listOf(key, key.trimEnd('S'), key + "S").distinct()) {
            bySound[k]?.forEach { cand ->
                val d = distance(w, cand)
                if (d <= maxOf(3, w.length / 2)) consider(cand, d, true)
            }
        }
        val maxD = if (w.length >= 4) 2 else 1
        for (len in (w.length - maxD)..(w.length + maxD)) {
            byLength[len]?.forEach { cand ->
                val d = distance(w, cand)
                if (d <= maxD) consider(cand, d, false)
            }
        }
        if (best == w) return w
        if (own < 5) return best
        // known word: only swap for a much more common, very similar word
        val similar = bestD <= 1 || (bestSound && bestD <= 2)
        return if (similar && bestCount >= maxOf(50, own * 20)) best else w
    }

    /** A popular brand (any spelling) spelled by tokens starting at [i], and how many tokens it uses. */
    fun brandSpanAt(tokens: List<String>, i: Int): Pair<String, Int>? =
        matchBrand(tokens, i)?.takeIf { it.first.count >= 20 }?.let { it.first.display to it.second }
            ?: listedBrandAt(tokens, i)

    /**
     * A brand said as itself that is also a word in product names ("hellmans", "philadelphia", "jif"),
     * which [matchBrand] skips as a normal word. It's the brand when the brand has at least half as many
     * products as there are product names using the word ("value", "bread", "american" are words: the
     * brand is a tiny share of their use).
     */
    private fun listedBrandAt(tokens: List<String>, i: Int): Pair<String, Int>? {
        for (n in minOf(3, tokens.size - i) downTo 1) {
            val c = compact(tokens.subList(i, i + n).joinToString(""))
            if (c.length < 3) continue
            val b = familyBest[SearchRank.familyKey(c)] ?: brandByCompact[c] ?: continue
            if (b.count >= 20 && b.count * 2 >= (words[c] ?: 0)) return b.display to n
        }
        return null
    }

    /**
     * Rewrites any spelling of a popular brand to its most common spelling, even when the typed
     * spelling is itself a real listing ("hellmans mayo" → "hellmann's mayo"). Used as an extra
     * search, never to replace what was typed.
     */
    fun canonicalBrands(text: String): String? {
        val tokens = tokenize(text)
        val out = mutableListOf<String>()
        var i = 0
        var changed = false
        while (i < tokens.size) {
            var done = false
            for (n in minOf(2, tokens.size - i) downTo 1) {
                val key = SearchRank.familyKey(tokens.subList(i, i + n).joinToString(""))
                val b = familyBest[key]
                if (key.length >= 5 && b != null && b.count >= 20) {
                    val display = b.display.lowercase().replace("’", "'").filter { it.code < 128 }
                    if (compact(display) != compact(tokens.subList(i, i + n).joinToString(""))) changed = true
                    out += display; i += n; done = true; break
                }
            }
            if (!done) { out += tokens[i]; i++ }
        }
        return out.joinToString(" ").takeIf { changed }
    }

    /** Type-ahead: completes the last word (or a brand) of what's been typed so far. */
    fun suggest(typed: String, limit: Int = 6): List<String> {
        val tokens = tokenize(typed)
        if (tokens.isEmpty()) return emptyList()
        val out = LinkedHashSet<String>()
        // brands that start with everything typed ("mrs t" → Mrs. T's)
        val all = compact(tokens.joinToString(""))
        if (all.length >= 2) {
            (brandsByFirst[all.first()] ?: emptyList()).asSequence()
                .filter { it.count >= 3 && it.compact.startsWith(all) }
                .take(3).forEach { out += it.display }
        }
        // complete the last word ("mrs ts pier" → "mrs ts pierogies")
        val last = tokens.last()
        val head = tokens.dropLast(1).joinToString(" ")
        if (last.length >= 2) {
            val completions = (last.length..last.length + 12).asSequence()
                .flatMap { (byLength[it] ?: emptyList()).asSequence() }
                .filter { it.startsWith(last) && (words[it] ?: 0) >= 5 }
                .sortedByDescending { words[it] ?: 0 }
                .take(4)
                .toList()
            completions.forEach { out += (if (head.isEmpty()) it else "$head $it") }
            if (completions.isEmpty()) {
                val fixed = correctWord(last)
                if (fixed != last) out += (if (head.isEmpty()) fixed else "$head $fixed")
            }
        }
        // whole-query correction as a final suggestion
        correct(typed).let { if (it.changed) out += it.query }
        return out.filter { compact(it) != compact(typed) }.take(limit)
    }

    companion object {
        fun tokenize(s: String): List<String> = SearchRank.normalize(s)
            .replace("'", "").replace("’", "").replace(".", " ")
            .split(Regex("[^a-z0-9&]+")).filter { it.isNotEmpty() }

        fun compact(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

        fun distance(a: String, b: String): Int = SearchRank.distance(a, b)

        /**
         * Sound-alike key (simplified Metaphone): "purgies" and "pierogies" → "PRJS",
         * "beens"/"beans" → "BNS", "fillay"/"filet" → "FL…".
         */
        fun soundKey(word: String): String {
            var w = word.lowercase().filter { it in 'a'..'z' }
            if (w.isEmpty()) return ""
            w = w.replace(Regex("^(kn|gn|pn|wr|ps)"), { it.value.substring(1) })
                .replace("ph", "f").replace("ck", "k").replace("sch", "sk").replace("tch", "ch")
                .replace("dge", "je").replace("dgi", "ji").replace("gh", "g").replace("wh", "w")
                .replace("sh", "X").replace("ch", "X").replace("th", "0")
                .replace(Regex("c(?=[eiy])"), "s").replace("c", "k").replace("q", "k")
                .replace(Regex("g(?=[eiy])"), "j").replace("x", "ks").replace("z", "s")
                .replace("v", "f").replace("dt", "t")
            val first = w[0]
            val rest = w.substring(1)
                .replace(Regex("[aeiou]"), "")
                .replace(Regex("[hwy]"), "")
            val key = (if (first in "aeiou") "A" else first.uppercaseChar().toString()) + rest.uppercase()
            return key.replace(Regex("(.)\\1+"), "$1").replace("D", "T")
        }

        /** Parses assets/vocab.tsv.gz lines ("#words", "word\tcount", "#brands", "Brand\tcount"). */
        fun parse(lines: Sequence<String>): SpellFix {
            val words = HashMap<String, Int>()
            val brands = HashMap<String, Int>()
            val foods = HashSet<String>()
            val kinds = HashMap<String, MutableSet<String>>()
            var section = ""
            for (line in lines) {
                if (line.startsWith("#")) { section = line; continue }
                val tab = line.lastIndexOf('\t')
                if (tab <= 0) continue
                val count = line.substring(tab + 1).toIntOrNull() ?: continue
                val key = line.substring(0, tab)
                when (section) {
                    "#words" -> words[key] = count
                    "#brands" -> brands[key] = count
                    "#foods" -> foods += key
                    "#kinds" -> key.split(' ').takeIf { it.size == 2 }?.let { (c, p) -> kinds.getOrPut(c) { HashSet() } += p }
                }
            }
            return SpellFix(words, brands, foods, kinds)
        }
    }
}
