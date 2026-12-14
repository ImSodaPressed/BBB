package com.bbb.app

import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

val AppJson = Json { ignoreUnknownKeys = true; encodeDefaults = false; coerceInputValues = true }

/** Saves everything on the phone. Sync (Sync.kt) copies a share of it to the cloud for your brother. */
class Store {
    private fun <T> load(key: String, ser: KSerializer<T>, fallback: T): T = try {
        KeyValue.get(key)?.let { AppJson.decodeFromString(ser, it) } ?: fallback
    } catch (e: Exception) {
        logError("Couldn't read saved $key", e)
        fallback
    }

    private fun <T> save(key: String, ser: KSerializer<T>, value: T) =
        KeyValue.put(key, AppJson.encodeToString(ser, value))

    fun loadEntries() = load("entries", ListSerializer(FoodEntry.serializer()), emptyList())
    fun saveEntries(list: List<FoodEntry>) = save("entries", ListSerializer(FoodEntry.serializer()), list)

    fun loadProfile() = load("profile", Profile.serializer(), Profile())
    fun saveProfile(p: Profile) = save("profile", Profile.serializer(), p)

    fun loadCustomFoods() = load("customFoods", ListSerializer(FoodCandidate.serializer()), emptyList())
    fun saveCustomFoods(list: List<FoodCandidate>) = save("customFoods", ListSerializer(FoodCandidate.serializer()), list)

    fun loadMeals() = load("meals", ListSerializer(SavedMeal.serializer()), emptyList())
    fun saveMeals(list: List<SavedMeal>) = save("meals", ListSerializer(SavedMeal.serializer()), list)

    fun loadPicks() = load("picks", ListSerializer(Pick.serializer()), emptyList())
    fun savePicks(list: List<Pick>) = save("picks", ListSerializer(Pick.serializer()), list)

    fun loadWorkouts() = load("workouts", ListSerializer(Workout.serializer()), emptyList())
    fun saveWorkouts(list: List<Workout>) = save("workouts", ListSerializer(Workout.serializer()), list)

    fun loadRoutines() = load("routines", ListSerializer(Routine.serializer()), emptyList())
    fun saveRoutines(list: List<Routine>) = save("routines", ListSerializer(Routine.serializer()), list)

    fun loadWeights() = load("weights", ListSerializer(WeighIn.serializer()), emptyList())
    fun saveWeights(list: List<WeighIn>) = save("weights", ListSerializer(WeighIn.serializer()), list)

    fun loadMissions() = load("missions", ListSerializer(MissionDef.serializer()), Missions.DEFAULTS).ifEmpty { Missions.DEFAULTS }
    fun saveMissions(list: List<MissionDef>) = save("missions", ListSerializer(MissionDef.serializer()), list)

    /** True once the one-time "pick your training days" prompt has been answered. */
    fun loadTrainDaysAsked(): Boolean = KeyValue.get("trainDaysAsked") == "1"
    fun saveTrainDaysAsked() = KeyValue.put("trainDaysAsked", "1")

    fun loadTicks() = load("missionTicks", ListSerializer(MissionTicks.serializer()), emptyList())
    fun saveTicks(list: List<MissionTicks>) = save("missionTicks", ListSerializer(MissionTicks.serializer()), list)
    fun loadXpDays() = load("xpDays", ListSerializer(DayXp.serializer()), emptyList())
    fun saveXpDays(list: List<DayXp>) = save("xpDays", ListSerializer(DayXp.serializer()), list)
    /** Last rank the rank-up screen was shown for; falls back to the old saved level (ranks came every 5 levels). */
    fun loadRankSeen(): Int? = KeyValue.get("rankSeen")?.toIntOrNull()
        ?: KeyValue.get("levelSeen")?.toIntOrNull()?.takeIf { it > 0 }?.let { Levels.rankOfOldLevel(it) }
    fun saveRankSeen(rank: Int) = KeyValue.put("rankSeen", rank.toString())

    fun loadAccount() = load("account", Account.serializer(), Account())
    fun saveAccount(a: Account) = save("account", Account.serializer(), a)

    fun loadSent() = load("sentMessages", ListSerializer(BroMessage.serializer()), emptyList())
    fun saveSent(list: List<BroMessage>) = save("sentMessages", ListSerializer(BroMessage.serializer()), list)

    fun loadSeen() = load("seenMessages", ListSerializer(Long.serializer()), emptyList())
    fun saveSeen(list: List<Long>) = save("seenMessages", ListSerializer(Long.serializer()), list)

    /** Account (uid) the log on this phone belongs to; blank before anyone signed in. */
    fun loadOwner(): String = KeyValue.get("dataOwner").orEmpty()
    fun saveOwner(uid: String) = KeyValue.put("dataOwner", uid)

    /** Days changed since the last successful upload. */
    fun loadDirty() = load("dirtyDays", ListSerializer(String.serializer()), emptyList()).toSet()
    fun saveDirty(days: Set<String>) = save("dirtyDays", ListSerializer(String.serializer()), days.sorted())
}
