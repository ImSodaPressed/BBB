package com.bbb.app

import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

/** One set: [kg] is the weight lifted (0 for bodyweight moves). */
@Serializable
data class LiftSet(val reps: Int, val kg: Double)

@Serializable
data class LiftLog(val exercise: String, val sets: List<LiftSet>,
    /** Rest between sets / before the next exercise, in seconds; null = the suggested time. */
    val rest: Int? = null, val restAfter: Int? = null) {
    val volumeKg: Double get() = sets.sumOf { it.reps * it.kg }
}

@Serializable
data class CardioLog(
    val activity: String,
    val minutes: Double,
    val km: Double? = null,
    /** Calories burned: typed in, or estimated from the activity, time and body weight. */
    val kcal: Double? = null,
)

@Serializable
data class Workout(
    val id: Long,
    val date: String,
    val name: String,
    val lifts: List<LiftLog> = emptyList(),
    val cardio: List<CardioLog> = emptyList(),
    val minutes: Int? = null,
    val notes: String = "",
) {
    val kcal: Double get() = cardio.sumOf { it.kcal ?: 0.0 }
    val setCount: Int get() = lifts.sumOf { it.sets.size }
    val volumeKg: Double get() = lifts.sumOf { it.volumeKg }
}

@Serializable
data class RoutineExercise(
    val exercise: String, val sets: Int, val reps: Int, val kg: Double? = null,
    /** Seconds of rest between this exercise's sets; null = [Rest.betweenSets]. */
    val rest: Int? = null,
    /** Seconds of rest before the next exercise; null = [Rest.betweenExercises]. */
    val restAfter: Int? = null,
) {
    val restSecs: Int get() = rest ?: Rest.betweenSets(exercise)
    val restAfterSecs: Int get() = restAfter ?: Rest.betweenExercises(exercise)
}

/** A saved workout plan ("Push day") that starts a workout in one tap. */
@Serializable
data class Routine(val id: Long, val name: String, val exercises: List<RoutineExercise>)

@Serializable
data class WeighIn(val date: String, val kg: Double)

/** Best lift for one exercise. [e1rm] = estimated one-rep max (Epley formula). */
data class PersonalRecord(val exercise: String, val kg: Double, val reps: Int, val e1rm: Double, val date: String)

object Exercises {
    /** Exercise names by muscle group (the full library with details is ExerciseCatalog). */
    val GROUPS: List<Pair<String, List<String>>>
        get() = ExerciseCatalog.GROUPS.map { g -> g to ExerciseCatalog.ALL.filter { it.group == g }.map { it.name } }
    val ALL: List<String> get() = ExerciseCatalog.ALL.map { it.name }

    /** Cardio activities with their MET value (energy use vs resting), from the Compendium of Physical Activities. */
    val CARDIO: List<Pair<String, Double>> = listOf(
        "Run" to 9.8, "Walk" to 3.5, "Bike" to 7.5, "Swim" to 7.0, "Row" to 7.0, "Elliptical" to 5.0,
        "Stair climber" to 9.0, "HIIT" to 8.0, "Jump rope" to 11.0, "Hike" to 6.0, "Basketball" to 6.5,
        "Soccer" to 7.0, "Other" to 5.0,
    )

    /** Calories burned: MET × body weight (kg) × hours. */
    fun estimateKcal(activity: String, minutes: Double, bodyKg: Double): Double {
        val met = CARDIO.firstOrNull { it.first.equals(activity, true) }?.second ?: 5.0
        return met * bodyKg * minutes / 60.0
    }

    /** Epley estimated one-rep max. */
    fun e1rm(kg: Double, reps: Int): Double = if (reps <= 1) kg else kg * (1 + reps / 30.0)

    fun records(workouts: List<Workout>): List<PersonalRecord> {
        val best = LinkedHashMap<String, PersonalRecord>()
        workouts.sortedBy { it.date }.forEach { w ->
            w.lifts.forEach { l ->
                l.sets.filter { it.reps > 0 && it.kg > 0 }.forEach { s ->
                    val e = e1rm(s.kg, s.reps)
                    val key = l.exercise.trim().lowercase()
                    val cur = best[key]
                    if (cur == null || e > cur.e1rm + 0.01) best[key] = PersonalRecord(l.exercise.trim(), s.kg, s.reps, e, w.date)
                }
            }
        }
        return best.values.sortedByDescending { it.date }
    }

    /** "Bench Press 3 × 8 @ 135 lb" style text for one exercise. */
    fun describe(l: LiftLog, metric: Boolean): String {
        if (l.sets.isEmpty()) return l.exercise
        val same = l.sets.all { it.reps == l.sets[0].reps && it.kg == l.sets[0].kg }
        return if (same) {
            val s = l.sets[0]
            "${l.exercise} ${l.sets.size} × ${s.reps}" + if (s.kg > 0) " @ ${weightText(s.kg, metric)}" else ""
        } else {
            l.exercise + ": " + l.sets.joinToString(", ") { s -> "${s.reps}" + if (s.kg > 0) "×${weightNum(s.kg, metric)}" else "" } +
                if (l.sets.any { it.kg > 0 }) " ${unit(metric)}" else ""
        }
    }

    fun describe(c: CardioLog, metric: Boolean): String = buildString {
        append(c.activity).append(' ').append(fmt(c.minutes)).append(" min")
        c.km?.let { append(" · ").append(distanceText(it, metric)) }
        c.kcal?.let { append(" · ").append(it.roundToInt()).append(" kcal") }
    }
}

// ---------------------------------------------------------------- units (stored in kg / km)

fun unit(metric: Boolean) = if (metric) "kg" else "lb"
fun weightNum(kg: Double, metric: Boolean): String = if (metric) fmt(kg) else fmt(kgToLb(kg))
fun weightText(kg: Double, metric: Boolean): String = weightNum(kg, metric) + " " + unit(metric)
fun kgToLb(kg: Double): Double = (kg * LB_PER_KG * 10).roundToInt() / 10.0
fun toKg(value: Double, metric: Boolean): Double = if (metric) value else value / LB_PER_KG
fun distanceText(km: Double, metric: Boolean): String = if (metric) "${fmt(km)} km" else "${fmt(km / 1.609344)} mi"
fun toKm(value: Double, metric: Boolean): Double = if (metric) value else value * 1.609344

/**
 * Default rest times, by how demanding the exercise is.
 * - Heavy barbell compounds (squat, deadlift, bench, overhead press, barbell row…): 3 min. ACSM advises
 *   at least 2–3 min for heavy compound lifts, and Schoenfeld et al. 2016 found 3 min beat 1 min for both
 *   strength and size in trained lifters.
 * - Other multi-joint moves (dumbbell/machine presses, pull-ups, dips, lunges, leg press…): 2 min.
 * - Single-joint isolation (curls, raises, flyes, extensions, leg curls, calves…): 75 s (60–90 s is the
 *   usual advice; ~2 min was enough for single-joint lifts in Schoenfeld's work).
 * - Jumps and other explosive power moves: 2 min, so each rep stays fast.
 * - Core work and conditioning circuits (planks, crunches, burpees, mountain climbers…): 45 s.
 * Between exercises you also walk over, load the bar and set up, so it's one minute longer than the
 * exercise's own set rest, kept between 2 and 4 minutes.
 */
object Rest {
    private val HEAVY = setOf("SQUAT", "FRONT_SQUAT", "DEADLIFT", "BENCH", "PRESS_OVERHEAD", "ROW", "RDL", "GOOD_MORNING", "HIP_THRUST")
    private val COMPOUND = setOf("GOBLET", "BW_SQUAT", "LUNGE", "SPLIT_SQUAT", "STEP_UP", "PISTOL", "LEG_PRESS", "PULLUP", "MUSCLE_UP", "DIP",
        "BENCH_DIP", "PUSHUP", "PIKE_PU", "HSPU", "INV_ROW", "PULLDOWN", "ROW_SEATED", "CABLE_ROW_STAND", "NORDIC", "SWING", "WALK", "FRONT_LEVER")
    private val POWER = setOf("JUMP", "BOX_JUMP")
    private val CORE = setOf("CRUNCH", "SITUP", "VUP", "LYING_LEG_RAISE", "HANG_LEG_RAISE", "HANG_KNEE_RAISE", "HOLLOW", "SUPERMAN", "PLANK",
        "SIDE_PLANK", "AB_WHEEL", "TWIST", "WOODCHOP", "CABLE_CRUNCH", "LSIT", "HANDSTAND", "BURPEE", "JUMPING_JACK", "MOUNTAIN", "WALL_SIT")

    fun betweenSets(exercise: String): Int {
        val info = ExerciseCatalog.find(exercise)
        if (info != null) return when {
            info.motion in HEAVY && info.equip == Equip.BARBELL -> 180
            info.motion in HEAVY || info.motion in COMPOUND -> 120
            info.motion in POWER -> 120
            info.motion in CORE -> 45
            else -> 75
        }
        val n = exercise.lowercase()
        return when {
            listOf("squat", "deadlift", "bench", "press", "row", "pull-up", "pullup", "chin", "dip", "lunge").any { it in n } -> 120
            listOf("plank", "crunch", "sit-up", "situp", "burpee", "climber", "hold").any { it in n } -> 45
            else -> 75
        }
    }

    fun betweenExercises(exercise: String): Int = (betweenSets(exercise) + 60).coerceIn(120, 240)

    fun label(secs: Int): String = if (secs < 60) "${secs}s" else if (secs % 60 == 0) "${secs / 60} min" else "${secs / 60}:${(secs % 60).toString().padStart(2, '0')}"
}
