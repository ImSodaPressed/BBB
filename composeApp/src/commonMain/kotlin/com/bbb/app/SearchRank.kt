package com.bbb.app

/** Query clean-up and ranking for the food search bar. Pure logic, no network. */
object SearchRank {

    /** Store brands people often type as one word. */
    private val JOINED_BRANDS = mapOf(
        "greatvalue" to "great value",
        "kirklandsignature" to "kirkland signature",
        "kirklands" to "kirkland",
        "marketpantry" to "market pantry",
        "goodandgather" to "good & gather",
        "good&gather" to "good & gather",
        "goodgather" to "good & gather",
        "archerfarms" to "archer farms",
        "365wholefoods" to "365 whole foods",
        "traderjoes" to "trader joe's",
        "traderjoe's" to "trader joe's",
        "membersmark" to "member's mark",
        "member'smark" to "member's mark",
        "simpletruth" to "simple truth",
        "privateselection" to "private selection",
        "hillcountryfare" to "hill country fare",
        "heb" to "h-e-b",
        "bettycrocker" to "betty crocker",
        "benjerry" to "ben & jerry's",
        "bensoriginal" to "ben's original",
        "naturevalley" to "nature valley",
        "quakeroats" to "quaker oats",
        "chobani" to "chobani",
        "fairlife" to "fairlife",
    )

    /** "GreatValue bread" → "great value bread". */
    fun normalize(query: String): String {
        val spaced = query.trim()
            .replace(Regex("(?<=[a-z])(?=[A-Z])"), " ")   // camelCase → camel Case
            .lowercase()
            .replace(Regex("\\s+"), " ")
        return spaced.split(" ").joinToString(" ") { JOINED_BRANDS[it] ?: it }
    }

    fun stem(word: String): String {
        val w = word.lowercase()
        return when {
            w.endsWith("ies") && w.length > 4 -> w.dropLast(3) + "y"
            w.endsWith("oes") -> w.dropLast(2)
            w.endsWith("ss") || w.endsWith("us") -> w
            w.endsWith("s") && w.length > 3 -> w.dropLast(1)
            else -> w
        }
    }

    private val STOP = setOf("of", "the", "and", "with", "a", "an", "in", "for", "n")

    private val ZERO_CAL_OK = Regex("water|diet|zero|sugar.?free|unsweetened|tea\\b|coffee|seltzer|sparkling|club soda|spice|seasoning|salt|pepper|sweetener|stevia|vinegar|broth|bouillon|gum|mustard|hot sauce|extract", RegexOption.IGNORE_CASE)

    /** A product listed with 0 kcal and no macros is usually a broken database entry (e.g. mayo with water's data). */
    fun isBrokenEntry(c: FoodCandidate): Boolean =
        c.per100.kcal < 1 && c.per100.protein + c.per100.carbs + c.per100.fat < 0.5 &&
            !ZERO_CAL_OK.containsMatchIn("${c.name} ${c.brand.orEmpty()}")

    /** Words with apostrophes removed: "Bush's Best" → [bushs, best]. */
    private fun words(s: String) =
        s.lowercase().replace("'", "").replace("’", "").split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }

    private fun compact(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    /** Base form: drops possessive/plural endings ("bushes", "bushs", "bush's" → "bush"). */
    fun root(word: String): String {
        val w = word.lowercase().replace("'", "").replace("’", "")
        return when {
            w.length > 4 && w.endsWith("ies") -> w.dropLast(3) + "y"
            w.length > 4 && (w.endsWith("shes") || w.endsWith("ches") || w.endsWith("xes") || w.endsWith("sses") || w.endsWith("oes")) -> w.dropLast(2)
            w.length > 3 && w.endsWith("s") && !w.endsWith("ss") && !w.endsWith("us") -> w.dropLast(1)
            else -> w
        }
    }

    private fun forms(w: String): Set<String> = setOf(w, stem(w), root(w)).filter { it.length > 1 }.toSet()

    /** Edit distance, for small typos ("chobanni" → "chobani"). */
    fun distance(a: String, b: String): Int {
        if (a == b) return 0
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1)
            cur[0] = i
            for (j in 1..b.length) {
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            }
            prev = cur
        }
        return prev[b.length]
    }

    /** Forgiving word match: plurals/possessives, prefixes ("choc" → chocolate) and 1–2 letter typos. */
    fun wordMatches(queryWord: String, itemWords: List<String>, itemCompact: String): Boolean {
        val qf = forms(queryWord)
        for (iw in itemWords) {
            val iforms = forms(iw)
            for (q in qf) for (i in iforms) {
                if (q == i) return true
                val short = minOf(q.length, i.length)
                if (short >= 4 && (i.startsWith(q) || q.startsWith(i))) return true
                val allowed = when {
                    short >= 8 -> 2
                    short >= 4 -> 1
                    else -> 0
                }
                if (allowed > 0 && kotlin.math.abs(q.length - i.length) <= allowed && distance(q, i) <= allowed) return true
            }
        }
        return qf.any { it.length >= 4 && itemCompact.contains(it) }
    }

    private fun queryWords(query: String) = words(query).filter { it.length > 1 && it !in STOP }

    /** Simpler spelling to send as a second search: "bushes baked beans" → "bush baked bean". */
    fun simplified(query: String): String? {
        val s = words(query).joinToString(" ") { root(it) }
        return s.takeIf { it.isNotBlank() && it != query.lowercase().trim() }
    }

    /** Number of query words not found in the product's name + brand. */
    fun missingWords(query: String, c: FoodCandidate): Int {
        val text = "${c.name} ${c.brand.orEmpty()}"
        val itemWords = words(text)
        val itemCompact = compact(text)
        return queryWords(query).count { w -> !wordMatches(w, itemWords, itemCompact) }
    }

    /** The words of [query] this product doesn't have (in its name or brand). */
    fun missingWordList(query: String, c: FoodCandidate): List<String> {
        val text = "${c.name} ${c.brand.orEmpty()}"
        val itemWords = words(text)
        val itemCompact = compact(text)
        return queryWords(query).filter { w -> !wordMatches(w, itemWords, itemCompact) }
    }

    /** True when the query names this product's brand (e.g. "bushes baked beans" → Bush's Best). */
    /**
     * One key for every spelling of a brand: letters only, doubled letters collapsed, plural/possessive
     * ending dropped — Hellmann's, Hellmanns, Hellmans and "helmans" all → "helman".
     */
    fun familyKey(s: String): String {
        val c = compact(s.replace("'", "").replace("’", "")).replace(Regex("(.)\\1+"), "$1")
        return when {
            c.length > 4 && c.endsWith("es") -> c.dropLast(2)
            c.length > 3 && c.endsWith("s") -> c.dropLast(1)
            else -> c
        }
    }

    /** True when two brand names are spellings of the same brand. */
    fun sameBrand(a: String?, b: String?): Boolean {
        if (a.isNullOrBlank() || b.isNullOrBlank()) return false
        val wa = words(a).filter { it !in STOP }
        val wb = words(b).filter { it !in STOP }
        if (wa.isEmpty() || wb.isEmpty()) return false
        return familyKey(wa.take(2).joinToString("")) == familyKey(wb.take(2).joinToString("")) ||
            (familyKey(wa.first()).length >= 4 && familyKey(wa.first()) == familyKey(wb.first()))
    }

    fun brandMentioned(query: String, brand: String?): Boolean {
        if (brand.isNullOrBlank()) return false
        val bw = words(brand).filter { it !in STOP }
        if (bw.isEmpty()) return false
        val q = compact(query)
        val key = compact(bw.take(2).joinToString(""))
        if (key.length >= 4 && q.contains(key)) return true
        // any spelling of the brand ("helmans" for Hellmann's)
        val qw = queryWords(query)
        // the first word alone only counts for one-word brands, or when it's distinctive (5+ letters):
        // "what" must not mean the brand What Montana
        val firstOk = bw.size == 1 || familyKey(bw.first()).length >= 5
        val brandKeys = (listOfNotNull(familyKey(bw.first()).takeIf { firstOk }) + familyKey(bw.take(2).joinToString(""))).filter { it.length >= 4 }.toSet()
        if (brandKeys.isNotEmpty()) {
            val queryKeys = qw.indices.flatMap { i -> listOfNotNull(familyKey(qw[i]), qw.getOrNull(i + 1)?.let { familyKey(qw[i] + it) }) }
            if (queryKeys.any { it in brandKeys }) return true
        }
        val first = bw.first()
        // short one-word brands (Jif, Kix, Bai) count when said exactly; short first words of longer
        // brands ("egg" in Egg-Land's Best) are ordinary food words, not the brand
        if (first.length < 4) return bw.size == 1 && first.length >= 2 && first in queryWords(query)
        if (bw.size > 1 && first.length < 5) return false
        return queryWords(query).any { wordMatches(it, listOf(first), first) }
    }

    private fun barcodeKey(c: FoodCandidate): String? =
        (c.barcode ?: c.gtin)?.filter { it.isDigit() }?.trimStart('0')?.takeIf { it.length >= 6 }

    /**
     * Merges brand-product results (Open Food Facts first, since it has photos), drops duplicates
     * by barcode, and keeps products that contain every word of the search.
     */
    fun rankBranded(query: String, results: List<FoodCandidate>, limit: Int = 25): List<FoodCandidate> {
        val seen = HashSet<String>()
        val unique = results.filter { !isBrokenEntry(it) }.filter { c ->
            val k = barcodeKey(c) ?: (c.name + "|" + c.brand).lowercase()
            seen.add(k)
        }
        val scored = unique.withIndex().map { Triple(it.value, missingWords(query, it.value), it.index) }
        val best = scored.minOfOrNull { it.second } ?: return emptyList()
        val n = queryWords(query).size
        // Exact matches first; also keep near matches (one word off) for longer searches.
        val allowed = when {
            n <= 1 -> if (best == 0) 0 else return emptyList()
            best == 0 -> 1
            best < n -> best
            else -> return emptyList()
        }
        return scored.filter { it.second <= allowed }
            .sortedWith(compareBy({ it.second }, { it.third }))
            .map { it.first }
            .take(limit)
    }

    // ------------------------------------------------------------ "is this the food that was asked for?"

    /** Forms that change the nutrition per gram a lot (2 cups of broth ≠ 2 cups of broth cubes). */
    private val FORM = setOf("dry", "dried", "dehydrated", "powder", "powdered", "condensed", "concentrate",
        "concentrated", "mix", "cube", "cubed", "granule", "instant", "base", "paste")
    /** Words that negate what follows ("no broth", "skin not eaten", "40% less sodium"). */
    private val NEGATE_NEXT = setOf("no", "not", "non", "without", "less")
    /** Words starting a new part of a product name. */
    private val CONNECTORS = mapOf("with" to "with", "in" to "in", "and" to "and", "&" to "and", "plus" to "and",
        "or" to "or", "no" to "no", "without" to "no")
    /** A changed version (fat free, reduced fat, light, low sodium, diet, skim): never assumed unless said. */
    private val MODIFIED = setOf("free", "reduced", "light", "lite", "low", "less", "zero", "diet", "skim", "nonfat", "lowfat", "fatfree")

    /** "…prepared with water", "…made with milk": how it was made, not another food in it. */
    private val PREPARED = setOf("prepared", "made", "packed", "cooked", "reconstituted", "diluted", "served")
    private val NAME_STOP = STOP + setOf("to", "as", "from", "on", "oz", "fl", "lb", "ct", "pk", "count", "free")
    private val SEGMENT = Regex("[,()\\[\\]/:;#]|\\s[-–]\\s")

    private class Tok(val w: String, val root: String, val phrase: Int, val segment: Int, val pos: Int, val conn: String?,
                      val phraseWords: List<String>, val negated: Boolean)

    /** Splits a product name into parts ("Soup, chicken broth, ready-to-serve"; "Peas & Carrots"). */
    private fun nameTokens(name: String): List<Tok> {
        val out = mutableListOf<Tok>()
        var phrase = 0
        for ((segment, seg) in name.lowercase().replace("’", "'").replace("'", "").split(SEGMENT).withIndex()) {
            val raw = seg.split(Regex("[^a-z0-9&%]+")).filter { it.isNotEmpty() }
            var conn: String? = null
            var cur = mutableListOf<String>()
            fun flush() {
                if (cur.isEmpty()) return
                val ws = cur.filter { w -> w.none { it.isDigit() } && w.length > 1 }
                var neg = conn == "no"
                ws.forEachIndexed { i, w ->
                    // "fat free", "gluten-free": the word before "free" is what's absent; "skin not eaten": skin
                    val before = ws.getOrNull(i + 1).let { it == "free" || it == "not" }
                    if (w !in NAME_STOP && w !in NEGATE_NEXT) out += Tok(w, root(w), phrase, segment, i, conn, ws, neg || before)
                    if (w in NEGATE_NEXT) neg = true
                }
                phrase++
                cur = mutableListOf()
            }
            for (t in raw) {
                val c = CONNECTORS[t]
                if (c != null) { flush(); conn = c } else cur += t
            }
            flush()
        }
        return out
    }

    private fun isBrandWordOf(w: String, b: String) = w == b || (familyKey(b).length >= 4 && familyKey(b) == familyKey(w))

    /** Same word, allowing plurals and small typos ("chese"), but not a longer word ("corn" ≠ "cornstarch"). */
    private fun closeMatch(q: String, w: String): Boolean {
        for (a in forms(q)) for (b in forms(w)) {
            if (a == b) return true
            val short = minOf(a.length, b.length)
            val allowed = when { short >= 8 -> 2; short >= 4 -> 1; else -> 0 }
            if (allowed > 0 && kotlin.math.abs(a.length - b.length) <= allowed && distance(a, b) <= allowed) return true
        }
        return false
    }

    /**
     * How far a product is from the food asked for; 0 = exactly it, lower is better. Works for any food,
     * using which words name a food ([SpellFix.isFood], learned from Open Food Facts) and what kind of food
     * each one is ([SpellFix.kindsOf]):
     *  - a word that isn't there, or only after "no"/"without" ("Chicken, canned, no broth"): +10
     *    (+3 if a broader name for it is there: "macaroni" → "Pasta, dry")
     *  - the asked-for food only describes another food or is part of another word
     *    ("peas" in "Chick Peas", "broth" in "Chicken, canned, with broth"): +6
     *  - another food added ("Peas & Carrots", "Macaroni, vegetable"), or a concentrated form not asked
     *    for (dry, powder, condensed, cubes): +4 each
     *  - a describing word in front of the food ("Sweet peas"): +1; any other extra word: +0.3
     */
    /** The words of [query] that name the food, not [c]'s brand ("great value peas" → peas). */
    private fun askedWords(query: String, c: FoodCandidate, spell: SpellFix?): List<String> {
        val brand = c.brand.orEmpty()
        val brandWords = words(brand)
        val brandCompact = compact(brand)
        // a word of the brand itself, in any spelling ("helmans" = Hellmann's) — not just a word inside the
        // brand name ("apple" is not Applegate, "milk" is not Fairlife Smart Milkshakes)
        fun isBrandWord(w: String): Boolean = brandWords.isNotEmpty() && (w in brandWords || compact(w) == brandCompact ||
            brandWords.any { b -> familyKey(b).length >= 4 && familyKey(b) == familyKey(w) })
        val all = queryWords(query)
        // a food word ("chicken", "rice", "beans") only means the brand when the whole brand is said
        // ("chicken of the sea tuna"), not for Chicken of the Sea sardines when searching "chicken"
        val brandSaid = brandWords.filter { it !in STOP && it.length > 1 }.let { bw -> bw.isNotEmpty() && bw.all { b -> all.any { isBrandWordOf(it, b) } } }
        val brandAt = all.indices.filter { isBrandWord(all[it]) && (brandSaid || spell?.isFood(all[it]) != true) }.toMutableSet()
        for (i in all.indices) for (j in i + 1 until all.size) {   // "mrs ts" → Mrs. T's
            if (compact(all.subList(i, j + 1).joinToString("")) == brandCompact) brandAt += i..j
        }
        // "salsa" alone doesn't name "Salsa Tamazula": with only part of the brand said, it's the food
        if (brandAt.size == all.size && !brandSaid) brandAt.clear()
        // numbers ("4 cheese") are already required by the search; they don't say what the food is
        return all.filterIndexed { i, w -> i !in brandAt && w.any { !it.isDigit() } }
    }

    /**
     * The product names the words in the order said, with no other food in between: "brown sugar &
     * cinnamon cream cheese spread" for "brown sugar cinnamon cream cheese" (one product), but not
     * "bagel chips & cream cheese dip" for "bagel cream cheese" (a bagel and cream cheese).
     */
    fun phraseMatch(query: String, c: FoodCandidate, spell: SpellFix?, sideBySide: Boolean = false): Boolean {
        val asked = askedWords(query, c, spell)
        if (asked.isEmpty()) return false
        // with "&", "," and "with" kept as words, so "Chicken, Rice & Broccoli" isn't side by side
        val name = c.name.lowercase().replace("'", "").replace("’", "").let { n -> Regex("[a-z0-9]+|[,&/+(]").findAll(n).map { it.value }.toList() }
        var at = -1
        for (q in asked) {
            val k = (at + 1 until name.size).firstOrNull { wordMatches(q, listOf(name[it]), name[it]) } ?: return false
            if (at >= 0 && sideBySide && k != at + 1) return false
            if (at >= 0 && (at + 1 until k).any { spell?.isFood(name[it]) == true }) return false
            at = k
        }
        return true
    }

    fun fitPenalty(query: String, c: FoodCandidate, spell: SpellFix?): Double {
        val brand = c.brand.orEmpty()
        val brandWords = words(brand)
        val brandCompact = compact(brand)
        fun isBrandWord(w: String): Boolean = brandWords.isNotEmpty() && (w in brandWords || compact(w) == brandCompact ||
            brandWords.any { b -> familyKey(b).length >= 4 && familyKey(b) == familyKey(w) })
        val asked = askedWords(query, c, spell)
        if (asked.isEmpty()) return 0.0
        val askedRoots = asked.map { root(it) }.toSet()
        val askedKinds = asked.flatMap { spell?.kindsOf(it).orEmpty() }.toSet()
        val askedForm = asked.any { root(it) in FORM }
        val toks = nameTokens(c.name)
        fun matches(t: Tok, q: String) = wordMatches(q, listOf(t.w), t.w)
        fun isFood(w: String) = spell?.isFood(w) == true
        // "mayo" → mayonnaise, "choc" → chocolate: the start of the word, the rest not a word of its own
        fun abbreviates(q: String, w: String) = w.startsWith(q) && w.length - q.length > 2 && spell?.isKnown(w.removePrefix(q)) != true

        var pen = 0.0
        for (q in asked) {
            if (toks.any { !it.negated && closeMatch(q, it.w) }) continue
            // only part of a longer word: an abbreviation ("mayo" → mayonnaise, "choc") is fine; another
            // word ("corn" in cornstarch, "butter" in butterbread) or a derived one ("milky") isn't
            val loose = toks.firstOrNull { !it.negated && matches(it, q) }
            if (loose != null) {
                pen += if (abbreviates(q, loose.w)) 0.5 else 3.0
                continue
            }
            val kinds = spell?.kindsOf(q).orEmpty()
            pen += when {
                kinds.isNotEmpty() && toks.any { !it.negated && it.root in kinds } -> 3.0
                // a describing word the label leaves out ("canned", "shredded"): not another food
                spell?.hasFoodData == true && !spell.isFood(q) && q != asked.last() && root(q) !in FORM -> 3.0
                else -> 10.0
            }
        }

        // the food itself (last word asked: "chicken broth" → broth) must be what the product is
        val head = asked.last()
        val headHits = toks.filter { !it.negated && matches(it, head) }
        // "macaroni and cheese" asks for a combination itself, so "…with cheese" is fine
        val askedCombo = Regex("\\b(?:and|with|n)\\b|&").containsMatchIn(query.lowercase())
        fun isHead(t: Tok): Boolean {
            if ((t.conn == "with" || t.conn == "in") && !askedCombo) return false
            val next = t.phraseWords.getOrNull(t.pos + 1)
            val prev = t.phraseWords.getOrNull(t.pos - 1)
            val describesNext = next != null && isFood(next) && root(next) !in askedRoots && !isBrandWord(next)
            val partOfWord = prev != null && root(prev) !in askedRoots && isFood(prev + t.w)   // chick + peas
            // "peas" found inside "chickpeas": a different food word that only contains it
            val insideWord = t.w.length > head.length + 2 && root(t.w) != root(head) && isFood(t.w) && !abbreviates(head, t.w)
            return !describesNext && !partOfWord && !insideWord
        }
        val best = headHits.firstOrNull { isHead(it) }
        if (headHits.isNotEmpty() && best == null) pen += 6.0

        // "Fat Free Cheddar" for "cheddar cheese": a changed version that wasn't asked for
        val nameWords = words(c.name)
        if (nameWords.any { it in MODIFIED } && asked.none { it in MODIFIED } && askedWords(query, c, spell).none { it in MODIFIED }) pen += 2.0

        // USDA names lead with a category: "Soup, chicken broth", "Bread, white"
        val firstPhrase = toks.filter { it.phrase == 0 }
        val category = c.name.contains(',') && firstPhrase.size == 1 && best != null && best.phrase > 0
        val lastWordOf = toks.groupBy { it.phrase }.mapValues { (_, v) -> v.last().phraseWords.lastOrNull() }
        for (t in toks) {
            if (t.negated || isBrandWord(t.w) || t.conn == "or") continue
            if (t.root in askedRoots || asked.any { matches(t, it) }) continue
            val related = t.root in askedKinds || asked.any { q -> root(q) in spell?.kindsOf(t.w).orEmpty() }
            // "…prepared with water", "tuna in water": how it's made or packed
            val prepared = (t.conn == "with" && lastWordOf[t.phrase - 1] in PREPARED) || t.conn == "in"
            // "mac & cheese" for cheese: the other half of a combination
            val combined = best != null && t.segment == best.segment && t.phrase != best.phrase &&
                (t.conn == "and" || best.conn == "and")
            pen += when {
                t.root in FORM -> if (askedForm) 0.3 else 4.0
                category && t.phrase == 0 -> if (isFood(t.w)) 0.0 else 0.3
                isFood(t.w) && !related && !prepared -> 4.0
                combined -> 2.0
                // other words around the food itself: "Sweet peas"; after it they're often the real food
                // ("Corn Dogs", "Rice Cakes" when "dogs"/"cakes" aren't known foods)
                best != null && t.phrase == best.phrase -> if (t.pos > best.pos) 1.5 else 1.0
                else -> 0.3
            }
        }
        // "chicken breast", "1 cup rice": people almost always mean it cooked. A raw/uncooked entry has very
        // different calories per gram (cooked rice ~130 kcal/100 g vs ~365 raw), so only pick it when asked.
        if (nameWords.any { it == "raw" || it == "uncooked" } && asked.none { it == "raw" || it == "uncooked" || it == "dry" } &&
            asked.any { root(it) in USUALLY_COOKED }) pen += 3.0
        return pen
    }

    /** Foods normally eaten cooked (fruit, vegetables, nuts and fish like sushi are often eaten raw, so they're not here). */
    private val USUALLY_COOKED = setOf("chicken", "beef", "pork", "turkey", "steak", "lamb", "bacon", "sausage", "ham", "meatball",
        "hamburger", "burger", "drumstick", "thigh", "wing", "breast", "tenderloin", "chop", "rib", "brisket", "veal", "venison",
        "salmon", "tilapia", "cod", "shrimp", "halibut", "catfish", "trout", "crab", "lobster", "scallop",
        "rice", "quinoa", "pasta", "noodle", "spaghetti", "macaroni", "penne", "lentil", "bean", "chickpea", "potato", "couscous",
        "barley", "farro", "oatmeal", "grits")

    /** Best-fitting foods first; ties keep their order (popularity, or the database's own ranking). */
    fun byFit(query: String, list: List<FoodCandidate>, spell: SpellFix?): List<FoodCandidate> =
        if (list.size < 2) list
        else list.withIndex().sortedWith(compareBy({ fitPenalty(query, it.value, spell) }, { it.index })).map { it.value }

    /** Brand results go first when the search names a brand; otherwise generic foods first. */
    fun merge(query: String, generic: List<FoodCandidate>, branded: List<FoodCandidate>): List<FoodCandidate> {
        val brandSearch = branded.take(10).any { brandMentioned(query, it.brand) }
        return if (brandSearch) branded + generic.take(8) else generic.take(15) + branded
    }
}
