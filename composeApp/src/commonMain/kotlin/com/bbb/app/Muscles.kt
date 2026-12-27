package com.bbb.app

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate

enum class Muscle(val label: String) {
    CHEST("Chest"),
    SHOULDERS("Shoulders"),
    UPPER_BACK("Upper back & traps"),
    LATS("Lats"),
    LOWER_BACK("Lower back"),
    BICEPS("Biceps"),
    TRICEPS("Triceps"),
    FOREARMS("Forearms"),
    ABS("Abs & obliques"),
    GLUTES("Glutes"),
    QUADS("Quads"),
    ADDUCTORS("Inner thighs (adductors)"),
    HAMSTRINGS("Hamstrings"),
    CALVES("Calves"),
}

/**
 * Weekly training volume per muscle, counted as "fractional sets": a set counts 1 for the muscles
 * an exercise mainly works and ½ for the muscles that help (e.g. bench press = 1 chest + ½ shoulders
 * + ½ triceps). This counting method matched muscle growth best in Pelland et al.'s 2025
 * meta-analysis. Around 10–20 sets per muscle per week is the usual target for growth.
 */
object MuscleMap {
    private class Work(val primary: List<Muscle>, val secondary: List<Muscle> = emptyList())

    private fun w(vararg primary: Muscle, helpers: List<Muscle> = emptyList()) = Work(primary.toList(), helpers)

    private fun h(vararg m: Muscle) = m.toList()

    // Exercise library (Workouts.kt) → muscles. Primary = main mover; helpers = meaningful assistance.
    private val TABLE: Map<String, Work> = mapOf(
        // chest
        "bench press" to w(Muscle.CHEST, helpers = h(Muscle.SHOULDERS, Muscle.TRICEPS)),
        "incline bench press" to w(Muscle.CHEST, helpers = h(Muscle.SHOULDERS, Muscle.TRICEPS)),
        "dumbbell bench press" to w(Muscle.CHEST, helpers = h(Muscle.SHOULDERS, Muscle.TRICEPS)),
        "incline dumbbell press" to w(Muscle.CHEST, helpers = h(Muscle.SHOULDERS, Muscle.TRICEPS)),
        "chest fly" to w(Muscle.CHEST, helpers = h(Muscle.SHOULDERS)),
        "cable crossover" to w(Muscle.CHEST, helpers = h(Muscle.SHOULDERS)),
        "push-up" to w(Muscle.CHEST, helpers = h(Muscle.SHOULDERS, Muscle.TRICEPS, Muscle.ABS)),
        "dips" to w(Muscle.CHEST, Muscle.TRICEPS, helpers = h(Muscle.SHOULDERS)),
        // back
        "deadlift" to w(Muscle.LOWER_BACK, Muscle.GLUTES, Muscle.HAMSTRINGS, helpers = h(Muscle.QUADS, Muscle.UPPER_BACK, Muscle.FOREARMS, Muscle.LATS)),
        "pull-up" to w(Muscle.LATS, helpers = h(Muscle.BICEPS, Muscle.UPPER_BACK, Muscle.FOREARMS)),
        "chin-up" to w(Muscle.LATS, Muscle.BICEPS, helpers = h(Muscle.UPPER_BACK, Muscle.FOREARMS)),
        "lat pulldown" to w(Muscle.LATS, helpers = h(Muscle.BICEPS, Muscle.UPPER_BACK)),
        "barbell row" to w(Muscle.UPPER_BACK, Muscle.LATS, helpers = h(Muscle.BICEPS, Muscle.LOWER_BACK, Muscle.FOREARMS)),
        "dumbbell row" to w(Muscle.LATS, Muscle.UPPER_BACK, helpers = h(Muscle.BICEPS)),
        "seated cable row" to w(Muscle.UPPER_BACK, Muscle.LATS, helpers = h(Muscle.BICEPS)),
        "t-bar row" to w(Muscle.UPPER_BACK, Muscle.LATS, helpers = h(Muscle.BICEPS, Muscle.LOWER_BACK)),
        "face pull" to w(Muscle.UPPER_BACK, helpers = h(Muscle.SHOULDERS)),
        // legs
        "squat" to w(Muscle.QUADS, Muscle.GLUTES, helpers = h(Muscle.HAMSTRINGS, Muscle.LOWER_BACK)),
        "front squat" to w(Muscle.QUADS, helpers = h(Muscle.GLUTES, Muscle.ABS, Muscle.UPPER_BACK)),
        "leg press" to w(Muscle.QUADS, helpers = h(Muscle.GLUTES)),
        "romanian deadlift" to w(Muscle.HAMSTRINGS, Muscle.GLUTES, helpers = h(Muscle.LOWER_BACK, Muscle.FOREARMS)),
        "lunge" to w(Muscle.QUADS, Muscle.GLUTES, helpers = h(Muscle.HAMSTRINGS)),
        "bulgarian split squat" to w(Muscle.QUADS, Muscle.GLUTES, helpers = h(Muscle.HAMSTRINGS)),
        "leg extension" to w(Muscle.QUADS),
        "leg curl" to w(Muscle.HAMSTRINGS),
        "hip thrust" to w(Muscle.GLUTES, helpers = h(Muscle.HAMSTRINGS)),
        "calf raise" to w(Muscle.CALVES),
        "hip adduction" to w(Muscle.ADDUCTORS),
        "hip abduction" to w(Muscle.GLUTES),
        // shoulders
        "overhead press" to w(Muscle.SHOULDERS, helpers = h(Muscle.TRICEPS, Muscle.UPPER_BACK)),
        "dumbbell shoulder press" to w(Muscle.SHOULDERS, helpers = h(Muscle.TRICEPS)),
        "lateral raise" to w(Muscle.SHOULDERS, helpers = h(Muscle.UPPER_BACK)),
        "front raise" to w(Muscle.SHOULDERS),
        "rear delt fly" to w(Muscle.UPPER_BACK, helpers = h(Muscle.SHOULDERS)),
        "shrug" to w(Muscle.UPPER_BACK, helpers = h(Muscle.FOREARMS)),
        "upright row" to w(Muscle.SHOULDERS, Muscle.UPPER_BACK, helpers = h(Muscle.BICEPS)),
        // arms
        "barbell curl" to w(Muscle.BICEPS, helpers = h(Muscle.FOREARMS)),
        "dumbbell curl" to w(Muscle.BICEPS, helpers = h(Muscle.FOREARMS)),
        "hammer curl" to w(Muscle.BICEPS, Muscle.FOREARMS),
        "preacher curl" to w(Muscle.BICEPS),
        "tricep pushdown" to w(Muscle.TRICEPS),
        "skull crusher" to w(Muscle.TRICEPS),
        "overhead tricep extension" to w(Muscle.TRICEPS),
        "close-grip bench press" to w(Muscle.TRICEPS, Muscle.CHEST, helpers = h(Muscle.SHOULDERS)),
        // core
        "plank" to w(Muscle.ABS),
        "crunch" to w(Muscle.ABS),
        "hanging leg raise" to w(Muscle.ABS, helpers = h(Muscle.FOREARMS)),
        "cable crunch" to w(Muscle.ABS),
        "russian twist" to w(Muscle.ABS),
        "ab wheel" to w(Muscle.ABS, helpers = h(Muscle.LATS)),
    )

    /** Exercises typed in by hand: guess from the name ("Incline Cable Fly" → chest). */
    private val KEYWORDS: List<Pair<String, Work>> = listOf(
        // hip abductors are the side glutes (glute medius / minimus); adductors are the inner thigh
        "adduct" to w(Muscle.ADDUCTORS),
        "copenhagen" to w(Muscle.ADDUCTORS, helpers = h(Muscle.ABS)),
        "inner thigh" to w(Muscle.ADDUCTORS),
        "abduct" to w(Muscle.GLUTES),
        "band walk" to w(Muscle.GLUTES),
        "lateral walk" to w(Muscle.GLUTES),
        "clamshell" to w(Muscle.GLUTES),
        "side-lying leg raise" to w(Muscle.GLUTES),
        "curl" to w(Muscle.BICEPS, helpers = h(Muscle.FOREARMS)),
        "tricep" to w(Muscle.TRICEPS),
        "skull" to w(Muscle.TRICEPS),
        "kickback" to w(Muscle.TRICEPS),
        "bench" to w(Muscle.CHEST, helpers = h(Muscle.SHOULDERS, Muscle.TRICEPS)),
        "chest" to w(Muscle.CHEST, helpers = h(Muscle.SHOULDERS, Muscle.TRICEPS)),
        "fly" to w(Muscle.CHEST, helpers = h(Muscle.SHOULDERS)),
        "pec" to w(Muscle.CHEST),
        "pulldown" to w(Muscle.LATS, helpers = h(Muscle.BICEPS)),
        "pull-up" to w(Muscle.LATS, helpers = h(Muscle.BICEPS)),
        "pullup" to w(Muscle.LATS, helpers = h(Muscle.BICEPS)),
        "row" to w(Muscle.UPPER_BACK, Muscle.LATS, helpers = h(Muscle.BICEPS)),
        "deadlift" to w(Muscle.HAMSTRINGS, Muscle.GLUTES, Muscle.LOWER_BACK),
        "good morning" to w(Muscle.HAMSTRINGS, Muscle.LOWER_BACK, helpers = h(Muscle.GLUTES)),
        "back extension" to w(Muscle.LOWER_BACK, helpers = h(Muscle.GLUTES, Muscle.HAMSTRINGS)),
        "hyperextension" to w(Muscle.LOWER_BACK, helpers = h(Muscle.GLUTES, Muscle.HAMSTRINGS)),
        "squat" to w(Muscle.QUADS, Muscle.GLUTES, helpers = h(Muscle.HAMSTRINGS)),
        "lunge" to w(Muscle.QUADS, Muscle.GLUTES, helpers = h(Muscle.HAMSTRINGS)),
        "step-up" to w(Muscle.QUADS, Muscle.GLUTES),
        "leg press" to w(Muscle.QUADS, helpers = h(Muscle.GLUTES)),
        "extension" to w(Muscle.QUADS),
        "hamstring" to w(Muscle.HAMSTRINGS),
        "glute" to w(Muscle.GLUTES),
        "hip thrust" to w(Muscle.GLUTES, helpers = h(Muscle.HAMSTRINGS)),
        "bridge" to w(Muscle.GLUTES, helpers = h(Muscle.HAMSTRINGS)),
        "calf" to w(Muscle.CALVES),
        "shoulder" to w(Muscle.SHOULDERS, helpers = h(Muscle.TRICEPS)),
        "overhead" to w(Muscle.SHOULDERS, helpers = h(Muscle.TRICEPS)),
        "military" to w(Muscle.SHOULDERS, helpers = h(Muscle.TRICEPS)),
        "arnold" to w(Muscle.SHOULDERS, helpers = h(Muscle.TRICEPS)),
        "raise" to w(Muscle.SHOULDERS),
        "delt" to w(Muscle.SHOULDERS),
        "shrug" to w(Muscle.UPPER_BACK),
        "dip" to w(Muscle.TRICEPS, Muscle.CHEST, helpers = h(Muscle.SHOULDERS)),
        "push" to w(Muscle.CHEST, helpers = h(Muscle.SHOULDERS, Muscle.TRICEPS)),
        "press" to w(Muscle.CHEST, helpers = h(Muscle.SHOULDERS, Muscle.TRICEPS)),
        "wrist" to w(Muscle.FOREARMS),
        "farmer" to w(Muscle.FOREARMS, Muscle.UPPER_BACK),
        "crunch" to w(Muscle.ABS),
        "sit-up" to w(Muscle.ABS),
        "situp" to w(Muscle.ABS),
        "plank" to w(Muscle.ABS),
        "ab " to w(Muscle.ABS),
        "core" to w(Muscle.ABS),
        "oblique" to w(Muscle.ABS),
        "twist" to w(Muscle.ABS),
        "leg raise" to w(Muscle.ABS),
    )

    private fun lookup(exercise: String): Work? {
        val n = exercise.trim().lowercase()
        ExerciseCatalog.find(n)?.let { return Work(it.primary, it.helpers) }
        TABLE[n]?.let { return it }
        val padded = "$n "
        return KEYWORDS.firstOrNull { padded.contains(it.first) }?.second
    }

    /** (muscle → share of one set) for an exercise, or empty if we can't tell. */
    fun shares(exercise: String): Map<Muscle, Double> {
        val w = lookup(exercise) ?: return emptyMap()
        val out = LinkedHashMap<Muscle, Double>()
        w.secondary.forEach { out[it] = 0.5 }
        w.primary.forEach { out[it] = 1.0 }
        return out
    }

    /** Fractional sets per muscle across these workouts. */
    fun weeklySets(workouts: List<Workout>): Map<Muscle, Double> {
        val out = Muscle.entries.associateWith { 0.0 }.toMutableMap()
        workouts.forEach { wk ->
            wk.lifts.forEach { l ->
                val sets = l.sets.count { it.reps > 0 || it.failure }
                shares(l.exercise).forEach { (m, f) -> out[m] = out.getValue(m) + sets * f }
            }
        }
        return out
    }

    /** Monday of the week containing [d]. Training weeks reset every Monday. */
    fun weekStart(d: LocalDate): LocalDate = d.minusDays(d.dayOfWeek.ordinal - DayOfWeek.MONDAY.ordinal)

}
