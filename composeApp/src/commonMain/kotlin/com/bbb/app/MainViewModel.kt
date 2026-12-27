package com.bbb.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.datetime.LocalDate

/** A spoken/typed food waiting for the user to confirm it. */
data class ReviewItem(
    val parsed: ParsedItem,
    val candidates: List<FoodCandidate>,
    val selected: Int,
    val portions: List<Portion>,
    val gramsText: String,
    val note: String?,
    val warn: Boolean,
    /** Pieces this could be split into when it may be several foods said together (Split button). */
    val split: List<String>? = null,
) {
    val candidate: FoodCandidate? get() = candidates.getOrNull(selected)
    val grams: Double? get() = gramsText.num()?.takeIf { it > 0 }
}

class MainViewModel {
    private val store = Store()
    /** Lives as long as the app (one view model for the whole app). */
    val viewModelScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    var profile by mutableStateOf(store.loadProfile())
        private set
    var entries by mutableStateOf(store.loadEntries())
        private set
    var date by mutableStateOf(today())
    var meal by mutableStateOf(Meal.forNow())
    var busy by mutableStateOf<String?>(null)
        private set
    var message by mutableStateOf<String?>(null)

    /** Barcode result waiting for a portion. */
    var pending by mutableStateOf<FoodCandidate?>(null)
    var pendingGrams by mutableStateOf(100.0)

    val review = mutableStateListOf<ReviewItem>()

    val targets: Targets get() = Calc.targets(profile)

    /** Maintenance worked out from your last 4 weeks of food logs and weigh-ins, or null if there isn't enough yet. */
    fun measuredMaintenance(): Calc.Measured? {
        val byDay = entries.groupBy { it.date }.mapValues { (_, es) -> es.sumOf { it.totals.kcal } }
        return Calc.measured(byDay, weights, today(), targets.calories)
    }
    val dayEntries: List<FoodEntry> get() = entries.filter { it.date == date.toString() }

    /** Day totals for label nutrients, and how many of the day's foods had data for each. */
    fun dayMicros(list: List<FoodEntry>): Pair<Map<String, Double>, Map<String, Int>> {
        val totals = HashMap<String, Double>()
        val counts = HashMap<String, Int>()
        list.forEach { e ->
            e.extraTotals.forEach { (k, v) ->
                totals[k] = (totals[k] ?: 0.0) + v
                counts[k] = (counts[k] ?: 0) + 1
            }
        }
        return totals to counts
    }

    fun sum(list: List<FoodEntry>): Nutrients = list.fold(Nutrients.ZERO) { a, e -> a + e.totals }

    fun updateProfile(p: Profile) {
        profile = p
        store.saveProfile(p)
        profileChanged()
    }

    private fun nextId(): Long = maxOf((entries.maxOfOrNull { it.id } ?: 0L) + 1, nowMillis())

    private fun save(list: List<FoodEntry>) {
        val before = entries
        entries = list
        store.saveEntries(list)
        // days whose food changed get uploaded for your brother
        val changed = (before.toSet() - list.toSet()) + (list.toSet() - before.toSet())
        changed.map { it.date }.toSet().forEach { markDirty(it) }
    }

    fun isPick(c: FoodCandidate): Boolean { val k = Picks.keyOf(c); return picks.any { Picks.keyOf(it.food) == k } }

    private fun rememberPick(food: FoodCandidate) {
        val q = pickQuery ?: return
        picks = Picks.record(picks, food, q)
        store.savePicks(picks)
        pickQuery = null
    }

    // ------------------------------------------------------------ meal groups

    var savedMeals by mutableStateOf(store.loadMeals())
        private set
    /** Name for the group being reviewed ("Sandwich"); null = add items separately. */
    var reviewGroupName by mutableStateOf<String?>(null)
    var reviewSaveMeal by mutableStateOf(true)
    /** Photo of the meal being reviewed (file path), kept with the group and the saved meal. */
    var reviewPhoto by mutableStateOf<String?>(null)

    private fun upsertMeal(name: String, items: List<Pair<FoodCandidate, Double>>, photo: String? = null) {
        val now = nowMillis()
        val existing = savedMeals.firstOrNull { it.name.equals(name, ignoreCase = true) }
        val meal = SavedMeal(existing?.id ?: now, name, items, now, (existing?.count ?: 0) + 1, photo ?: existing?.photo)
        savedMeals = (listOf(meal) + savedMeals.filter { it.id != meal.id }).take(100)
        store.saveMeals(savedMeals)
    }

    /** Galley › Meals: save what was eaten for one meal as a custom meal (manual entries keep their totals). */
    fun saveMealFrom(name: String, from: List<FoodEntry>) {
        val items = from.map { e ->
            if (e.manual) FoodCandidate(e.name, null, e.source, e.per100, imageUrl = e.imageUrl) to 100.0
            else FoodCandidate(entryName(e), e.brand, e.source, e.per100, imageUrl = e.imageUrl, extra = e.extra) to e.grams
        }
        if (items.isEmpty() || name.isBlank()) return
        val now = nowMillis()
        val existing = savedMeals.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }
        val meal = SavedMeal(existing?.id ?: now, name.trim(), items, now, existing?.count ?: 0, from.firstNotNullOfOrNull { it.groupPhoto } ?: existing?.photo)
        savedMeals = (listOf(meal) + savedMeals.filter { it.id != meal.id }).take(100)
        store.saveMeals(savedMeals)
        message = "Saved ${meal.name} to custom meals"
    }

    // ------------------------------------------------------------ custom foods

    /** Foods you made yourself (from a label). Stored per 100 g with your serving as the first portion. */
    var customFoods by mutableStateOf(store.loadCustomFoods())
        private set

    /** Adds or replaces (same name) a custom food. */
    fun saveCustomFood(c: FoodCandidate, replacing: FoodCandidate? = null) {
        customFoods = listOf(c) + customFoods.filter { it != replacing && !it.name.equals(c.name, ignoreCase = true) }
        store.saveCustomFoods(customFoods)
    }

    /** The custom food being edited (shown over any screen). */
    var editingCustom by mutableStateOf<FoodCandidate?>(null)

    /** Opens the editor for a custom food, also from its amount screen (which shows a copy with "100 g" added). */
    fun editCustomFood(c: FoodCandidate) {
        val original = customFoods.firstOrNull { it.name.equals(c.name, ignoreCase = true) && it.brand == c.brand } ?: return
        pending = null
        editingCustom = original
    }

    fun deleteCustomFood(c: FoodCandidate) {
        customFoods = customFoods.filter { it != c }
        store.saveCustomFoods(customFoods)
    }

    /** Opens the amount screen for a custom food, starting at its serving. */
    fun pickCustom(c: FoodCandidate) {
        pickQuery = null
        pendingGrams = c.portions.firstOrNull()?.grams ?: 100.0
        pending = c.copy(portions = c.portions + Portion("100 g", 100.0))
    }

    /** Custom foods whose name or brand has every word typed. */
    private fun customMatches(typed: String): List<FoodCandidate> {
        val words = typed.lowercase().split(' ', ',').filter { it.length >= 2 }
        if (words.isEmpty()) return emptyList()
        return customFoods.filter { c -> val t = "${c.name} ${c.brand.orEmpty()}".lowercase(); words.all { it in t } }
    }

    fun addSavedMeal(m: SavedMeal) {
        val gid = nextId()
        var id = gid
        val added = m.items.map { (c, g) ->
            FoodEntry(id++, date.toString(), meal, c.displayName, c.source, g, c.per100,
                imageUrl = c.imageUrl, extra = c.extra, groupId = gid, groupName = m.name, groupPhoto = m.photo, brand = c.brand)
        }
        save(entries + added)
        upsertMeal(m.name, m.items, m.photo)
        message = "+ ${m.name} → ${meal.label}"
    }

    /** Saved-meal editor: new name, amounts or foods. */
    fun updateSavedMeal(m: SavedMeal) {
        savedMeals = savedMeals.map { if (it.id == m.id) m else it }
        store.saveMeals(savedMeals)
        message = "Saved ${m.name}"
    }

    /** Meal idea from a saved meal: its foods into the review, amounts scaled to fit (not saved over it). */
    fun reviewSavedMeal(m: SavedMeal, scale: Double) {
        review.clear()
        m.items.forEach { (c, g) ->
            val grams = if (scale == 1.0) g else (g * scale).let { if (it < 20) Math.round(it).toDouble() else Math.round(it / 5) * 5.0 }
            val p = ParsedItem("${fmt(grams)} g ${c.name}", grams, "g", c.name)
            val note = if (scale == 1.0) "From your saved meal" else "Your saved meal's ${fmt(g)} g × ${fmt(scale)} to fit"
            review += ReviewItem(p, listOf(c), 0, c.portions, fmt(grams), note, false)
        }
        reviewGroupName = m.name
        reviewSaveMeal = false
        reviewPhoto = m.photo
    }

    // ------------------------------------------------------------ recipe ideas

    /** Built-in recipes with photos (TheMealDB, nutrition estimated from USDA). */
    var recipes by mutableStateOf<List<RecipeLibrary.Recipe>>(emptyList())
        private set

    /** Last online search (Spoonacular), shown with the built-in ideas. */
    var onlineRecipes by mutableStateOf<List<RecipeLibrary.Recipe>>(emptyList())
        private set
    var onlineBusy by mutableStateOf(false)
        private set
    var onlineNote by mutableStateOf<String?>(null)
        private set

    fun searchOnlineRecipes(targetKcal: Double, protein: Double, haveText: String, breakfast: Boolean) {
        val key = profile.spoonKey
        if (key.isBlank()) { message = "Add a Spoonacular key in Settings to search online."; return }
        if (onlineBusy) return
        onlineBusy = true
        onlineNote = null
        val ingredients = RecipeLibrary.haveItems(haveText).map { it.joinToString(" ") }
        viewModelScope.launch {
            try {
                val found = RecipeLibrary.searchSpoonacular(key, targetKcal, protein, ingredients, breakfast)
                onlineRecipes = found
                onlineNote = if (found.isEmpty()) "Spoonacular found nothing near ${targetKcal.toInt()} kcal" +
                    (if (ingredients.isNotEmpty()) " with those ingredients" else "") + "." else null
            } catch (e: FoodApiException) {
                onlineNote = e.message
            } catch (e: Exception) {
                onlineNote = "Online search failed (${e::class.simpleName})."
            } finally {
                onlineBusy = false
            }
        }
    }

    /**
     * A recipe idea into the review. Built-in recipes go in with the USDA food each line was matched
     * to (no lookups needed), at [share] of the recipe; each note says where the grams came from.
     * Spoonacular recipes go through the normal lookup, since they come with no USDA foods.
     */
    fun reviewRecipe(r: RecipeLibrary.Recipe, share: Double) {
        if (r.source == RecipeLibrary.Source.SPOONACULAR) {
            describe(RecipeLibrary.spoonText(r, share), groupName = r.name)
            return
        }
        review.clear()
        val shareText = RecipeLibrary.shareText(r, share)
        var skipped = 0
        for (l in r.lines) {
            val g0 = l.grams
            val per = l.per100
            if (g0 == null || g0 <= 0 || per == null || l.usda == null) { if (l.measure.isNotBlank()) skipped++; continue }
            if (l.kcal != null && l.kcal < 5) { skipped++; continue }       // salt, a bay leaf, water
            val g = g0 * share
            val grams = if (g < 20) Math.round(g * 10) / 10.0 else Math.round(g).toDouble()
            val c = FoodCandidate(l.usda, null, "USDA SR Legacy", per, emptyList(), l.fdcId)
            val from = when {
                l.how.startsWith("g") || l.how.startsWith("kg") || l.how.startsWith("oz") || l.how.startsWith("lb") -> "recipe gives ${l.measure}"
                else -> "recipe says \"${l.measure}\" → ${fmt(g0)} g (${l.how})"
            }
            val note = "${l.name}: $from; you eat $shareText" + if (l.guessed) ". Amount or match is a guess, check it." else ""
            val p = ParsedItem("${fmt(grams)} g ${l.name}", grams, "g", l.name)
            review += ReviewItem(p, listOf(c), 0, emptyList(), fmt(grams), note, l.guessed)
        }
        reviewGroupName = r.name
        reviewSaveMeal = true
        reviewPhoto = null
        message = "${r.name}: $shareText" + if (skipped > 0) " ($skipped seasoning line${if (skipped == 1) "" else "s"} left out)" else ""
    }

    fun deleteSavedMeal(m: SavedMeal) {
        savedMeals = savedMeals.filter { it.id != m.id }
        store.saveMeals(savedMeals)
    }

    fun deleteGroup(groupId: Long) = save(entries.filterNot { it.groupId == groupId })

    fun addEntry(food: FoodCandidate, grams: Double, groupId: Long? = null, groupName: String? = null, groupPhoto: String? = null) {
        rememberPick(food)
        save(entries + FoodEntry(nextId(), date.toString(), meal, food.displayName, food.source, grams, food.per100,
            imageUrl = food.imageUrl, extra = food.extra, groupId = groupId, groupName = groupName, groupPhoto = groupPhoto, brand = food.brand))
    }

    fun addManual(name: String, n: Nutrients) {
        save(entries + FoodEntry(nextId(), date.toString(), meal, name.ifBlank { "Quick add" }, "Entered manually", 0.0, n, manual = true))
    }

    fun readd(e: FoodEntry) {
        save(entries + e.copy(id = nextId(), date = date.toString(), meal = meal))
        message = "+1 ${e.name}"
    }

    fun deleteEntry(id: Long) = save(entries.filterNot { it.id == id })

    fun updateGrams(id: Long, grams: Double) = save(entries.map { if (it.id == id) it.copy(grams = grams) else it })

    fun recentFoods(): List<FoodEntry> =
        entries.sortedByDescending { it.id }.distinctBy { it.name.lowercase() }.take(12)

    // ------------------------------------------------------------ barcode

    fun scanned(code: String) {
        viewModelScope.launch {
            pickQuery = null
            busy = "Looking up barcode $code…"
            try {
                val c = FoodApi.lookupBarcode(code, profile.usdaKey)
                if (c == null) {
                    message = "No product found for barcode $code. Try saying or typing the food, or use Quick add."
                } else {
                    pendingGrams = c.portions.firstOrNull()?.grams ?: 100.0
                    pending = c
                }
            } catch (e: Exception) {
                message = e.message ?: "Lookup failed"
            } finally {
                busy = null
            }
        }
    }

    // ------------------------------------------------------------ search bar

    var searchResults by mutableStateOf<List<FoodCandidate>>(emptyList())
        private set
    var searchedFor by mutableStateOf<String?>(null)
        private set
    var searching by mutableStateOf(false)
        private set

    private var searchJob: Job? = null

    /** Spelling dictionary (assets/vocab.tsv.gz, built from Open Food Facts); loads in the background. */
    @kotlin.concurrent.Volatile private var spell: SpellFix? = null

    @kotlin.concurrent.Volatile private var index: ProductIndex? = null

    /** Shown under the search bar while loading, or if instant search can't start. */
    var indexStatus by mutableStateOf("loading")
        private set
    var spellStatus by mutableStateOf("loading")
        private set

    /** Foods you picked before, with what you had typed (see Picks). */
    private var picks: List<Pick> = store.loadPicks()

    /** The text that led to the food currently being added (so the pick can be remembered). */
    private var pickQuery: String? = null

    init {
        // remove meal photos nothing uses any more (retaken or never added)
        viewModelScope.launch(IO) {
            runCatching {
                // keep meal photos and food photos (custom foods, and entries/meals made from them)
                val foodPhotos = (entries.mapNotNull { it.imageUrl } + customFoods.mapNotNull { it.imageUrl } +
                    savedMeals.flatMap { m -> m.items.mapNotNull { it.first.imageUrl } })
                    .filter { it.startsWith("file:") }.map { it.removePrefix("file://").removePrefix("file:") }
                cleanUpPhotos((entries.mapNotNull { it.groupPhoto } + savedMeals.mapNotNull { it.photo } + foodPhotos).toSet())
            }
        }
        viewModelScope.launch {
            recipes = withContext(IO) {
                runCatching { RecipeLibrary.load() }
                    .onFailure { logError("Recipes failed to load", it) }
                    .getOrDefault(emptyList())
            }
        }
        viewModelScope.launch {
            index = ProductIndex.open()
            indexStatus = if (index != null) "ready" else "off (${ProductIndex.lastError ?: "unknown error"})"
            refreshLive()
        }
        viewModelScope.launch {
            spell = withContext(Dispatchers.Default) {
                runCatching {
                    val text = readResourceText("files/vocab.tsv") ?: error("dictionary not included in this build")
                    SpellFix.parse(text.lineSequence()).also { FoodIcons.spell = it }
                }.onFailure {
                    spellStatus = "off (${it::class.simpleName}: ${it.message})"
                    logError("Dictionary failed to load", it)
                }.getOrNull()
            }
            if (spell != null) spellStatus = "ready"
            refreshLive()
        }
    }

    /** What the user typed, when the search was auto-corrected (for "Search instead for …"). */
    var correctedFrom by mutableStateOf<String?>(null)
        private set

    // ------------------------------------------------------------ live results as you type

    var liveResults by mutableStateOf<List<FoodCandidate>>(emptyList())
        private set
    /** When live results needed a spelling fix, what was actually matched. */
    var liveMatched by mutableStateOf<String?>(null)
        private set
    var liveFor by mutableStateOf("")
        private set
    private var liveJob: Job? = null

    private var liveText = ""

    /** Re-run instant search once the index/dictionary finish loading. */
    private fun refreshLive() { if (liveText.isNotBlank()) live(liveText) }

    fun live(typed: String) {
        liveText = typed
        liveJob?.cancel()
        if (typed.trim().length < 2) { liveResults = emptyList(); liveMatched = null; liveFor = ""; return }
        liveJob = viewModelScope.launch {
            delay(120)   // wait for a pause in typing
            val hits = withContext(IO) {
                runCatching { index?.search(typed, spell) }
                    .onFailure { indexStatus = "error (${it::class.simpleName}: ${it.message})" }
                    .getOrNull()
            }
            // the food itself before things made with it ("banana" → bananas before banana chips)
            val fromIndex = SearchRank.byFit(hits?.usedQuery ?: typed, hits?.items ?: emptyList(), spell)
            liveResults = (customMatches(typed) + Picks.boost(fromIndex, picks, typed)).take(30)
            liveMatched = if (hits != null && !hits.exact && hits.items.isNotEmpty()) hits.usedQuery else null
            liveFor = typed
        }
    }

    val hasIndex: Boolean get() = index != null

    suspend fun suggest(typed: String): List<String> =
        withContext(Dispatchers.Default) { spell?.suggest(typed) ?: emptyList() }

    fun search(query: String, exact: Boolean = false) {
        val typed = SearchRank.normalize(query)
        if (typed.length < 2) return
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            searching = true
            searchResults = emptyList()
            val fixed = if (exact) null else withContext(Dispatchers.Default) { spell?.correct(typed) }
            val q = if (fixed != null && fixed.changed) SearchRank.normalize(fixed.query) else typed
            correctedFrom = if (q != typed) typed else null
            searchedFor = q
            val key = profile.usdaKey
            var generic: List<FoodCandidate> = emptyList()
            var off: List<FoodCandidate> = emptyList()
            var usdaBranded: List<FoodCandidate> = emptyList()
            var firstError: Throwable? = null
            val local = withContext(IO) { index?.search(q, spell)?.items ?: emptyList() }
            fun publish() {
                val branded = SearchRank.byFit(q, SearchRank.rankBranded(q, local + off + usdaBranded, limit = 40), spell)
                searchResults = customMatches(query) + Picks.boost(SearchRank.merge(q, SearchRank.byFit(q, generic, spell), branded), picks, query)
            }
            publish()
            try {
                coroutineScope {
                    launch { runCatching { FoodApi.searchFoods(q, key) }.onSuccess { generic = it; publish() }.onFailure { firstError = firstError ?: it } }
                    launch {
                        runCatching { FoodApi.searchOpenFoodFacts(q) }
                            .onSuccess { off = it; publish() }
                            .onFailure { firstError = firstError ?: it }
                        // Few hits? Try once more with a simpler spelling, or what the user actually typed.
                        val retry = SearchRank.simplified(q) ?: correctedFrom
                        if (retry != null && off.size < 8) {
                            runCatching { FoodApi.searchOpenFoodFacts(retry) }.onSuccess { more ->
                                off = off + more
                                publish()
                            }
                        }
                    }
                    launch { runCatching { FoodApi.searchBranded(q, key) }.onSuccess { usdaBranded = it; publish() } }
                }
                if (searchResults.isEmpty()) firstError?.let { message = it.message }
            } finally {
                searching = false
            }
            loadPhotos(q)
        }
    }

    /** Finds missing brand photos (several at once) and starts downloading every photo before it scrolls into view. */
    private suspend fun loadPhotos(q: String) {
        val missing = searchResults.filter { it.imageUrl == null && it.gtin != null }.take(15)
        if (missing.isNotEmpty()) {
            val found: Map<String, String?> = coroutineScope {
                missing.map { c -> async { c.gtin!! to FoodApi.productImage(c.gtin) } }.awaitAll().toMap()
            }
            if (searchedFor == q) {
                searchResults = searchResults.map { c -> found[c.gtin]?.let { c.copy(imageUrl = it) } ?: c }
            }
        }
    }

    fun clearSearch() {
        searchJob?.cancel()
        correctedFrom = null
        searching = false
        searchResults = emptyList()
        searchedFor = null
    }

    /** Loads serving sizes for a search result, then opens the portion dialog. */
    fun pickResult(c: FoodCandidate, typed: String? = null) {
        pickQuery = typed ?: correctedFrom ?: searchedFor
        if (c.source == CUSTOM_SOURCE) {
            pendingGrams = c.portions.firstOrNull()?.grams ?: 100.0
            pending = c.copy(portions = c.portions + Portion("100 g", 100.0))
            return
        }
        viewModelScope.launch {
            busy = "Loading serving sizes…"
            try {
                val portions = FoodApi.portionsFor(c, profile.usdaKey)
                val image = c.imageUrl ?: c.gtin?.let { FoodApi.productImage(it) }
                pendingGrams = portions.firstOrNull()?.grams ?: 100.0
                pending = c.copy(portions = portions, imageUrl = image)
            } catch (e: Exception) {
                pendingGrams = 100.0
                pending = c.copy(portions = c.portions + Portion("100 g", 100.0))
                message = e.message
            } finally {
                busy = null
            }
        }
    }

    // ------------------------------------------------------------ speech / text

    /**
     * Matches for one spoken/typed food. If a brand was named, that brand's products come first
     * (offline index, then online brand search); generic USDA foods follow as alternatives.
     */
    private suspend fun findCandidates(food: String, key: String): List<FoodCandidate> {
        val branded = withContext(IO) { MealMatcher.brandedHits(food, index, spell) }.toMutableList()
        val corrected = spell?.correct(food)?.takeIf { it.changed }?.query ?: food   // "what bread" → "white bread"
        // USDA's own order puts "Chicken, canned, no broth" first for "chicken broth": rank by what the food is
        val generic = runCatching { SearchRank.byFit(corrected, FoodApi.searchFoods(corrected, key), spell) }
        val wordsSayBrand = branded.isNotEmpty() ||
            (spell?.correct(food)?.query ?: food).let { q -> SpellFix.tokenize(q).size >= 2 && generic.getOrNull().orEmpty().none { SearchRank.missingWords(q, it) == 0 } }
        if (branded.isEmpty() && wordsSayBrand) {
            // not in the offline index: ask the online brand databases
            val q = SearchRank.normalize(spell?.correct(food)?.query ?: food)
            val online = (runCatching { FoodApi.searchOpenFoodFacts(q) }.getOrNull().orEmpty() +
                runCatching { FoodApi.searchBranded(q, key) }.getOrNull().orEmpty())
            // the brand alone isn't enough: Great Value Puff Corn is no match for "great value white bread"
            branded += SearchRank.byFit(q, SearchRank.rankBranded(q, online).filter {
                SearchRank.brandMentioned(q, it.brand) && SearchRank.fitPenalty(q, it, spell) < 10.0
            }, spell)
        }
        val others = if (branded.isNotEmpty()) withContext(IO) {
            MealMatcher.otherBrands(food, branded.first().brand, index, spell)
        } else emptyList()
        val list = if (branded.isNotEmpty()) branded.take(12) + others.take(8) + generic.getOrDefault(emptyList()).take(10)
        else generic.getOrThrow().take(15)
        return Picks.boost(list, picks, food)
    }

    /** For picking a cup size by shape: how many products name the food together with a word. */
    private val affinity: (String, String) -> Int = { a, b -> index?.countWith(a, b) ?: 0 }

    private suspend fun fixCountAmount(p: ParsedItem, cands: List<FoodCandidate>, r: Resolution, key: String): Resolution =
        MealMatcher.fixCountAmount(p, cands, r, key, spell)

    /** [groupName]: group the foods as this meal (a meal idea), whatever the words say. */
    fun describe(text: String, groupName: String? = null, saveMeal: Boolean = true) {
        val parsed = SpeechParser.parse(text)
        parsed.meal?.let { meal = it }
        if (parsed.items.isEmpty()) {
            message = "Couldn't find any foods in “$text”. Try e.g. “2 eggs and a slice of toast”."
            return
        }
        reviewGroupName = groupName ?: parsed.dish?.replaceFirstChar { it.uppercase() }
        reviewSaveMeal = saveMeal
        reviewPhoto = null
        viewModelScope.launch {
            review.clear()
            val key = profile.usdaKey
            try {
                // keep product names with "and" in them together ("brown sugar and cinnamon … Philadelphia")
                val items = withContext(IO) {
                    MealMatcher.separate(parsed.items, index, spell)
                }
                items.forEachIndexed { i, p ->
                    busy = "Looking up “${p.food}” (${i + 1} of ${items.size})…"
                    review += lookUp(p, key)
                }
            } catch (e: Exception) {
                message = e.message ?: "Lookup failed"
            } finally {
                busy = null
            }
        }
    }

    /** One review card: best matches, grams, and a Split suggestion when it may be several foods. */
    private suspend fun lookUp(p: ParsedItem, key: String): ReviewItem {
        val cands = findCandidates(p.food, key)
        // a poor or missing match on several words may be foods said together: offer to split it
        val unsure = SpellFix.tokenize(p.food).size >= 2 &&
            (cands.isEmpty() || SearchRank.fitPenalty(spell?.correct(p.food)?.query ?: p.food, cands[0], spell) >= 4.0)
        val split = if (unsure) withContext(IO) { MealMatcher.bestSplit(p.food, index, spell, force = true) } else null
        if (cands.isEmpty()) {
            return ReviewItem(p, emptyList(), 0, emptyList(), "", "No match in USDA for “${p.food}”. Try different words or Quick add.", true, split)
        }
        val portions = FoodApi.portionsFor(cands[0], key)
        val r0 = fixCountAmount(p, cands, withContext(IO) { PortionResolver.resolve(p, portions, affinity) }, key)
        val r = withContext(IO) { MealMatcher.fixVolumeAmount(p, cands, r0, index, spell) }
        return ReviewItem(p, cands, 0, portions, fmt(r.grams), r.note, r.warn, split)
    }

    /** Edit button: look up the corrected words again in place of this card (one or more foods). */
    fun editReview(index: Int, text: String) {
        val item = review.getOrNull(index) ?: return
        val parsed = SpeechParser.parse(text).items
        if (parsed.isEmpty()) { message = "Couldn't find a food in “$text”."; return }
        viewModelScope.launch {
            busy = "Looking up “${text.trim()}”…"
            try {
                val items = withContext(IO) { MealMatcher.separate(parsed, index = this@MainViewModel.index, spell = spell) }
                val cards = items.map { lookUp(it, profile.usdaKey) }
                val i = review.indexOf(item)
                if (i >= 0) { review.removeAt(i); review.addAll(i, cards) }
            } catch (e: Exception) {
                message = e.message ?: "Lookup failed"
            } finally {
                busy = null
            }
        }
    }

    /**
     * Picked from the instant matches while editing: this product for the card, with the amount from
     * the edited words ("1/4 cup great value green beans"). Remembered for those words next time.
     */
    fun editReviewPick(index: Int, text: String, c: FoodCandidate) {
        val item = review.getOrNull(index) ?: return
        val p = SpeechParser.parseItem(text.trim())?.copy(original = text.trim()) ?: item.parsed
        picks = Picks.record(picks, c, p.food)
        store.savePicks(picks)
        review[index] = item.copy(parsed = p, candidates = listOf(c) + item.candidates.filter { Picks.keyOf(it) != Picks.keyOf(c) },
            selected = 0, split = null)
        selectCandidate(index, 0)
    }

    /** Split button: replace the card with one card per food. */
    fun splitReview(index: Int) {
        val item = review.getOrNull(index) ?: return
        val pieces = MealMatcher.splitItem(item.parsed, item.split)
        if (pieces.size < 2) return
        viewModelScope.launch {
            busy = "Splitting…"
            try {
                val cards = pieces.map { lookUp(it, profile.usdaKey) }
                val i = review.indexOf(item)
                if (i >= 0) { review.removeAt(i); review.addAll(i, cards) }
            } catch (e: Exception) {
                message = e.message ?: "Lookup failed"
            } finally {
                busy = null
            }
        }
    }

    fun selectCandidate(index: Int, choice: Int) {
        val item = review.getOrNull(index) ?: return
        val c = item.candidates.getOrNull(choice) ?: return
        viewModelScope.launch {
            busy = "Loading serving sizes…"
            try {
                val portions = FoodApi.portionsFor(c, profile.usdaKey)
                val others = listOf(c) + item.candidates.filter { it != c }
                val r0 = fixCountAmount(item.parsed, others,
                    withContext(IO) { PortionResolver.resolve(item.parsed, portions, affinity) }, profile.usdaKey)
                val r = withContext(IO) { MealMatcher.fixVolumeAmount(item.parsed, others, r0, this@MainViewModel.index, spell) }
                val i = review.indexOf(item)
                if (i >= 0) review[i] = item.copy(selected = choice, portions = portions, gramsText = fmt(r.grams), note = r.note, warn = r.warn)
            } catch (e: Exception) {
                message = e.message ?: "Lookup failed"
            } finally {
                busy = null
            }
        }
    }

    /** Instant search used by the match chooser. */
    suspend fun quickSearch(text: String): List<FoodCandidate> {
        if (text.trim().length < 2) return emptyList()
        val hits = withContext(IO) { runCatching { index?.search(text, spell) }.getOrNull() }
        return customMatches(text) + Picks.boost(SearchRank.byFit(hits?.usedQuery ?: text, hits?.items.orEmpty(), spell), picks, text)
    }

    /** The user picked a product in the chooser that wasn't in the original list. */
    fun useNewCandidate(i: Int, c: FoodCandidate) {
        val item = review.getOrNull(i) ?: return
        review[i] = item.copy(candidates = listOf(c) + item.candidates.filter { Picks.keyOf(it) != Picks.keyOf(c) }, selected = 0)
        selectCandidate(i, 0)
    }

    fun setReviewGrams(index: Int, text: String) {
        review.getOrNull(index)?.let { review[index] = it.copy(gramsText = text, note = null, warn = false) }
    }

    fun removeReview(index: Int) {
        if (index in review.indices) review.removeAt(index)
    }

    fun reviewTotal(): Nutrients = review.fold(Nutrients.ZERO) { acc, r ->
        val c = r.candidate; val g = r.grams
        if (c != null && g != null) acc + c.per100.forGrams(g) else acc
    }

    fun commitReview() {
        var n = 0
        val name = reviewGroupName?.trim()?.ifBlank { null }
        val gid = if (name != null) nextId() else null
        val photo = if (name != null) reviewPhoto else null
        val added = mutableListOf<Pair<FoodCandidate, Double>>()
        review.forEach { r ->
            val c = r.candidate; val g = r.grams
            if (c != null && g != null) {
                pickQuery = r.parsed.food   // remember this choice for next time
                addEntry(c, g, gid, name, photo)
                added += c to g
                n++
            }
        }
        if (name != null && reviewSaveMeal && added.size >= 2) upsertMeal(name, added, photo)
        review.clear()
        reviewGroupName = null
        reviewPhoto = null
        message = if (name != null) "+ $name ($n items) → ${meal.label}" else "Added $n item${if (n == 1) "" else "s"} to ${meal.label}"
    }
    // ------------------------------------------------------------ training

    var workouts by mutableStateOf(store.loadWorkouts().map { w ->
        // older workouts had no weight-training estimate
        if (w.liftKcal == null && w.lifts.isNotEmpty()) w.copy(liftKcal = Burn.liftKcal(w, profile.weightKg)) else w
    })
        private set
    var routines by mutableStateOf(store.loadRoutines())
        private set
    var weights by mutableStateOf(store.loadWeights().sortedBy { it.date })
        private set

    // ---------------------------------------------------------------- today's missions
    var missions by mutableStateOf(store.loadMissions())
        private set
    private var ticks by mutableStateOf(store.loadTicks())

    fun saveMissions(list: List<MissionDef>) {
        // the built-in four can be reordered but never dropped
        val kept = list + Missions.DEFAULTS.filter { d -> list.none { it.kind == d.kind } }
        missions = kept
        store.saveMissions(kept)
        refreshXp()
    }

    /** Show the one-time prompt to pick training days (Train is no longer every day). */
    var askTrainDays by mutableStateOf(!store.loadTrainDaysAsked())
        private set

    /** Train's days from the one-time prompt (at least [Missions.MIN_TRAIN_DAYS]). */
    fun setTrainDays(days: Set<Int>) {
        if (days.size < Missions.MIN_TRAIN_DAYS) return
        val list = missions.ifEmpty { Missions.DEFAULTS }.let { l ->
            if (l.any { it.kind == "train" }) l else l + Missions.DEFAULTS.first { it.kind == "train" }
        }
        saveMissions(list.map { if (it.kind == "train") it.copy(days = Missions.daysToSave(days)) else it })
        store.saveTrainDaysAsked()
        askTrainDays = false
    }

    /** Weekly schedule: new days for each mission by id. */
    fun saveSchedule(days: Map<Long, Set<Int>>) {
        saveMissions(missions.map { d ->
            val s = days[d.id] ?: return@map d
            if (s.size < Missions.minDays(d)) d else d.copy(days = Missions.daysToSave(s))
        })
    }

    fun ticked(date: String, id: Long): Boolean = ticks.any { it.date == date && id in it.ids }

    fun toggleTick(date: String, id: Long) {
        val cur = ticks.firstOrNull { it.date == date }?.ids.orEmpty()
        val next = if (id in cur) cur - id else cur + id
        val cutoff = today().minusDays(3650).toString()
        ticks = (ticks.filter { it.date != date && it.date >= cutoff } + MissionTicks(date, next)).filter { it.ids.isNotEmpty() }
        store.saveTicks(ticks)
        refreshXp()
    }

    // ---------------------------------------------------------------- XP, levels and ranks
    private var xpDays: Map<String, DayXp> = store.loadXpDays().associateBy { it.date }
    var levelInfo by mutableStateOf(Levels.info(Levels.total(xpDays.values)))
        private set
    var xpToday by mutableStateOf(0)
        private set
    /** Set when you've just gone up a rank: old rank to new rank. */
    var levelUp by mutableStateOf<Pair<Int, Int>?>(null)

    /**
     * Records how the last 3 days went (earlier days stay as they were, so changing missions later
     * doesn't take XP away). The first time, it fills in every day you've logged so past work counts.
     */
    fun refreshXp() {
        val t = today()
        val ledger = xpDays.toMutableMap()
        val byDayEntries = entries.groupBy { it.date }
        val byDayWorkouts = workouts.groupBy { it.date }
        fun record(d: kotlinx.datetime.LocalDate) {
            val k = d.toString()
            val ms = missionsOn(this, d, byDayEntries[k].orEmpty(), byDayWorkouts[k].orEmpty().sortedBy { it.id })
            ledger[k] = DayXp(k, ms.count { it.done }, ms.size)
        }
        if (ledger.isEmpty()) {
            val first = (entries.map { it.date } + workouts.map { it.date } + weights.map { it.date }).minOrNull()
                ?.let { runCatching { kotlinx.datetime.LocalDate.parse(it) }.getOrNull() }
            if (first != null) {
                var d = maxOf(first, t.minusDays(730))
                while (d < t.minusDays(2)) { record(d); d = d.plusDays(1) }
            }
        }
        for (k in 0..2) record(t.minusDays(k))
        // drop all-empty days to keep it small
        val kept = ledger.filterValues { it.done > 0 || it.date >= t.minusDays(2).toString() }
        val changed = kept != xpDays
        xpDays = kept
        if (changed) store.saveXpDays(kept.values.sortedBy { it.date })
        val per = Levels.perDay(kept.values)
        val info = Levels.info(per.values.sum())
        if (info.xp != levelInfo.xp) profileDirty = true
        levelInfo = info
        xpToday = per[t.toString()] ?: 0
        val seen = store.loadRankSeen()
        if (seen == null) store.saveRankSeen(info.rank)
        else if (info.rank > seen) {
            levelUp = seen to info.rank
            store.saveRankSeen(info.rank)
        }
    }

    val dayWorkouts: List<Workout> get() = workouts.filter { it.date == date.toString() }.sortedBy { it.id }
    val records: List<PersonalRecord> get() = Exercises.records(workouts)
    fun weightOn(day: String): WeighIn? = weights.firstOrNull { it.date == day }

    /** Latest weigh-in (kg) on or before [day], or the weight in Settings. */
    fun weightKgOn(day: String): Double = weights.lastOrNull { it.date <= day }?.kg ?: profile.weightKg

    fun newId(): Long = maxOf((workouts.maxOfOrNull { it.id } ?: 0L) + 1, (routines.maxOfOrNull { it.id } ?: 0L) + 1, nowMillis())

    fun saveWorkout(w0: Workout) {
        val w = w0.copy(liftKcal = Burn.liftKcal(w0, weightKgOn(w0.date)))
        val old = workouts.firstOrNull { it.id == w.id }
        workouts = workouts.filter { it.id != w.id } + w
        store.saveWorkouts(workouts)
        old?.let { markDirty(it.date) }
        markDirty(w.date)
        val beat = newRecords(w, old)
        message = if (beat.isNotEmpty()) "New PR: " + beat.joinToString(", ") else "Saved ${w.name}"
    }

    /** Exercises where this workout set a new best (estimated 1-rep max). */
    private fun newRecords(w: Workout, old: Workout?): List<String> {
        val before = Exercises.records(workouts.filter { it.id != w.id && it.date <= w.date })
            .associateBy { it.exercise.lowercase() }
        val after = Exercises.records(listOf(w))
        return after.filter { r -> before[r.exercise.lowercase()]?.let { r.e1rm > it.e1rm + 0.01 } ?: false }
            .map { "${it.exercise} ${weightText(it.kg, profile.metric)} × ${it.reps}" }
            .takeIf { old == null || it.isNotEmpty() } ?: emptyList()
    }

    fun deleteWorkout(w: Workout) {
        workouts = workouts.filter { it.id != w.id }
        store.saveWorkouts(workouts)
        markDirty(w.date)
    }

    fun workoutFromRoutine(r: Routine): Workout = Workout(
        id = newId(), date = date.toString(), name = r.name,
        lifts = r.exercises.map { e ->
            LiftLog(e.exercise, List(e.sets) { LiftSet(if (e.toFailure) 0 else e.reps, e.kg ?: lastSets(e.exercise)?.lastOrNull()?.kg ?: 0.0, e.toFailure) },
                e.rest, e.restAfter, e.superset)
        },
    )

    /** Sets from the last time you did this exercise (to start from). */
    fun lastSets(exercise: String): List<LiftSet>? = workouts.sortedByDescending { it.date + it.id.toString().padStart(15, '0') }
        .firstNotNullOfOrNull { w -> w.lifts.firstOrNull { it.exercise.equals(exercise, true) && it.sets.isNotEmpty() }?.sets }

    fun saveRoutine(r: Routine) {
        routines = routines.filter { it.id != r.id } + r
        store.saveRoutines(routines)
        profileDirty = true
        scheduleSync()
        message = "Saved routine ${r.name}"
    }

    fun deleteRoutine(r: Routine) {
        routines = routines.filter { it.id != r.id }
        store.saveRoutines(routines)
        profileDirty = true
        scheduleSync()
    }

    /** Weigh-in for a day. The newest one also becomes your weight in Settings, so calorie targets follow it. */
    fun logWeight(day: String, kg: Double) {
        weights = (weights.filter { it.date != day } + WeighIn(day, kg)).sortedBy { it.date }
        store.saveWeights(weights)
        markDirty(day)
        if (weights.last().date == day) {
            profile = profile.copy(weightKg = kg)
            store.saveProfile(profile)
            profileChanged()
        }
    }

    fun deleteWeight(day: String) {
        weights = weights.filter { it.date != day }
        store.saveWeights(weights)
        markDirty(day)
    }

    // ------------------------------------------------------------ sync with your brother

    val cloud = Cloud(store)
    var account by mutableStateOf(cloud.account)
        private set
    /** Last sync problem (shown on the Bros tab), or null when the last sync worked. */
    var syncError by mutableStateOf<String?>(null)
        private set
    var lastSynced by mutableStateOf<Long?>(null)
        private set
    var authBusy by mutableStateOf(false)
        private set

    private val dirty = store.loadDirty().toMutableSet()
    private var profileDirty = true
    private var syncJob: Job? = null
    private val syncLock = kotlinx.coroutines.sync.Mutex()

    val pendingUploads: Int get() = dirty.size

    fun markDirty(day: String) {
        dirty += day
        store.saveDirty(dirty)
        scheduleSync()
    }

    /** Goals or settings changed: they show on today's card and your profile. */
    fun profileChanged() {
        profileDirty = true
        markDirty(today().toString())
    }

    fun scheduleSync(delayMs: Long = 2500) {
        if (!cloud.configured || !account.signedIn) return
        syncJob?.cancel()
        syncJob = viewModelScope.launch { delay(delayMs); pushNow() }
    }

    fun goals(): Goals = targets.let { Goals(it.calories, it.protein, it.carbs, it.fat) }

    fun dayShare(day: String) = DayShare(
        date = day,
        goals = goals(),
        entries = entries.filter { it.date == day }.map { it.copy(groupPhoto = null) },   // photos stay on the phone
        workouts = workouts.filter { it.date == day },
        weightKg = weightOn(day)?.kg,
        updatedAt = nowMillis(),
    )

    fun profileShare() = ProfileShare(
        name = account.name,
        metric = profile.metric,
        goals = goals(),
        goal = if (profile.customCalories != null) "Custom calorie target" else profile.goal.label,
        routines = routines,
        weightKg = weights.lastOrNull()?.kg ?: profile.weightKg.takeIf { profile.configured },
        startWeightKg = weights.firstOrNull()?.kg,
        updatedAt = nowMillis(),
        messages = sentMessages,
        seenMessages = seenMessages.takeLast(100),
        xp = levelInfo.xp,
    )

    // ------------------------------------------------------------ messages (Android → iPhone)

    var sentMessages by mutableStateOf(store.loadSent())
        private set
    private var seenMessages by mutableStateOf(store.loadSeen())

    /** Sends a note to [toUid]; it pops up in his app the next time it checks (every 30 s while open). */
    fun sendMessage(toUid: String, text: String) {
        val t = text.trim().take(300)
        if (t.isEmpty()) return
        val m = BroMessage(id = maxOf(nowMillis(), (sentMessages.maxOfOrNull { it.id } ?: 0) + 1), to = toUid, text = t, sentAt = nowMillis())
        sentMessages = (sentMessages + m).takeLast(20)
        store.saveSent(sentMessages)
        profileDirty = true
        viewModelScope.launch {
            pushNow()
            val to = friends.firstOrNull { it.uid == toUid }?.name?.ifBlank { null } ?: broName ?: "your brother"
            message = if (syncError == null) "Sent to $to. It pops up in $to's app the next time it checks."
            else "Saved, but not sent yet: $syncError It'll go out on the next sync."
        }
    }

    /** True once the brother's app has shown [m] to him. */
    fun wasSeen(m: BroMessage): Boolean =
        friends.firstOrNull { it.uid == m.to }?.profile?.seenMessages?.contains(m.id) == true

    /** Messages for you that you haven't dismissed yet, oldest first, with the sender's name. */
    val incomingMessages: List<Pair<String, BroMessage>>
        get() = friends.flatMap { f ->
            f.profile?.messages.orEmpty()
                .filter { it.to == account.uid && it.id !in seenMessages }
                .map { f.name.ifBlank { "Your brother" } to it }
        }.sortedBy { it.second.sentAt }

    fun dismissMessage(m: BroMessage) {
        seenMessages = (seenMessages + m.id).takeLast(200)
        store.saveSeen(seenMessages)
        profileDirty = true
        scheduleSync(0)
    }

    /** Uploads changed days and your profile. Safe to call any time. */
    suspend fun pushNow() {
        if (!cloud.configured || !account.signedIn) return
        syncLock.withLock {
            try {
                cloud.ensureCode()
                if (profileDirty) { cloud.putProfile(profileShare()); profileDirty = false }
                for (d in dirty.toList()) {
                    cloud.putDay(dayShare(d))
                    dirty -= d
                    store.saveDirty(dirty)
                }
                syncError = null
                lastSynced = nowMillis()
            } catch (e: Exception) {
                syncError = e.message ?: "Sync failed"
            } finally {
                account = cloud.account
            }
        }
    }

    fun signUp(name: String, email: String, password: String) = authRun { cloud.signUp(name, email, password) }
    fun signIn(email: String, password: String) = authRun { cloud.signIn(email, password) }

    private fun authRun(block: suspend () -> Unit) {
        if (authBusy) return
        viewModelScope.launch {
            authBusy = true
            try {
                block()
                account = cloud.account
                afterSignIn()
            } catch (e: Exception) {
                message = e.message ?: "Sign-in failed"
            } finally {
                authBusy = false
                account = cloud.account
            }
        }
    }

    private suspend fun afterSignIn() {
        // The log on this phone belongs to whoever was signed in when it was made. If someone else
        // signs in, put that log away instead of uploading it to the wrong account.
        val owner = store.loadOwner()
        if (owner.isNotBlank() && owner != account.uid) {
            entries = emptyList(); store.saveEntries(entries)
            workouts = emptyList(); store.saveWorkouts(workouts)
            weights = emptyList(); store.saveWeights(weights)
            routines = emptyList(); store.saveRoutines(routines)
            dirty.clear(); store.saveDirty(dirty)
        }
        store.saveOwner(account.uid)
        if (entries.isEmpty() && workouts.isEmpty() && weights.isEmpty()) {
            // new phone or reinstall: bring back your history from the cloud
            val days = runCatching { cloud.fetchDays(account.uid, today().minusDays(730).toString()) }.getOrDefault(emptyList())
            if (days.isNotEmpty()) {
                entries = days.flatMap { it.entries }
                store.saveEntries(entries)
                workouts = days.flatMap { it.workouts }
                store.saveWorkouts(workouts)
                weights = days.mapNotNull { d -> d.weightKg?.let { WeighIn(d.date, it) } }.sortedBy { it.date }
                store.saveWeights(weights)
                message = "Restored ${days.size} days from your account"
            }
            runCatching { cloud.fetchProfile(account.uid) }.getOrNull()?.second?.let { p ->
                if (routines.isEmpty() && p.routines.isNotEmpty()) { routines = p.routines; store.saveRoutines(routines) }
            }
        } else {
            // share recent history so your brother sees more than today
            val since = today().minusDays(60).toString()
            (entries.map { it.date } + workouts.map { it.date } + weights.map { it.date })
                .filter { it >= since }.forEach { dirty += it }
            store.saveDirty(dirty)
        }
        profileDirty = true
        pushNow()
        refreshFriends()
    }

    fun signOut() {
        syncJob?.cancel()
        // anything not uploaded yet stays queued for this account if it signs back in
        cloud.signOut()
        account = cloud.account
        friends = emptyList()
        syncError = null
    }

    fun rename(name: String) {
        if (name.isBlank()) return
        cloud.rename(name)
        account = cloud.account
        profileDirty = true
        scheduleSync(0)
    }

    // ------------------------------------------------------------ friends

    /** A friend's shared data. [waiting] = they haven't added your code yet, so their data is hidden. */
    data class Friend(
        val uid: String,
        val name: String,
        val waiting: Boolean,
        val profile: ProfileShare? = null,
        val days: List<DayShare> = emptyList(),
        val error: String? = null,
    ) {
        fun day(d: String): DayShare? = days.firstOrNull { it.date == d }
    }

    /** The name your brother chose when he signed up (from his profile or his friend code); null until you've added his code. */
    val broName: String?
        get() = (friends.firstOrNull { it.name.isNotBlank() }?.name
            ?: account.friendNames.values.firstOrNull { it.isNotBlank() })?.trim()?.ifBlank { null }

    var friends by mutableStateOf<List<Friend>>(emptyList())
        private set
    var friendsLoading by mutableStateOf(false)
        private set
    var friendsLoadedAt by mutableStateOf<Long?>(null)
        private set

    fun addFriend(code: String) {
        viewModelScope.launch {
            try {
                val found = cloud.lookupCode(code)
                when {
                    found == null -> message = "No one has the code ${code.trim().uppercase()}. Check it with your brother."
                    found.first == account.uid -> message = "That's your own code. Send it to your brother, and type in his."
                    else -> {
                        cloud.setFriends(account.friends + found.first, account.friendNames + (found.first to found.second))
                        account = cloud.account
                        profileDirty = true
                        pushNow()
                        refreshFriends()
                        val n = found.second.ifBlank { "your brother" }
                        message = "Added $n. Once $n adds your code (${account.code}), you'll see each other's progress."
                    }
                }
            } catch (e: Exception) {
                message = e.message ?: "Couldn't add that code"
            }
        }
    }

    fun removeFriend(uid: String) {
        cloud.setFriends(account.friends - uid, account.friendNames - uid)
        account = cloud.account
        friends = friends.filter { it.uid != uid }
        profileDirty = true
        scheduleSync(0)
    }

    fun refreshFriends() {
        if (!cloud.configured || !account.signedIn || friendsLoading) return
        viewModelScope.launch {
            friendsLoading = true
            try {
                val since = today().minusDays(41).toString()
                friends = account.friends.map { uid ->
                    val known = account.friendNames[uid].orEmpty()
                    try {
                        val p = cloud.fetchProfile(uid)
                        if (p == null) Friend(uid, known, waiting = true)
                        else Friend(uid, p.first.ifBlank { known }, waiting = false, profile = p.second, days = cloud.fetchDays(uid, since))
                    } catch (e: Cloud.PermissionDenied) {
                        Friend(uid, known, waiting = true)
                    } catch (e: Exception) {
                        Friend(uid, known, waiting = false, error = e.message)
                    }
                }
                friendsLoadedAt = nowMillis()
            } finally {
                friendsLoading = false
            }
        }
    }

    /** Your own last [n] days, shaped like a friend's, for side-by-side views. */
    fun myDays(n: Int = 42): List<DayShare> {
        val t = today()
        return (0 until n).map { dayShare(t.minusDays(it).toString()) }
    }

    init {
        if (dirty.isNotEmpty()) scheduleSync(4000)
        if (account.signedIn) refreshFriends()
    }
}
