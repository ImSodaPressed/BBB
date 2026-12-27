package com.bbb.app

import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

/** One set: [kg] is the weight lifted (0 for bodyweight moves). */
@Serializable
data class LiftSet(val reps: Int, val kg: Double,
    /** Done to failure instead of a rep target; [reps] is what you got (0 = not written down). */
    val failure: Boolean = false)

@Serializable
data class LiftLog(val exercise: String, val sets: List<LiftSet>,
    /** Rest between sets / before the next exercise, in seconds; null = the suggested time. */
    val rest: Int? = null, val restAfter: Int? = null,
    /** Exercises next to each other with the same number are a superset (see [Supersets]). */
    val superset: Int? = null,
    /** Older builds: every set to failure. Now each [LiftSet.failure] says it. */
    val toFailure: Boolean = false) {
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
    /** Estimated calories for the weight-training part (see [Burn.liftKcal]); set when saved. */
    val liftKcal: Double? = null,
) {
    /** Calories burned on top of resting: cardio (typed or estimated) + weight training estimate. */
    val kcal: Double get() = cardio.sumOf { it.kcal ?: 0.0 } + (liftKcal ?: 0.0)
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
    /** Exercises next to each other with the same number are a superset (see [Supersets]). */
    val superset: Int? = null,
    /** Sets go to failure instead of a rep target ([reps] is just a starting guess). */
    val toFailure: Boolean = false,
) {
    val repsText: String get() = if (toFailure) "failure" else reps.toString()
    val restSecs: Int get() = rest ?: Rest.betweenSets(exercise)
    val restAfterSecs: Int get() = restAfter ?: Rest.betweenExercises(exercise)
}

/**
 * Supersets: exercises next to each other that share a [LiftLog.superset] number are done back to back —
 * one set of each with no rest in between, then rest, then the next round. The round rest is the last
 * exercise's set rest; its "rest before next exercise" comes after the final round.
 */
object Supersets {
    /** Runs of lift indices: each run is a superset (2+ exercises) or a single exercise. */
    fun groups(ids: List<Int?>): List<List<Int>> {
        val out = mutableListOf<MutableList<Int>>()
        ids.forEachIndexed { i, id ->
            if (i > 0 && id != null && ids[i - 1] == id) out.last() += i else out += mutableListOf(i)
        }
        return out
    }

    /** (lift, set) in the order they're done: straight through for one exercise, round by round for a superset. */
    fun order(setCounts: List<Int>, ids: List<Int?>): List<Pair<Int, Int>> = groups(ids).flatMap { g ->
        val rounds = g.maxOf { setCounts[it] }
        (0 until rounds).flatMap { r -> g.filter { r < setCounts[it] }.map { it to r } }
    }

    /** Number ids from "linked to the next exercise" flags: each linked run shares one id, singles get null. */
    fun idsFromLinks(linkNext: List<Boolean>): List<Int?> {
        val ids = MutableList<Int?>(linkNext.size) { null }
        var id = 0
        for (i in linkNext.indices) {
            val inRun = (i > 0 && linkNext[i - 1]) || linkNext[i]
            if (!inRun) continue
            if (i == 0 || !linkNext[i - 1]) id++
            ids[i] = id
        }
        return ids
    }

    /** The other way round: is exercise i linked to i + 1? */
    fun linksFromIds(ids: List<Int?>): List<Boolean> = ids.indices.map { i -> i < ids.lastIndex && ids[i] != null && ids[i] == ids[i + 1] }

    /** Letter for each superset ("A", "B" …) in order, by lift index; null for single exercises. */
    fun letters(ids: List<Int?>): List<String?> {
        val res = MutableList<String?>(ids.size) { null }
        var n = 0
        groups(ids).forEach { g -> if (g.size > 1) { val l = ('A' + n++).toString(); g.forEach { res[it] = l } } }
        return res
    }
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

    /**
     * Cardio activities with their MET value (energy use as a multiple of resting) when no pace is given,
     * from the 2024 Adult Compendium of Physical Activities (Herrmann et al., J Sport Health Sci 2024):
     * run 12050 (6 mph), walk 17160, bike 01014 general, swim 18310 leisurely, row 02070, elliptical 02048,
     * stair climber 02065, HIIT 02210, jump rope 02068, hike 17080, basketball 15055, soccer 15610.
     */
    val CARDIO: List<Pair<String, Double>> = listOf(
        "Run" to 9.3, "Walk" to 3.5, "Bike" to 7.0, "Swim" to 6.0, "Row" to 7.3, "Elliptical" to 5.0,
        "Stair climber" to 9.3, "HIIT" to 7.0, "Jump rope" to 11.0, "Hike" to 6.0, "Basketball" to 7.5,
        "Soccer" to 7.0, "Other" to 5.0,
    )

    /** Calories burned on top of resting, using the pace when a distance is given. See [Burn]. */
    fun estimateKcal(activity: String, minutes: Double, bodyKg: Double, km: Double? = null): Double =
        Burn.netKcal(Burn.cardioMet(activity, minutes, km).first, bodyKg, minutes)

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
    /** Reps of one set: "10", "failure", or "8F" (to failure, got 8). */
    fun repsText(s: LiftSet): String = when {
        !s.failure -> s.reps.toString()
        s.reps > 0 -> "${s.reps}F"
        else -> "failure"
    }

    fun describe(l: LiftLog, metric: Boolean): String {
        if (l.sets.isEmpty()) return l.exercise
        val same = l.sets.all { it.reps == l.sets[0].reps && it.kg == l.sets[0].kg && it.failure == l.sets[0].failure }
        return if (same) {
            val s = l.sets[0]
            "${l.exercise} ${l.sets.size} × ${repsText(s)}" + if (s.kg > 0) " @ ${weightText(s.kg, metric)}" else ""
        } else {
            l.exercise + ": " + l.sets.joinToString(", ") { s -> repsText(s) + if (s.kg > 0) "×${weightNum(s.kg, metric)}" else "" } +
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

/**
 * Calorie burn estimates.
 *
 * Energy = MET × 3.5 mL O2/kg/min × body weight, at ~5 kcal per litre of O2 (ACSM: kcal/min = MET × 3.5 × kg / 200).
 * We count only the calories ABOVE resting (MET − 1): your BMR already covers resting for those minutes,
 * and your activity level already includes typical exercise, so this is the extra the session cost.
 * MET values are from the 2024 Adult Compendium of Physical Activities; for runs, walks and rides with a
 * distance, the Compendium's speed-specific values are used (interpolated between listed speeds).
 */
object Burn {
    fun netKcal(met: Double, kg: Double, minutes: Double): Double =
        (met - 1.0).coerceAtLeast(0.0) * 3.5 * kg / 200.0 * minutes

    // (mph, MET) from the 2024 Compendium speed tables
    private val RUN = listOf(4.1 to 6.5, 4.55 to 7.8, 5.1 to 8.5, 5.65 to 9.0, 6.15 to 9.3, 6.7 to 10.5, 7.0 to 11.0,
        7.5 to 11.8, 8.0 to 12.0, 8.6 to 12.5, 9.0 to 13.0, 10.0 to 14.8, 11.0 to 16.8, 12.0 to 18.5, 13.0 to 19.8, 14.0 to 23.0)
    private val WALK = listOf(1.5 to 2.3, 2.2 to 2.8, 2.5 to 3.0, 3.1 to 3.8, 3.7 to 4.8, 4.2 to 5.5, 4.7 to 7.0, 5.25 to 8.5)
    // bicycling, leisure/road (01018, 01019, 01020, 01030, 01040; 16–19 and 20+ mph from the 2011 Compendium)
    private val BIKE = listOf(5.5 to 3.5, 9.4 to 5.8, 11.0 to 6.8, 13.0 to 8.0, 15.0 to 10.0, 17.5 to 12.0, 21.0 to 15.8)

    private fun interp(table: List<Pair<Double, Double>>, x: Double): Double {
        if (x <= table.first().first) return table.first().second
        if (x >= table.last().first) return table.last().second
        val i = table.indexOfFirst { it.first >= x }
        val (x0, y0) = table[i - 1]
        val (x1, y1) = table[i]
        return y0 + (y1 - y0) * (x - x0) / (x1 - x0)
    }

    /** MET for a cardio entry and a short note on what it's based on. */
    fun cardioMet(activity: String, minutes: Double, km: Double?): Pair<Double, String> {
        val base = Exercises.CARDIO.firstOrNull { it.first.equals(activity, true) }?.second ?: 5.0
        val mph = if (km != null && km > 0 && minutes > 0) km / 1.609344 / (minutes / 60.0) else null
        val a = activity.lowercase()
        return when {
            mph != null && a == "run" && mph >= 3.5 -> interp(RUN, mph) to "your pace (${fmtDec(mph, 1)} mph)"
            mph != null && a == "run" -> interp(WALK, mph) to "your pace (${fmtDec(mph, 1)} mph, a walking speed)"
            mph != null && a == "walk" && mph <= 5.5 -> interp(WALK, mph) to "your pace (${fmtDec(mph, 1)} mph)"
            mph != null && a == "walk" -> interp(RUN, mph) to "your pace (${fmtDec(mph, 1)} mph, a running speed)"
            mph != null && a == "bike" && mph in 4.0..30.0 -> interp(BIKE, mph) to "your speed (${fmtDec(mph, 1)} mph)"
            else -> base to "a typical ${a.ifBlank { "workout" }}"
        }
    }

    /**
     * Weight training: Compendium 02054 (multiple exercises, 8–15 reps, 3.5 METs), 02052 (heavy squats/deadlifts,
     * 5.0 METs) when most sets are 6 reps or fewer, or 02056 (bodyweight exercises, 3.0 METs).
     */
    fun liftMet(w: Workout): Double {
        val sets = w.lifts.flatMap { it.sets }
        if (sets.isEmpty()) return 0.0
        return when {
            sets.all { it.kg <= 0 } -> 3.0
            sets.count { it.kg > 0 && it.reps in 1..6 } * 2 > sets.size -> 5.0
            else -> 3.5
        }
    }

    /** Minutes spent lifting: the logged time minus cardio, or worked out from sets (~40 s each) and the rests. */
    fun liftMinutes(w: Workout): Double {
        if (w.lifts.isEmpty()) return 0.0
        w.minutes?.let { total -> return (total - w.cardio.sumOf { it.minutes }).coerceAtLeast(0.0) }
        var secs = 0.0
        w.lifts.forEachIndexed { i, l ->
            val n = l.sets.size
            if (n == 0) return@forEachIndexed
            secs += n * 40.0 + (n - 1) * (l.rest ?: Rest.betweenSets(l.exercise))
            if (i < w.lifts.lastIndex) secs += l.restAfter ?: Rest.betweenExercises(l.exercise)
        }
        return secs / 60.0
    }

    fun liftKcal(w: Workout, bodyKg: Double): Double? =
        if (w.lifts.isEmpty()) null else netKcal(liftMet(w), bodyKg, liftMinutes(w))
}
