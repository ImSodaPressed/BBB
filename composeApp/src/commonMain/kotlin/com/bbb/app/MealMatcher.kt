package com.bbb.app

/**
 * Turns a spoken/typed meal into the right products, using the offline product index:
 *  - keeps a product name together when "and"/"with" is part of it
 *    ("brown sugar and cinnamon cream cheese Philadelphia" is one item, not two)
 *  - when a brand is named, matches that brand's products first
 */
object MealMatcher {

    private val AMOUNT_WORDS = setOf("a", "an", "some", "one", "two", "three", "four", "five", "half", "couple", "few", "dozen", "single")

    /** Best brand-product matches for [food] when the text names the brand; empty otherwise. */
    fun brandedHits(food: String, index: ProductIndex?, spell: SpellFix?): List<FoodCandidate> {
        if (index == null) return emptyList()
        // search both what was said and the spelling-corrected text ("helmans" → "hellmann's"),
        // then keep products of the named brand (any spelling of it) that contain every word
        val fixed = spell?.correct(food)?.takeIf { it.changed }?.query
        val canonical = spell?.canonicalBrands(fixed ?: food)
        val hits = (listOfNotNull(canonical, fixed, food).distinct().flatMap { q -> index.search(q, spell)?.items.orEmpty() })
            .filterNot { SearchRank.isBrokenEntry(it) }
            .distinctBy { Picks.keyOf(it) }
        fun ok(q: String, c: FoodCandidate) = SearchRank.brandMentioned(q, c.brand) && SearchRank.missingWords(q, c) == 0
        // Labels often leave out how it's packed or prepared ("great value canned green beans" →
        // "Cut Green Beans"): if nothing has every word, allow up to 2 missing words that aren't foods,
        // as long as the food itself (the last word) is there.
        fun relaxed(q: String, c: FoodCandidate): Boolean {
            if (spell == null || !spell.hasFoodData || !SearchRank.brandMentioned(q, c.brand)) return false
            val missing = SearchRank.missingWordList(q, c)
            val tokens = SpellFix.tokenize(q)
            return missing.size in 1..2 && missing.all { w -> tokens.indexOf(w).let { i -> i >= 0 && isDescriptor(tokens, i, index, spell) } }
        }
        val strict = hits.filter { c -> ok(food, c) || (fixed != null && ok(fixed, c)) }
        val matched = strict.ifEmpty { hits.filter { c -> relaxed(food, c) || (fixed != null && relaxed(fixed, c)) } }
        // the product that is the food asked for first ("great value peas" → Sweet Peas, not Chick Peas),
        // then the most popular brand spelling (Hellmann's before a one-product "Hellmans" listing)
        val familyCount = matched.groupingBy { SearchRank.familyKey(it.brand.orEmpty()) + "|" + it.brand.orEmpty().lowercase() }.eachCount()
        val asked = fixed ?: food
        return matched.withIndex().sortedWith(compareBy(
            { SearchRank.fitPenalty(asked, it.value, spell) },
            // equally good matches: one whose label gives a serving size, so "a slice"/"mayo" has real grams
            { if (it.value.portions.any { p -> p.label.startsWith("1 serving") && p.grams > 0 }) 0 else 1 },
            { -(familyCount[SearchRank.familyKey(it.value.brand.orEmpty()) + "|" + it.value.brand.orEmpty().lowercase()] ?: 0) },
            { it.index },
        )).map { it.value }
    }

    /** Same kind of food from other brands, for the chooser ("mayo" from Kraft, Duke's, Best Foods…). */
    fun otherBrands(food: String, brand: String?, index: ProductIndex?, spell: SpellFix?): List<FoodCandidate> {
        if (index == null) return emptyList()
        val plain = stripBrand(spell?.correct(food)?.query ?: food, brand).let { stripBrand(it, brand) }
        val list = index.search(plain, spell)?.items.orEmpty()
            .filterNot { SearchRank.isBrokenEntry(it) || SearchRank.sameBrand(it.brand, brand) }
            .filter { SearchRank.missingWords(plain, it) == 0 }
        return SearchRank.byFit(plain, list, spell).take(10)
    }

    /**
     * Speech has no commas: "what bread helmens light mayo" → ["what bread", "helmens light mayo"].
     * Splits before a brand that starts mid-item, unless the whole phrase is that brand's product
     * ("brown sugar cinnamon cream cheese philadelphia" stays one item).
     */
    fun splitAtBrands(items: List<ParsedItem>, index: ProductIndex?, spell: SpellFix?): List<ParsedItem> {
        if (index == null || spell == null) return items
        val out = mutableListOf<ParsedItem>()
        for (item in items) {
            val tokens = SpellFix.tokenize(item.food)
            // keep it whole when it names one product well; a poor whole match ("bagel philadelphia cream
            // cheese" → Philadelphia bagel chips & cream cheese dip) is no reason not to split
            if (tokens.size < 3) { out += item; continue }
            val whole = brandedHits(item.food, index, spell).firstOrNull()
            val asked = spell.correct(item.food).takeIf { it.changed }?.query ?: item.food
            if (whole != null && SearchRank.fitPenalty(asked, whole, spell) < 4.0) { out += item; continue }
            // Cut where another brand starts, from the end backwards so every word is tried (a loose
            // 3-word brand guess like "white bread hellmans" can't hide the real start "hellmans").
            // Both sides must be more than a brand: "…white bread" | "hellmans mayonnaise", but not
            // "brown sugar cinnamon cream cheese" | "philadelphia", nor "great" | "value white bread".
            val lead = spell.brandSpanAt(tokens, 0)?.second ?: 0
            val cuts = mutableListOf<Int>()
            var end = tokens.size
            for (k in tokens.size - 1 downTo 1) {
                val span = spell.brandSpanAt(tokens, k) ?: continue
                if (k + span.second >= end || k < lead) continue
                // "canned | tuna in water": a describing word belongs with what follows it
                if (isModifier(tokens[k - 1], spell) || SpeechParser.isAmountWord(tokens[k - 1])) continue
                val piece = tokens.subList(k, end)
                if (brandedHits(piece.joinToString(" "), index, spell).isEmpty()) continue
                cuts.add(0, k)
                end = k
            }
            if (cuts.isEmpty()) { out += item; continue }
            val bounds = listOf(0) + cuts + tokens.size
            for (j in 0 until bounds.size - 1) {
                val text = tokens.subList(bounds[j], bounds[j + 1]).joinToString(" ")
                out += if (j == 0) item.copy(food = text, original = text.let { t -> if (item.qty != 1.0 || item.unit != null) "${fmt(item.qty)} ${item.unit ?: ""} $t".replace("  ", " ") else t })
                else ParsedItem(original = text, qty = 1.0, unit = null, food = text, joinedBy = ",")
            }
        }
        return out
    }

    /**
     * "2 eggs 1 banana", "a cup of coffee a banana": a number (or "a") right after a food starts the next
     * food even without a measure word. Not inside names ("mrs ts 4 cheese pierogies": "ts" isn't a food).
     */
    fun splitAtNumbers(items: List<ParsedItem>, spell: SpellFix?): List<ParsedItem> {
        if (spell == null || !spell.hasFoodData) return items
        return items.flatMap { item ->
            val tokens = item.food.split(Regex("\\s+")).filter { it.isNotBlank() }
            val cuts = (1 until tokens.size - 1).filter { i ->
                SpeechParser.isAmountWord(tokens[i]) && spell.isFood(tokens[i - 1].replace("'", "")) &&
                    !SpeechParser.isAmountWord(tokens[i + 1]) && tokens[i + 1] != "%" && tokens[i + 1] != "la"
            }
            if (cuts.isEmpty()) return@flatMap listOf(item)
            val bounds = listOf(0) + cuts + tokens.size
            (0 until bounds.size - 1).mapNotNull { j ->
                val text = tokens.subList(bounds[j], bounds[j + 1]).joinToString(" ")
                if (j == 0) item.copy(food = text, original = withAmount(item, text))
                else SpeechParser.parseItem(text)?.copy(joinedBy = ",")
            }
        }
    }

    private fun withAmount(item: ParsedItem, text: String) =
        if (item.qty != 1.0 || item.unit != null) "${fmt(item.qty)} ${item.unit ?: ""} $text".replace("  ", " ") else text

    /**
     * How well [words] name one food, from the offline index: the fit of the best product that has all of
     * them (0 = exactly a product; ~4+ = a different food; 25 = nothing). Only a brand isn't a food.
     */
    private fun pieceCost(words: List<String>, index: ProductIndex, spell: SpellFix): Double {
        val text = words.joinToString(" ")
        // only a brand, no food word ("great value"): a product only when said by itself ("cheez its")
        val brandOnly = spell.brandSpanAt(words, 0)?.second == words.size && words.none { spell.isFood(it) }
        val branded = if (words.indices.any { spell.brandSpanAt(words, it) != null }) brandedHits(text, index, spell) else emptyList()
        branded.firstOrNull()?.let { top ->
            val asked = spell.correct(text).takeIf { it.changed }?.query ?: text
            return SearchRank.fitPenalty(asked, top, spell) + if (brandOnly) 1.5 else 0.0
        }
        val hits = index.strictSearch(text, spell) ?: return if (words.size == 1 && spell.isFood(words[0])) 3.0 else 25.0
        val ok = hits.items.filter { SearchRank.missingWords(hits.usedQuery, it) == 0 && !SearchRank.isBrokenEntry(it) }
        if (ok.isEmpty()) return if (words.size == 1 && spell.isFood(words[0])) 3.0 else 25.0
        val fit = ok.minOf { SearchRank.fitPenalty(hits.usedQuery, it, spell) }
        if (words.size == 1) return fit
        if (!isFoodName(words, index)) return maxOf(fit, NOT_ONE_FOOD)
        // no brand said: several words are one food only if some product has them side by side
        // ("Peanut Butter", "Hash Browns"); "Chicken, Rice & Broccoli" or "Bacon & Eggs" is a combination
        val together = ok.filter { SearchRank.phraseMatch(hits.usedQuery, it, spell, sideBySide = true) }
            .minOfOrNull { SearchRank.fitPenalty(hits.usedQuery, it, spell) }
        return together ?: maxOf(fit, NOT_ONE_FOOD)
    }

    /**
     * Words said together are a food's name when products usually use them as that phrase
     * ([ProductIndex.phraseRatio]) or they end in a dish ("turkey sandwich"); "chicken rice" isn't.
     */
    private fun isFoodName(all: List<String>, index: ProductIndex): Boolean {
        // judge the name without its describing words and numbers: "cooked chicken breast" → "chicken breast"
        val words = all.filterIndexed { i, w -> i == all.size - 1 || !(isModifier(w, FoodIcons.spell) || w.any { it.isDigit() }) }
        if (words.size < 2) return true
        if (SpeechParser.isDishWord(words.last())) return true
        fun named(ws: List<String>) = (index.phraseRatio(ws) ?: 1.0) >= 0.3
        // longer names hold together word by word too ("honey nut cheerios"; not "chicken rice broccoli")
        return named(words) && (words.size < 3 || words.zipWithNext().all { (a, b) -> named(listOf(a, b)) })
    }

    /**
     * A word about how a food is packed or prepared that labels often leave out ("canned", "frozen",
     * "shredded", "organic"), as opposed to part of its name ("green" beans, "white" bread, "whole" milk):
     * not a food word, and rarely used as a phrase with the next word (canned green 0, green beans .92).
     */
    fun isDescriptor(words: List<String>, i: Int, index: ProductIndex, spell: SpellFix): Boolean {
        if (i >= words.size - 1 || spell.isFood(words[i]) || SpeechParser.isAmountWord(words[i])) return false
        return (index.phraseRatio(listOf(words[i], words[i + 1])) ?: 0.0) < 0.3
    }

    /** Several foods said with nothing between them is one product when a product names them that way. */
    private fun isOneProduct(text: String, index: ProductIndex, spell: SpellFix): Boolean {
        val branded = brandedHits(text, index, spell)
        val asked = spell.correct(text).takeIf { it.changed }?.query ?: text
        // the brand and all the words on one product: one product, in any word order ("Pierogies 4 cheese
        // medley"), unless it adds another food ("bagel chips & cream cheese dip" for "bagel cream cheese")
        if (branded.isNotEmpty()) return branded.take(10).any {
            SearchRank.missingWords(asked, it) == 0 && (SearchRank.phraseMatch(asked, it, spell) || SearchRank.fitPenalty(asked, it, spell) < 6.0)
        }
        val hits = index.strictSearch(text, spell) ?: return false
        if (!isFoodName(SpellFix.tokenize(hits.usedQuery), index)) return false
        return hits.items.take(30).any { SearchRank.missingWords(hits.usedQuery, it) == 0 && SearchRank.phraseMatch(hits.usedQuery, it, spell, sideBySide = true) }
    }

    private val CONNECTOR_WORDS = setOf("and", "n", "&", "with", "or", "of", "in", "on")

    /** Words that describe the next word ("cooked", "raw", "lean", "brown" rice, "sweet" potato). */
    private val MODIFIER_WORDS = setOf("raw", "fresh", "lean", "firm", "ground", "whole", "plain", "frozen", "dry", "extra",
        "light", "organic", "hot", "cold", "warm", "large", "small", "medium", "big", "thin", "thick", "low", "fat", "sweet",
        "red", "green", "white", "black", "brown", "yellow", "purple", "skim", "nonfat", "lowfat", "boneless", "skinless",
        "mini", "jumbo", "soft", "hard", "crispy", "crunchy", "creamy", "spicy", "mild", "sharp", "aged", "part", "instant",
        "unsweetened", "greek", "italian", "mexican", "french", "english", "baby", "wild", "fat-free", "lite")

    /** "cooked chicken": a describing word belongs with the word after it, so never cut right after one. */
    fun isModifier(w: String, spell: SpellFix?): Boolean =
        w in MODIFIER_WORDS || (w.length > 4 && w.endsWith("ed") && spell?.isFood(w) != true)
    /** Score of words that are several foods, not one ("chicken rice broccoli"): worse than splitting them. */
    private const val NOT_ONE_FOOD = 12.0

    /** Cost of each extra food, so a phrase is only split when the pieces are clearly better foods. */
    private const val PIECE_COST = 2.0

    /**
     * Best way to cut [food] into separate foods ("eggs bacon toast", "great value white bread hellmans
     * mayonnaise"), trying every cut and scoring each piece against the product index. Returns null when
     * keeping it whole is as good. [force] (the Split button) returns the best cut into 2+ pieces regardless.
     */
    fun bestSplit(food: String, index: ProductIndex?, spell: SpellFix?, force: Boolean = false): List<String>? {
        if (index == null || spell == null) return null
        val tokens = SpellFix.tokenize(food)
        if (tokens.size < 2 || tokens.size > 16) return null
        // "mac and cheese", "chicken with rice" were kept together on purpose
        if (!force && tokens.any { it in CONNECTOR_WORDS }) return null
        val memo = HashMap<Pair<Int, Int>, Double>()
        fun cost(a: Int, b: Int) = memo.getOrPut(a to b) { pieceCost(tokens.subList(a, b), index, spell) }
        val whole = cost(0, tokens.size)
        if (!force && (whole < 2.0 || isOneProduct(tokens.joinToString(" "), index, spell))) return null
        // best[i] = cheapest way to cut tokens[0 until i] into pieces of up to 6 words; at least 2 pieces
        val n = tokens.size
        val best = DoubleArray(n + 1) { Double.MAX_VALUE }
        val from = IntArray(n + 1) { -1 }
        best[0] = 0.0
        for (i in 1..n) for (j in maxOf(0, i - 6) until i) {
            if (j == 0 && i == n) continue
            if (best[j] == Double.MAX_VALUE) continue
            // a piece never starts or ends with "and", nor ends with a number ("4 | cheese pierogies")
            // or a describing word ("cooked | chicken breast", "brown | rice")
            if (tokens[j] in CONNECTOR_WORDS || tokens[i - 1] in CONNECTOR_WORDS) continue
            if (i < n && (SpeechParser.isAmountWord(tokens[i - 1]) || isModifier(tokens[i - 1], spell))) continue
            val c = best[j] + cost(j, i) + PIECE_COST
            if (c < best[i]) { best[i] = c; from[i] = j }
        }
        if (from[n] < 0) return null
        val pieces = mutableListOf<Pair<Int, Int>>()
        var i = n
        while (i > 0) { pieces.add(0, from[i] to i); i = from[i] }
        if (!force) {
            // every piece must be a real food, and the split clearly better than one item
            if (pieces.any { (a, b) -> cost(a, b) > 6.0 }) return null
            if (best[n] - PIECE_COST >= whole - 1.0) return null
        }
        return pieces.map { (a, b) -> tokens.subList(a, b).joinToString(" ") }
    }

    /** For tests: the scores behind [bestSplit]. */
    fun explainSplit(food: String, index: ProductIndex, spell: SpellFix): String {
        val t = SpellFix.tokenize(food)
        val parts = mutableListOf("whole=${pieceCost(t, index, spell)} oneProduct=${isOneProduct(t.joinToString(" "), index, spell)} name=${isFoodName(t, index)} ratio=${index.phraseRatio(t)}")
        for (a in t.indices) for (b in a + 1..minOf(t.size, a + 3)) if (b - a < t.size) {
            val ws = t.subList(a, b)
            parts += "'${ws.joinToString(" ")}'=${fmtDec(pieceCost(ws, index, spell), 1)}" + (if (ws.size > 1) "(r=${index.phraseRatio(ws)?.let { fmtDec(it, 2) }})" else "")
        }
        val top = brandedHits(food, index, spell).firstOrNull() ?: index.strictSearch(food, spell)?.items?.firstOrNull()
        parts += "top=${top?.name}/${top?.brand} fit=${top?.let { SearchRank.fitPenalty(spell.correct(food).query, it, spell) }}"
        return parts.joinToString(" ")
    }

    /** Applies [bestSplit] to every item; the first piece keeps the amount said. */
    fun splitRunOn(items: List<ParsedItem>, index: ProductIndex?, spell: SpellFix?): List<ParsedItem> =
        items.flatMap { item -> splitItem(item, bestSplit(item.food, index, spell)) }

    fun splitItem(item: ParsedItem, pieces: List<String>?): List<ParsedItem> {
        if (pieces == null || pieces.size < 2) return listOf(item)
        return pieces.mapIndexed { j, text ->
            if (j == 0) item.copy(food = text, original = withAmount(item, text))
            else ParsedItem(original = text, qty = 1.0, unit = null, food = text, joinedBy = ",")
        }
    }

    /** Everything that turns spoken words into separate foods, in order. */
    fun separate(items: List<ParsedItem>, index: ProductIndex?, spell: SpellFix?): List<ParsedItem> =
        splitRunOn(splitAtBrands(splitAtNumbers(merge(items, index, spell), spell), index, spell), index, spell)

    /**
     * Re-joins neighbouring items that were split at "and"/"with" when together they name one
     * branded product. The next item must not have its own amount ("2 eggs and 1 slice of toast"
     * stays two items).
     */
    fun merge(items: List<ParsedItem>, index: ProductIndex?, spell: SpellFix?): List<ParsedItem> {
        if (index == null || items.size < 2) return items
        val out = mutableListOf<ParsedItem>()
        var i = 0
        while (i < items.size) {
            var cur = items[i]
            var j = i + 1
            while (j < items.size) {
                val next = items[j]
                // "… and a banana", "… and 2 slices of toast": its own amount means its own food
                val firstWord = next.original.trim().lowercase().substringBefore(' ')
                if (next.qty != 1.0 || next.unit != null || firstWord.first().isDigit() || firstWord in AMOUNT_WORDS) break
                val joined = "${cur.food} ${next.food}"
                if (brandedHits(joined, index, spell).isEmpty()) break
                cur = cur.copy(original = "${cur.original} and ${next.original}", food = joined)
                j++
            }
            out += cur
            i = j
        }
        return out
    }

    /**
     * "2 slices of Tofurky ham" when the label's serving is a whole container: find what ONE slice
     * weighs — from other listings of the same product, or from USDA's measured slice of the same
     * kind of food (flagged to check). Never multiplies a container.
     */
    /**
     * "1/4 cup of great value canned green beans" when that label has no cup size ("100 g" only): use
     * how much a cup weighs on other listings of the same food (median g per ml, offline), and say so.
     */
    fun fixVolumeAmount(p: ParsedItem, cands: List<FoodCandidate>, r: Resolution, index: ProductIndex?, spell: SpellFix?): Resolution {
        if (r.note != PortionResolver.NO_VOLUME_NOTE || cands.isEmpty()) return r
        val unitMl = PortionResolver.VOLUME_ML[p.unit] ?: return r
        val top = cands.first()
        val asked = spell?.correct(p.food)?.takeIf { it.changed }?.query ?: p.food
        // the food itself, without the brand or how it's packed: "great value canned green beans" → "green beans"
        val plainWords = SpellFix.tokenize(stripBrand(asked, top.brand))
        val core = plainWords.filterIndexed { i, _ -> index == null || spell == null || !isDescriptor(plainWords, i, index, spell) }.joinToString(" ")
        if (core.isBlank()) return r
        val fromIndex = index?.search(core, spell)?.items.orEmpty().filter { SearchRank.missingWords(core, it) == 0 }
        val others = (cands.drop(1) + fromIndex)
            .filterNot { SearchRank.isBrokenEntry(it) }
            .filter { SearchRank.fitPenalty(core, it, spell) < 4.0 }
        val found = others.flatMap { c ->
            c.portions.mapNotNull { pt ->
                val ml = PortionResolver.labelVolumeMl(pt) ?: return@mapNotNull null
                val density = pt.grams / ml
                if (pt.grams > 0 && density in 0.15..2.0) Triple(density, pt.label, c) else null
            }
        }.sortedBy { it.first }
        if (found.isEmpty()) return r
        val (density, label, from) = found[found.size / 2]
        val grams = p.qty * unitMl * density
        val name = from.brand?.let { "${from.name} ($it)" } ?: from.name
        return Resolution(grams, "${fmt(p.qty)} ${p.unit} ≈ ${fmt(grams)} g: this label gives no cup size, so “$label” from $name was used", false)
    }

    suspend fun fixCountAmount(p: ParsedItem, cands: List<FoodCandidate>, r: Resolution, key: String, spell: SpellFix?): Resolution {
        val unit = p.unit ?: return r
        if (!r.warn || unit !in PortionResolver.COUNT_UNITS || cands.isEmpty()) return r
        val top = cands.first()
        val siblings = cands.filter {
            it.brand != null && it.brand.equals(top.brand, ignoreCase = true) && SearchRank.missingWords(p.food, it) == 0
        }
        PortionResolver.perUnitFromLabels(unit, siblings.flatMap { it.portions })?.let { (each, label) ->
            return Resolution(p.qty * each, "${fmt(p.qty)} × ${fmt(each)} g per $unit, from the label “$label”", false)
        }
        // other online listings of the same product often give the per-slice serving ("5 slices (52 g)")
        val q = SearchRank.normalize(spell?.correct(p.food)?.query ?: p.food)
        val full = SearchRank.normalize("${top.brand.orEmpty()} ${top.name}")   // "tofurky smoked ham deli slices"
        val online = listOf(full, q).distinct().flatMap { query ->
            runCatching { FoodApi.searchBranded(query, key) }.getOrNull().orEmpty() +
                runCatching { FoodApi.searchOpenFoodFacts(query) }.getOrNull().orEmpty()
        }
            // same brand, or the same product name (database brand fields are sometimes wrong)
            .filter {
                ((it.brand.equals(top.brand, ignoreCase = true) || SearchRank.brandMentioned(q, it.brand)) &&
                    SearchRank.missingWords(q, it) == 0) ||
                    SearchRank.missingWords(top.name, it) == 0
            }
        PortionResolver.perUnitFromLabels(unit, online.flatMap { it.portions })?.let { (each, label) ->
            return Resolution(p.qty * each, "${fmt(p.qty)} × ${fmt(each)} g per $unit, from another listing of this product (“$label”)", false)
        }
        // USDA generic food of the same kind: search by the product's own name first ("Smoked Ham Deli Slices")
        for (gq in listOf(stripBrand(top.name, top.brand), stripBrand(p.food, top.brand)).distinct()) {
            val generic = (cands.filter { it.fdcId != null && !it.source.endsWith("Branded") } +
                runCatching { FoodApi.searchFoods(gq, key) }.getOrNull().orEmpty())
                .firstOrNull() ?: continue
            val gp = runCatching { FoodApi.portionsFor(generic, key) }.getOrNull().orEmpty()
            // a guess, so be conservative: the thinnest listed slice/piece (pre-packaged slices are thin)
            val words = PortionResolver.COUNT_UNITS.getValue(unit)
            val thinnest = gp.filter { por ->
                val l = por.label.lowercase()
                PortionResolver.labelVolumeMl(por) == null && !l.contains("cubic") && !l.contains("cup") &&
                    words.any { w -> Regex("\\b${w}s?\\b").containsMatchIn(l) }
            }
                .minByOrNull { it.gramsPerUnit }
            if (thinnest != null) {
                val each = thinnest.gramsPerUnit
                return Resolution(p.qty * each, "The label doesn't say what one $unit weighs, so USDA's “${generic.name}” ${thinnest.label} (${fmt(each)} g) was used. Check your package.", true)
            }
        }
        return r
    }

    fun stripBrand(food: String, brand: String?): String {
        if (brand.isNullOrBlank()) return food
        val bw = brand.lowercase().replace("'", "").split(Regex("[^a-z0-9]+")).filter { it.length > 1 }
        val keys = (bw.map { SearchRank.familyKey(it) } + SearchRank.familyKey(bw.joinToString(""))).filter { it.length >= 3 }.toSet()
        // drop the brand in any spelling ("helmans mayo" → "mayo")
        return food.split(" ").filter { w ->
            val c = w.lowercase().replace("'", "")
            c !in bw && SearchRank.familyKey(c) !in keys
        }.joinToString(" ").ifBlank { food }
    }
}
