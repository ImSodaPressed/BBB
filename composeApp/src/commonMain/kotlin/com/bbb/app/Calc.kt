package com.bbb.app

import kotlin.math.max
import kotlin.math.roundToInt

data class Targets(
    val bmr: Double,
    val maintenance: Double,
    val calories: Int,
    val protein: Int,
    val carbs: Int,
    val fat: Int,
    val warning: String?,
)

object Calc {
    /**
     * Mifflin-St Jeor equation (1990), the formula the Academy of Nutrition and Dietetics
     * found most accurate for estimating resting metabolic rate in healthy adults.
     *   men:   10·kg + 6.25·cm − 5·age + 5
     *   women: 10·kg + 6.25·cm − 5·age − 161
     */
    fun bmr(p: Profile): Double =
        10 * p.weightKg + 6.25 * p.heightCm - 5 * p.age + if (p.sex == Sex.MALE) 5.0 else -161.0

    /** Maintenance (TDEE) = BMR × activity factor. */
    fun maintenance(p: Profile): Double = bmr(p) * p.activity.factor

    fun targets(p: Profile): Targets {
        val bmr = bmr(p)
        val tdee = maintenance(p)
        val cal = p.customCalories ?: (tdee + p.goal.delta).roundToInt()
        val protein = p.proteinPerKg * p.weightKg
        val fat = cal * p.fatPct / 100.0 / 9.0
        val carbs = max(0.0, (cal - protein * 4 - fat * 9) / 4.0)
        val minCal = if (p.sex == Sex.MALE) 1500 else 1200
        val warning = when {
            cal < minCal -> "This is under $minCal kcal a day, a common lower limit without medical supervision."
            protein * 4 + fat * 9 > cal -> "Protein and fat use up all your calories — lower one of them."
            p.age < 18 -> "These equations are made for adults; ask a doctor for targets under 18."
            else -> null
        }
        return Targets(bmr, tdee, cal, protein.roundToInt(), carbs.roundToInt(), fat.roundToInt(), warning)
    }

    /** What your logs say your maintenance is (see [measured]). */
    data class Measured(val maintenance: Int, val days: Int, val loggedDays: Int, val weighIns: Int, val kgPerWeek: Double, val avgIntake: Int)

    /**
     * Maintenance from your own data — usually more accurate than any equation once there are a few weeks of it:
     *   maintenance = average daily intake − (weight change per day × 7,700 kcal per kg)
     * Weight change is the least-squares slope of the weigh-ins (smooths out daily water swings); 7,700 kcal/kg
     * (~3,500 kcal/lb) is the usual energy content of weight lost or gained in adults (Hall, Int J Obes 2008).
     * Uses the last 28 days and needs ≥14 days between the first and last weigh-in, ≥4 weigh-ins and ≥10 fully
     * logged days (a day under half your target is treated as not fully logged and skipped).
     */
    fun measured(intakeByDay: Map<String, Double>, weights: List<WeighIn>, today: kotlinx.datetime.LocalDate, target: Int): Measured? {
        val start = kotlinx.datetime.LocalDate.fromEpochDays(today.toEpochDays() - 27)
        val inWindow = weights.filter { it.date >= start.toString() && it.date <= today.toString() }
            .mapNotNull { w -> runCatching { kotlinx.datetime.LocalDate.parse(w.date).toEpochDays() to w.kg }.getOrNull() }
        if (inWindow.size < 4) return null
        val span = inWindow.maxOf { it.first } - inWindow.minOf { it.first }
        if (span < 14) return null
        val mx = inWindow.map { it.first.toDouble() }.average()
        val my = inWindow.map { it.second }.average()
        val sxx = inWindow.sumOf { (it.first - mx) * (it.first - mx) }
        if (sxx <= 0) return null
        val slope = inWindow.sumOf { (it.first - mx) * (it.second - my) } / sxx   // kg per day
        val logged = intakeByDay.filter { (d, k) -> d >= start.toString() && d < today.toString() && k >= target * 0.5 }
        if (logged.size < 10) return null
        val avg = logged.values.average()
        val m = avg - slope * 7700.0
        if (m < 1000 || m > 6000) return null
        return Measured(m.roundToInt(), 28, logged.size, inWindow.size, slope * 7, avg.roundToInt())
    }
}
