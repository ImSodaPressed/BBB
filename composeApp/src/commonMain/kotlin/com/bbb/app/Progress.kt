package com.bbb.app

import kotlinx.datetime.LocalDate

/** Summary of a stretch of days, for you-vs-him comparisons. */
data class Stats(
    val daysLogged: Int,
    val daysOnTarget: Int,
    val avgKcal: Double,
    val avgProtein: Double,
    val proteinHits: Int,
    val workouts: Int,
    val sets: Int,
    val cardioMinutes: Double,
    val burned: Double,
    val streak: Int,
)

object Progress {
    /** A day "on target": food logged and calories within 90–110 % of the goal. */
    fun onTarget(d: DayShare): Boolean {
        if (d.entries.isEmpty() || d.goals.kcal <= 0) return false
        val r = d.eaten.kcal / d.goals.kcal
        return r in 0.9..1.1
    }

    fun proteinHit(d: DayShare): Boolean = d.entries.isNotEmpty() && d.goals.protein > 0 && d.eaten.protein >= d.goals.protein * 0.95

    /** Stats for the [n] days ending [end] (inclusive). */
    fun stats(days: List<DayShare>, end: LocalDate, n: Int = 7): Stats {
        val byDate = days.associateBy { it.date }
        val window = (0 until n).mapNotNull { byDate[end.minusDays(it).toString()] }
        val logged = window.filter { it.entries.isNotEmpty() }
        return Stats(
            daysLogged = logged.size,
            daysOnTarget = window.count { onTarget(it) },
            avgKcal = if (logged.isEmpty()) 0.0 else logged.sumOf { it.eaten.kcal } / logged.size,
            avgProtein = if (logged.isEmpty()) 0.0 else logged.sumOf { it.eaten.protein } / logged.size,
            proteinHits = window.count { proteinHit(it) },
            workouts = window.sumOf { it.workouts.size },
            sets = window.sumOf { d -> d.workouts.sumOf { it.setCount } },
            cardioMinutes = window.sumOf { d -> d.workouts.sumOf { w -> w.cardio.sumOf { it.minutes } } },
            burned = window.sumOf { it.burned },
            streak = streak(days, end),
        )
    }

    /** Days in a row with food logged, counting back from [end] (or from the day before, if [end] is still empty). */
    fun streak(days: List<DayShare>, end: LocalDate): Int {
        val logged = days.filter { it.entries.isNotEmpty() }.map { it.date }.toSet()
        var d = if (end.toString() in logged) end else end.minusDays(1)
        var n = 0
        while (d.toString() in logged) { n++; d = d.minusDays(1) }
        return n
    }

    /** Weigh-ins as change from the first one in range, in the viewer's units. */
    fun weightChange(days: List<DayShare>, from: LocalDate, metric: Boolean): List<Pair<LocalDate, Double>> {
        val pts = days.mapNotNull { d -> d.weightKg?.let { w -> parseDate(d.date)?.let { it to w } } }
            .filter { it.first >= from }.sortedBy { it.first }
        if (pts.isEmpty()) return emptyList()
        val start = pts.first().second
        return pts.map { (d, w) -> d to (if (metric) w - start else kgToLb(w) - kgToLb(start)) }
    }
}
