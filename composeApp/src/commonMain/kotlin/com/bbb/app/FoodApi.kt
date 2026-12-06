package com.bbb.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.bbb.json.JSONArray
import com.bbb.json.JSONObject

class FoodApiException(message: String) : Exception(message)

/**
 * Nutrition sources:
 *  - USDA FoodData Central (https://fdc.nal.usda.gov) — the US government's food composition
 *    database. Used for spoken/typed foods (Foundation, SR Legacy and FNDDS survey foods) and as a
 *    barcode backup (Branded foods, taken from manufacturers' labels).
 *  - Open Food Facts (https://world.openfoodfacts.org) — open barcode database of packaged foods.
 */
object FoodApi {
    private const val USER_AGENT = "BrokeBackBrothers/1.0 (personal calorie and workout tracker)"
    private const val USDA = "https://api.nal.usda.gov/fdc/v1"
    private val GENERIC_TYPES = listOf("Foundation", "SR Legacy", "Survey (FNDDS)")

    private val searchCache = ConcurrentHashMap<String, List<FoodCandidate>>()
    private val portionCache = ConcurrentHashMap<Long, List<Portion>>()
    private val imageCache = ConcurrentHashMap<String, String>()   // "" = no photo

    private fun enc(s: String) = urlEncode(s)

    private fun JSONObject.str(key: String): String =
        if (!has(key) || isNull(key)) "" else optString(key).trim()

    private fun request(url: String, postBody: String? = null, timeoutMs: Int = 25_000): String? {
        try {
            val res = Http.request(
                url, method = if (postBody != null) "POST" else "GET", body = postBody,
                headers = mapOf("User-Agent" to USER_AGENT, "Accept" to "application/json"), timeoutMs = timeoutMs,
            )
            return when (val code = res.code) {
                200 -> res.body
                404 -> null
                429 -> throw FoodApiException(
                    "USDA lookup limit reached. Add your own free USDA API key in Settings — " +
                        "the shared DEMO_KEY only allows a few lookups per hour."
                )
                401, 403 -> throw FoodApiException("The USDA API key was rejected. Check it in Settings.")
                else -> throw FoodApiException("The food database returned an error ($code). Try again.")
            }
        } catch (e: FoodApiException) {
            throw e
        } catch (e: NetworkException) {
            throw FoodApiException("Network error — check your internet connection.")
        }
    }

    // ---------------------------------------------------------------- barcodes

    suspend fun lookupBarcode(raw: String, usdaKey: String): FoodCandidate? = withContext(IO) {
        val code = raw.filter { it.isDigit() }
        if (code.length < 6) throw FoodApiException("That doesn't look like a food barcode.")
        val variants = linkedSetOf(code)
        if (code.length == 12) variants += "0$code"                      // UPC-A → EAN-13
        if (code.length == 13 && code.startsWith("0")) variants += code.substring(1)
        if (code.length == 8) upcEtoA(code)?.let { variants += it; variants += "0$it" }

        var foundWithoutNutrition: String? = null
        var suspect: FoodCandidate? = null
        for (v in variants) {
            val (cand, name) = openFoodFacts(v)
            // Open Food Facts is typed in by volunteers: if its numbers don't add up (calories vs macros),
            // check the manufacturer's label data in USDA's branded foods before trusting it
            if (cand != null && cand.per100.sanityWarning() == null) return@withContext cand
            if (cand != null && suspect == null) suspect = cand
            if (name != null) foundWithoutNutrition = name
        }
        val usda = try { usdaBranded(variants.toList(), usdaKey) } catch (e: FoodApiException) {
            if (foundWithoutNutrition == null && suspect == null) throw e else null
        }
        if (usda != null && (suspect == null || usda.per100.sanityWarning() == null)) return@withContext usda
        if (suspect != null) return@withContext suspect
        if (foundWithoutNutrition != null) {
            throw FoodApiException(
                "Found “$foundWithoutNutrition”, but the database has no nutrition facts for it. " +
                    "Use Quick add with the numbers from the label."
            )
        }
        null
    }

    /** Expands an 8-digit UPC-E code to the 12-digit UPC-A form. */
    fun upcEtoA(e: String): String? {
        if (e.length != 8 || !e.all { it.isDigit() } || (e[0] != '0' && e[0] != '1')) return null
        val d = e.substring(1, 7)
        val mid = when (d[5]) {
            '0', '1', '2' -> "${d[0]}${d[1]}${d[5]}0000${d[2]}${d[3]}${d[4]}"
            '3' -> "${d[0]}${d[1]}${d[2]}00000${d[3]}${d[4]}"
            '4' -> "${d[0]}${d[1]}${d[2]}${d[3]}00000${d[4]}"
            else -> "${d[0]}${d[1]}${d[2]}${d[3]}${d[4]}0000${d[5]}"
        }
        return "${e[0]}$mid${e[7]}"
    }

    private const val OFF_FIELDS =
        "code,product_name,product_name_en,brands,nutriments,serving_size,serving_quantity,image_front_small_url,image_small_url"

    /** Returns (candidate with nutrition, product name if the product exists at all). */
    private fun openFoodFacts(code: String): Pair<FoodCandidate?, String?> {
        val body = request("https://world.openfoodfacts.org/api/v2/product/$code.json?fields=$OFF_FIELDS")
            ?: return null to null
        val json = JSONObject(body)
        if (json.optInt("status", 0) != 1) return null to null
        val p = json.optJSONObject("product") ?: return null to null
        val name = p.str("product_name_en").ifBlank { p.str("product_name") }.ifBlank { "Product $code" }
        return offCandidate(p, code, name) to name
    }

    /** Builds a food from an Open Food Facts product; null if it has no calorie data. */
    private fun offCandidate(p: JSONObject, code: String, name: String): FoodCandidate? {
        val n = p.optJSONObject("nutriments") ?: return null
        var kcal = n.optDouble("energy-kcal_100g")
        if (kcal.isNaN()) {
            var kj = n.optDouble("energy-kj_100g")
            if (kj.isNaN()) kj = n.optDouble("energy_100g")   // OFF stores "energy" in kJ
            if (!kj.isNaN()) kcal = kj / 4.184
        }
        if (kcal.isNaN() || kcal < 0) return null

        fun g(key: String) = n.optDouble(key).let { if (it.isNaN() || it < 0) 0.0 else it }
        val per100 = Nutrients(kcal, g("proteins_100g"), g("carbohydrates_100g"), g("fat_100g"))

        val portions = mutableListOf<Portion>()
        val sq = p.optDouble("serving_quantity")
        if (!sq.isNaN() && sq > 0) {
            val size = p.str("serving_size")
            portions += Portion("1 serving" + if (size.isNotBlank()) " ($size)" else "", sq)
        }
        portions += Portion("100 g / ml", 100.0)
        val brand = p.str("brands").split(",").firstOrNull()?.trim()?.ifBlank { null }
        val image = p.str("image_front_small_url").ifBlank { p.str("image_small_url") }.ifBlank { null }
        val extra = Micros.fromOff { key -> n.optDouble("${key}_100g").takeUnless { it.isNaN() } }
        return FoodCandidate(name, brand, "Open Food Facts", per100, portions, barcode = code, imageUrl = image, gtin = code, extra = extra)
    }

    private val offSearchCache = ConcurrentHashMap<String, List<FoodCandidate>>()

    /** Text search of Open Food Facts — best source for store brands like Great Value, with photos. */
    suspend fun searchOpenFoodFacts(query: String): List<FoodCandidate> = withContext(IO) {
        val q = query.lowercase().trim()
        offSearchCache[q]?.let { return@withContext it }
        val body = request(
            "https://world.openfoodfacts.org/cgi/search.pl?search_terms=${enc(q)}" +
                "&search_simple=1&action=process&json=1&page_size=24&fields=$OFF_FIELDS",
            timeoutMs = 15_000,
        ) ?: return@withContext emptyList()
        val arr = JSONObject(body).optJSONArray("products") ?: return@withContext emptyList()
        val list = (0 until arr.length()).mapNotNull { i ->
            val p = arr.getJSONObject(i)
            val code = p.str("code")
            val name = p.str("product_name_en").ifBlank { p.str("product_name") }
            if (name.isBlank() || code.isBlank()) null else offCandidate(p, code, name)
        }
        offSearchCache[q] = list
        list
    }

    private fun usdaBranded(codes: List<String>, key: String): FoodCandidate? {
        val wanted = codes.map { it.trimStart('0') }.toSet()
        for (code in codes.take(2)) {
            val match = usdaSearchRaw(code, key, listOf("Branded"), 10)
                .firstOrNull { it.str("gtinUpc").trimStart('0') in wanted } ?: continue
            return usdaCandidate(match)?.copy(barcode = code)
        }
        return null
    }

    // ---------------------------------------------------------------- USDA search

    private fun usdaSearchRaw(query: String, key: String, types: List<String>, size: Int): List<JSONObject> {
        val body = JSONObject()
            .put("query", query)
            .put("pageSize", size)
            .put("dataType", JSONArray(types))
            .toString()
        val res = request("$USDA/foods/search?api_key=${enc(key)}", body) ?: return emptyList()
        val arr = JSONObject(res).optJSONArray("foods") ?: return emptyList()
        return List(arr.length()) { arr.getJSONObject(it) }
    }

    private fun titleCase(s: String): String =
        if (s.any { it.isLowerCase() }) s
        else s.lowercase().split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }

    private fun usdaCandidate(f: JSONObject): FoodCandidate? {
        val nuts = f.optJSONArray("foodNutrients") ?: return null
        val m = HashMap<Int, Double>()
        val withUnits = HashMap<Int, Pair<Double, String>>()
        for (i in 0 until nuts.length()) {
            val o = nuts.getJSONObject(i)
            val id = o.optInt("nutrientId", -1)
            val v = o.optDouble("value")
            if (id > 0 && !v.isNaN()) {
                m[id] = v
                withUnits[id] = v to o.str("unitName")
            }
        }
        // 1008 Energy (kcal); Foundation foods sometimes only list Atwater energies 2048/2047; 1062 = kJ
        val kcal = m[1008] ?: m[2048] ?: m[2047] ?: m[1062]?.div(4.184) ?: return null
        val per100 = Nutrients(
            kcal = kcal,
            protein = m[1003] ?: 0.0,
            carbs = m[1005] ?: m[1050] ?: 0.0,
            fat = m[1004] ?: m[1085] ?: 0.0,
        )
        val dataType = f.str("dataType")
        val portions = mutableListOf<Portion>()
        val serving = f.optDouble("servingSize")
        val servingUnit = f.str("servingSizeUnit").lowercase()
        if (!serving.isNaN() && serving > 0 && (servingUnit == "g" || servingUnit == "ml" || servingUnit == "grm" || servingUnit == "mlt")) {
            val household = f.str("householdServingFullText")
            portions += Portion(
                "1 serving" + if (household.isNotBlank()) " ($household)" else " (${fmt(serving)} $servingUnit)",
                serving,
            )
        }
        val brand = f.str("brandName").ifBlank { f.str("brandOwner") }.ifBlank { null }
        return FoodCandidate(
            name = titleCase(f.str("description")),
            brand = brand?.let { titleCase(it) },
            source = "USDA $dataType",
            per100 = per100,
            portions = portions,
            fdcId = f.optLong("fdcId").takeIf { it > 0 },
            gtin = f.str("gtinUpc").filter { it.isDigit() }.ifBlank { null },
            extra = Micros.fromUsda(withUnits),
        )
    }

    private fun stem(w: String) = SearchRank.stem(w)

    /** Generic foods for a spoken/typed name, best matches first. */
    suspend fun searchFoods(query: String, key: String): List<FoodCandidate> = withContext(IO) {
        val q = query.lowercase().trim()
        searchCache[q]?.let { return@withContext it }
        val results = usdaSearchRaw(q, key, GENERIC_TYPES, 25).mapNotNull { usdaCandidate(it) }
        val words = q.split(" ").filter { it.length > 1 }.map { stem(it) }
        // Prefer descriptions that contain every word and whose first term is the food itself.
        val ranked = results.withIndex().sortedWith(compareBy<IndexedValue<FoodCandidate>>({ iv ->
            val descWords = iv.value.name.lowercase().split(Regex("[^a-z]+")).map { stem(it) }
            val first = iv.value.name.lowercase().substringBefore(",").split(" ").map { stem(it) }
            val missing = words.count { it !in descWords }
            val firstHit = if (words.any { it in first }) 0 else 1
            missing * 2 + firstHit
        }, { it.index })).map { it.value }
        searchCache[q] = ranked
        ranked
    }

    private val brandedCache = ConcurrentHashMap<String, List<FoodCandidate>>()

    /** Packaged/brand-name foods (nutrition from manufacturers' labels). */
    suspend fun searchBranded(query: String, key: String): List<FoodCandidate> = withContext(IO) {
        val q = query.lowercase().trim()
        brandedCache[q]?.let { return@withContext it }
        val list = usdaSearchRaw(q, key, listOf("Branded"), 20)
            .mapNotNull { usdaCandidate(it) }
            .distinctBy { (it.displayName + it.per100.kcal.toInt()).lowercase() }
        brandedCache[q] = list
        list
    }

    /** Front-of-pack photo for a barcode from Open Food Facts, or null. Never throws. */
    suspend fun productImage(gtin: String): String? = withContext(IO) {
        val digits = gtin.filter { it.isDigit() }.trimStart('0')
        if (digits.length < 6) return@withContext null
        imageCache[digits]?.let { return@withContext it.ifEmpty { null } }
        var url: String? = null
        for (code in linkedSetOf(digits.padStart(13, '0'), digits)) {
            val body = try {
                request("https://world.openfoodfacts.org/api/v2/product/$code.json?fields=image_front_small_url,image_small_url", timeoutMs = 8_000)
            } catch (e: Exception) { null } ?: continue
            val p = try { JSONObject(body).takeIf { it.optInt("status", 0) == 1 }?.optJSONObject("product") } catch (e: Exception) { null } ?: continue
            url = p.str("image_front_small_url").ifBlank { p.str("image_small_url") }.ifBlank { null }
            if (url != null) break
        }
        imageCache[digits] = url ?: ""
        url
    }

    /** Serving sizes (with gram weights) for a food. */
    suspend fun portionsFor(c: FoodCandidate, key: String): List<Portion> = withContext(IO) {
        val id = c.fdcId ?: return@withContext c.portions
        portionCache[id]?.let { return@withContext it }
        val res = request("$USDA/food/$id?api_key=${enc(key)}") ?: return@withContext c.portions + Portion("100 g", 100.0)
        val j = JSONObject(res)
        val list = mutableListOf<Portion>()
        list += c.portions
        j.optJSONArray("foodPortions")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val gw = o.optDouble("gramWeight")
                if (gw.isNaN() || gw <= 0) continue
                var amount = o.optDouble("amount")
                if (amount.isNaN() || amount <= 0) amount = 1.0
                val desc = o.str("portionDescription")
                val unitName = o.optJSONObject("measureUnit")?.str("name").orEmpty()
                val modifier = o.str("modifier").takeUnless { it.all { ch -> ch.isDigit() } }.orEmpty()
                val label = if (desc.isNotBlank() && !desc.contains("not specified", ignoreCase = true)) desc
                else listOf(fmt(amount), unitName.takeUnless { it.equals("undetermined", true) }.orEmpty(), modifier)
                    .filter { it.isNotBlank() }.joinToString(" ")
                val labelAmount = PortionResolver.leadingAmount(label) ?: 1.0
                list += Portion(label, gw, labelAmount)
            }
        }
        list += Portion("100 g", 100.0)
        val out = list.distinctBy { it.label.lowercase() }
        portionCache[id] = out
        out
    }
}
