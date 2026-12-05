package com.bbb.app

import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import kotlin.random.Random

/** Who's signed in on this phone. [friends] = uids allowed to see your data (and that you follow). */
@Serializable
data class Account(
    val uid: String = "",
    val email: String = "",
    val name: String = "",
    val idToken: String = "",
    val refreshToken: String = "",
    val expiresAt: Long = 0,
    val code: String = "",
    val friends: List<String> = emptyList(),
    /** Names from friend codes, shown while a friend hasn't added you back. */
    val friendNames: Map<String, String> = emptyMap(),
) {
    val signedIn: Boolean get() = uid.isNotEmpty() && refreshToken.isNotEmpty()
}

@Serializable
data class Goals(val kcal: Int, val protein: Int, val carbs: Int, val fat: Int)

/** One day as your brother sees it (also your cloud backup of that day). */
@Serializable
data class DayShare(
    val date: String,
    val goals: Goals,
    val entries: List<FoodEntry> = emptyList(),
    val workouts: List<Workout> = emptyList(),
    val weightKg: Double? = null,
    val updatedAt: Long = 0,
) {
    val eaten: Nutrients get() = entries.fold(Nutrients.ZERO) { a, e -> a + e.totals }
    val burned: Double get() = workouts.sumOf { it.kcal }
}

/** A note from the Android phone, shown as a pop-up in the iPhone app. One way only. */
@Serializable
data class BroMessage(val id: Long, val to: String, val text: String, val sentAt: Long)

/** Profile details shared with friends. */
@Serializable
data class ProfileShare(
    val name: String,
    val metric: Boolean,
    val goals: Goals,
    val goal: String,
    val routines: List<Routine> = emptyList(),
    val weightKg: Double? = null,
    val startWeightKg: Double? = null,
    val updatedAt: Long = 0,
    /** Recent messages you sent (newest last); each brother only shows the ones addressed to him. */
    val messages: List<BroMessage> = emptyList(),
    /** Ids of messages you've seen, so the sender gets a "seen" tick. */
    val seenMessages: List<Long> = emptyList(),
    /** Total XP, for your level and rank. */
    val xp: Int? = null,
)

class CloudException(message: String) : Exception(message)

/**
 * Firebase over its REST APIs (Auth + Firestore), so the same code runs on Android and iPhone with
 * no Google SDKs. Layout:
 *   codes/{CODE}             → uid, name            (friend codes, readable by any signed-in user)
 *   users/{uid}              → name, code, friends[], json (ProfileShare)
 *   users/{uid}/days/{date}  → date, updatedAt, json (DayShare)
 * firestore.rules lets only you write your docs, and only people in your friends[] read them.
 */
class Cloud(private val store: Store) {
    val configured: Boolean get() = FirebaseConfig.API_KEY.isNotBlank() && FirebaseConfig.PROJECT_ID.isNotBlank()

    var account: Account = store.loadAccount()
        private set

    private fun setAccount(a: Account) { account = a; store.saveAccount(a) }

    private val docs get() = "https://firestore.googleapis.com/v1/projects/${FirebaseConfig.PROJECT_ID}/databases/(default)/documents"

    // ------------------------------------------------------------------ auth

    suspend fun signUp(name: String, email: String, password: String): Account {
        val r = authCall("accounts:signUp", email, password)
        setAccount(Account(uid = r.uid, email = email.trim(), name = name.trim(), idToken = r.idToken,
            refreshToken = r.refresh, expiresAt = r.expiresAt))
        ensureCode()
        return account
    }

    /** Signs in, and loads your name, friend code and friends from the cloud. */
    suspend fun signIn(email: String, password: String): Account {
        val r = authCall("accounts:signInWithPassword", email, password)
        setAccount(Account(uid = r.uid, email = email.trim(), idToken = r.idToken, refreshToken = r.refresh, expiresAt = r.expiresAt))
        val me = getDoc("users/${r.uid}")
        if (me != null) {
            setAccount(account.copy(name = me.str("name").orEmpty(), code = me.str("code").orEmpty(), friends = me.strList("friends")))
        }
        ensureCode()
        return account
    }

    fun signOut() = setAccount(Account())

    fun rename(name: String) = setAccount(account.copy(name = name.trim()))

    private class AuthResult(val uid: String, val idToken: String, val refresh: String, val expiresAt: Long)

    private suspend fun authCall(endpoint: String, email: String, password: String): AuthResult = withContext(IO) {
        requireConfigured()
        val body = buildJsonObject {
            put("email", email.trim()); put("password", password); put("returnSecureToken", true)
        }.toString()
        val res = http("https://identitytoolkit.googleapis.com/v1/$endpoint?key=${FirebaseConfig.API_KEY}", "POST", body)
        val o = parse(res.body)
        if (res.code != 200) throw CloudException(authError(o))
        AuthResult(
            uid = o.str("localId").orEmpty(),
            idToken = o.str("idToken").orEmpty(),
            refresh = o.str("refreshToken").orEmpty(),
            expiresAt = nowMillis() + (o.str("expiresIn")?.toLongOrNull() ?: 3600) * 1000,
        )
    }

    private fun authError(o: JsonObject): String {
        val msg = (o["error"] as? JsonObject)?.str("message").orEmpty()
        return when {
            msg.startsWith("EMAIL_EXISTS") -> "There's already an account with that email. Use Sign in instead."
            msg.startsWith("INVALID_LOGIN_CREDENTIALS") || msg.startsWith("INVALID_PASSWORD") || msg.startsWith("EMAIL_NOT_FOUND") ->
                "Wrong email or password."
            msg.startsWith("WEAK_PASSWORD") -> "Use a password with at least 6 characters."
            msg.startsWith("INVALID_EMAIL") -> "That email address doesn't look right."
            msg.startsWith("CONFIGURATION_NOT_FOUND") ->
                "Authentication isn't set up in Firebase yet. In the Firebase console open Authentication, click Get started, then turn on Email/Password."
            msg.startsWith("OPERATION_NOT_ALLOWED") -> "Email sign-in is off in Firebase. Turn on Authentication → Sign-in method → Email/Password."
            msg.startsWith("TOO_MANY_ATTEMPTS") -> "Too many tries. Wait a few minutes and try again."
            msg.contains("API key not valid", true) -> "Firebase rejected the API key. Check FirebaseConfig.kt."
            msg.isNotBlank() -> "Sign-in failed ($msg)."
            else -> "Sign-in failed. Check your internet connection."
        }
    }

    /** A fresh ID token (they last an hour), refreshing it when needed. */
    private fun token(): String {
        val a = account
        if (!a.signedIn) throw CloudException("Not signed in.")
        if (a.idToken.isNotBlank() && a.expiresAt - 120_000 > nowMillis()) return a.idToken
        val res = http(
            "https://securetoken.googleapis.com/v1/token?key=${FirebaseConfig.API_KEY}", "POST",
            "grant_type=refresh_token&refresh_token=${urlEncode(a.refreshToken)}",
            contentType = "application/x-www-form-urlencoded",
        )
        val o = parse(res.body)
        if (res.code != 200) {
            val msg = (o["error"] as? JsonObject)?.str("message").orEmpty()
            if (msg.contains("TOKEN_EXPIRED") || msg.contains("USER_NOT_FOUND") || msg.contains("INVALID_REFRESH_TOKEN") || msg.contains("USER_DISABLED")) {
                setAccount(Account())
                throw CloudException("You've been signed out. Sign in again on the Bros tab.")
            }
            throw CloudException("Couldn't refresh your sign-in (${res.code}).")
        }
        val t = o.str("id_token").orEmpty()
        setAccount(a.copy(idToken = t, refreshToken = o.str("refresh_token") ?: a.refreshToken,
            expiresAt = nowMillis() + (o.str("expires_in")?.toLongOrNull() ?: 3600) * 1000))
        return t
    }

    // ------------------------------------------------------------------ friend codes

    private fun newCode(): String {
        val letters = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"   // no 0/O or 1/I mix-ups
        return (1..6).map { letters[Random.nextInt(letters.length)] }.joinToString("")
    }

    /** Makes a friend code if this account doesn't have one yet. */
    suspend fun ensureCode() { if (account.signedIn && account.code.isBlank()) claimCode() }

    /** Gives this account a 6-letter friend code (codes/{CODE} → uid, name). */
    private suspend fun claimCode() = withContext(IO) {
        repeat(5) {
            val code = newCode()
            val res = http("$docs/codes/$code?currentDocument.exists=false", "PATCH",
                fieldsBody("uid" to sv(account.uid), "name" to sv(account.name)), auth = true)
            if (res.code == 200) {
                setAccount(account.copy(code = code))
                return@withContext
            }
            // taken (precondition failed, or the rules refuse to touch someone else's code): try another
            if (res.code != 400 && res.code != 409 && res.code != 403) throw CloudException(firestoreError(res))
        }
        throw CloudException("Couldn't make a friend code. Check that firestore.rules from the repo is published, then try again.")
    }

    /** Finds who a friend code belongs to: (uid, name), or null if no one has it. */
    suspend fun lookupCode(code: String): Pair<String, String>? = withContext(IO) {
        val c = code.trim().uppercase().filter { it.isLetterOrDigit() }
        if (c.length != 6) throw CloudException("Friend codes have 6 letters and numbers.")
        val d = getDoc("codes/$c") ?: return@withContext null
        (d.str("uid") ?: return@withContext null) to d.str("name").orEmpty()
    }

    fun setFriends(friends: List<String>, names: Map<String, String>) =
        setAccount(account.copy(friends = friends.distinct(), friendNames = names.filterKeys { it in friends }))

    // ------------------------------------------------------------------ your data

    /** Your profile doc: name, code, who may see you, and what they see. */
    suspend fun putProfile(share: ProfileShare) = withContext(IO) {
        val a = account
        val res = http("$docs/users/${a.uid}", "PATCH", fieldsBody(
            "name" to sv(a.name),
            "code" to sv(a.code),
            "friends" to buildJsonObject { putJsonObject("arrayValue") { put("values", JsonArray(a.friends.map { sv(it) })) } },
            "updatedAt" to iv(nowMillis()),
            "json" to sv(AppJson.encodeToString(ProfileShare.serializer(), share)),
        ), auth = true)
        if (res.code != 200) throw CloudException(firestoreError(res))
        // keep the code's display name current
        if (a.code.isNotBlank()) {
            http("$docs/codes/${a.code}", "PATCH", fieldsBody("uid" to sv(a.uid), "name" to sv(a.name)), auth = true)
        }
    }

    suspend fun putDay(day: DayShare) = withContext(IO) {
        val res = http("$docs/users/${account.uid}/days/${day.date}", "PATCH", fieldsBody(
            "date" to sv(day.date),
            "updatedAt" to iv(day.updatedAt),
            "json" to sv(AppJson.encodeToString(DayShare.serializer(), day)),
        ), auth = true)
        if (res.code != 200) throw CloudException(firestoreError(res))
    }

    // ------------------------------------------------------------------ reading (yours or a friend's)

    /** A friend's profile, or null when they haven't added you back yet (no permission). */
    suspend fun fetchProfile(uid: String): Pair<String, ProfileShare?>? = withContext(IO) {
        val d = try { getDoc("users/$uid") } catch (e: PermissionDenied) { return@withContext null } ?: return@withContext null
        val share = d.str("json")?.let { runCatching { AppJson.decodeFromString(ProfileShare.serializer(), it) }.getOrNull() }
        d.str("name").orEmpty() to share
    }

    /** Days on or after [since] (yyyy-MM-dd), newest first. */
    suspend fun fetchDays(uid: String, since: String): List<DayShare> = withContext(IO) {
        val q = buildJsonObject {
            putJsonObject("structuredQuery") {
                put("from", buildJsonArray { add(buildJsonObject { put("collectionId", "days") }) })
                putJsonObject("where") {
                    putJsonObject("fieldFilter") {
                        putJsonObject("field") { put("fieldPath", "date") }
                        put("op", "GREATER_THAN_OR_EQUAL")
                        put("value", sv(since))
                    }
                }
                put("orderBy", buildJsonArray {
                    add(buildJsonObject { putJsonObject("field") { put("fieldPath", "date") }; put("direction", "DESCENDING") })
                })
                put("limit", 400)
            }
        }.toString()
        val res = http("$docs/users/$uid:runQuery", "POST", q, auth = true)
        if (res.code == 403) throw PermissionDenied()
        if (res.code != 200) throw CloudException(firestoreError(res))
        val arr = runCatching { kotlinx.serialization.json.Json.parseToJsonElement(res.body).jsonArray }.getOrElse { JsonArray(emptyList()) }
        arr.mapNotNull { el ->
            val doc = (el as? JsonObject)?.get("document") as? JsonObject ?: return@mapNotNull null
            val fields = doc["fields"] as? JsonObject ?: return@mapNotNull null
            val json = (fields["json"] as? JsonObject)?.get("stringValue")?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            runCatching { AppJson.decodeFromString(DayShare.serializer(), json) }.getOrNull()
        }
    }

    // ------------------------------------------------------------------ plumbing

    class PermissionDenied : Exception("Permission denied")

    private fun requireConfigured() {
        if (!configured) throw CloudException("Syncing isn't set up in this build yet (FirebaseConfig.kt is empty).")
    }

    private fun http(url: String, method: String, body: String? = null, contentType: String = "application/json", auth: Boolean = false): HttpResult {
        requireConfigured()
        val headers = if (auth) mapOf("Authorization" to "Bearer ${token()}") else emptyMap()
        return try {
            Http.request(url, method, body, contentType, headers, timeoutMs = 20_000)
        } catch (e: NetworkException) {
            throw CloudException("No connection to the sync server. Check your internet.")
        }
    }

    /** Fields of a Firestore document (simplified: strings/ints/string arrays), or null if missing. */
    private class Doc(val fields: JsonObject) {
        fun str(k: String): String? = (fields[k] as? JsonObject)?.let { v ->
            v["stringValue"]?.jsonPrimitive?.contentOrNull ?: v["integerValue"]?.jsonPrimitive?.contentOrNull
        }
        fun strList(k: String): List<String> = ((fields[k] as? JsonObject)?.get("arrayValue") as? JsonObject)
            ?.get("values")?.let { it as? JsonArray }
            ?.mapNotNull { (it as? JsonObject)?.get("stringValue")?.jsonPrimitive?.contentOrNull } ?: emptyList()
    }

    private fun getDoc(path: String): Doc? {
        val res = http("$docs/$path", "GET", auth = true)
        return when (res.code) {
            200 -> Doc((parse(res.body)["fields"] as? JsonObject) ?: JsonObject(emptyMap()))
            404 -> if (res.body.contains("database", true) && res.body.contains("does not exist", true))
                throw CloudException(firestoreError(res)) else null
            403 -> throw PermissionDenied()
            else -> throw CloudException(firestoreError(res))
        }
    }

    private fun firestoreError(res: HttpResult): String {
        val msg = (parse(res.body)["error"] as? JsonObject)?.str("message").orEmpty()
        return when {
            msg.contains("does not exist", true) && msg.contains("database", true) ->
                "The Firestore database hasn't been created yet. In Firebase console: Build → Firestore Database → Create database."
            res.code == 403 && msg.contains("API has not been used", true) ->
                "Firestore isn't turned on for this Firebase project yet. Create the database in the Firebase console."
            res.code == 403 -> "The sync server said no (permissions). Check that firestore.rules from the repo is published."
            res.code == 401 -> "Your sign-in expired. Sign out and back in on the Bros tab."
            else -> "Sync failed (${res.code}${if (msg.isNotBlank()) ": $msg" else ""})."
        }
    }

    private fun parse(body: String): JsonObject =
        runCatching { kotlinx.serialization.json.Json.parseToJsonElement(body).jsonObject }.getOrElse { JsonObject(emptyMap()) }

    private fun JsonObject.str(k: String): String? = (this[k] as? JsonPrimitive)?.contentOrNull

    private fun sv(s: String): JsonElement = buildJsonObject { put("stringValue", s) }
    private fun iv(n: Long): JsonElement = buildJsonObject { put("integerValue", n.toString()) }
    private fun fieldsBody(vararg f: Pair<String, JsonElement>): String = JsonObject(mapOf("fields" to JsonObject(f.toMap()))).toString()

    @Suppress("unused") private fun JsonObject.long(k: String): Long? = (this[k] as? JsonPrimitive)?.longOrNull
}
