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
}
