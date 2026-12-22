package com.bbb.app

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/** Calories (kcal) and macros (grams). Stored per 100 g unless noted. */
@Serializable
data class Nutrients(val kcal: Double, val protein: Double, val carbs: Double, val fat: Double) {
    operator fun plus(o: Nutrients) =
        Nutrients(kcal + o.kcal, protein + o.protein, carbs + o.carbs, fat + o.fat)

    fun forGrams(grams: Double): Nutrients {
        val f = grams / 100.0
        return Nutrients(kcal * f, protein * f, carbs * f, fat * f)
    }

    /** Flags database values that can't be right, so the user checks them against the label. */
    fun sanityWarning(): String? {
        if (protein + carbs + fat > 101) {
            return "Protein + carbs + fat add up to more than 100 g per 100 g, which is impossible. " +
                "This entry is likely wrong — check the package label."
        }
        val fromMacros = protein * 4 + carbs * 4 + fat * 9
        val diff = abs(fromMacros - kcal)
        if (diff > 40 && diff > 0.25 * max(kcal, fromMacros)) {
            return "Listed calories (${kcal.roundToInt()} kcal/100 g) don't match the macros " +
                "(≈${fromMacros.roundToInt()} kcal). Fiber, sugar alcohols or alcohol can explain a gap, " +
                "but compare with the package label."
        }
        return null
    }

    fun shortText(): String =
        "${kcal.roundToInt()} kcal · P ${fmt(protein)} g · C ${fmt(carbs)} g · F ${fmt(fat)} g"

    companion object {
        val ZERO = Nutrients(0.0, 0.0, 0.0, 0.0)
    }
}

@Serializable
enum class Meal(val label: String) {
    BREAKFAST("Breakfast"), LUNCH("Lunch"), DINNER("Dinner"), SNACK("Snacks");

    companion object {
        fun forNow(): Meal = when (nowHour()) {
            in 4..10 -> BREAKFAST
            in 11..15 -> LUNCH
            in 16..21 -> DINNER
            else -> SNACK
        }
    }
}

/** A serving size: [label] like "1 cup, chopped", [grams] for that whole label, [amount] = leading number in label. */
@Serializable
data class Portion(val label: String, val grams: Double, val amount: Double = 1.0) {
    val gramsPerUnit: Double get() = if (amount > 0) grams / amount else grams
}

@Serializable
data class FoodCandidate(
    val name: String,
    val brand: String?,
    val source: String,
    val per100: Nutrients,
    val portions: List<Portion> = emptyList(),
    val fdcId: Long? = null,
    val barcode: String? = null,
    val imageUrl: String? = null,   // package photo (Open Food Facts)
    val gtin: String? = null,       // barcode of a USDA branded food, used to find its photo
    val extra: Map<String, Double> = emptyMap(),   // label vitamins/minerals etc. per 100 g (see Micros)
    val servingAmount: Double? = null,   // custom foods: the serving as typed / printed, e.g. 240 …
    val servingUnit: String? = null,     // … "g", "ml", "oz" or "fl oz" (grams are in portions[0])
) {
    val displayName: String get() = if (brand.isNullOrBlank()) name else "$name ($brand)"
}

@Serializable
data class FoodEntry(
    val id: Long,
    val date: String,          // ISO yyyy-MM-dd
    val meal: Meal,
    val name: String,
    val source: String,
    val grams: Double,
    val per100: Nutrients,     // for manual entries this holds the totals
    val manual: Boolean = false,
    val imageUrl: String? = null,
    val extra: Map<String, Double> = emptyMap(),   // per 100 g
    val groupId: Long? = null,       // entries from one meal ("Sandwich") share a group
    val groupName: String? = null,
    val groupPhoto: String? = null,  // photo of the whole meal (file path), on every entry of the group
    val brand: String? = null,       // brand of a product ([name] still ends with " (Brand)" for older builds)
) {
    val totals: Nutrients get() = if (manual) per100 else per100.forGrams(grams)
    val extraTotals: Map<String, Double> get() = if (manual) emptyMap() else Micros.scale(extra, grams)
}

@Serializable
enum class Sex(val label: String) { MALE("Male"), FEMALE("Female") }

@Serializable
enum class Activity(val label: String, val factor: Double, val desc: String) {
    SEDENTARY("Sedentary", 1.2, "Little or no exercise, desk job"),
    LIGHT("Lightly active", 1.375, "Light exercise 1–3 days a week"),
    MODERATE("Moderately active", 1.55, "Moderate exercise 3–5 days a week"),
    VERY("Very active", 1.725, "Hard exercise 6–7 days a week"),
    EXTRA("Extra active", 1.9, "Very hard training or a physical job"),
}

@Serializable
enum class Goal(val label: String, val delta: Int) {
    LOSE_FAST("Lose ~1 lb (0.45 kg) a week", -500),
    LOSE("Lose ~0.5 lb (0.23 kg) a week", -250),
    MAINTAIN("Maintain weight", 0),
    GAIN("Gain ~0.5 lb (0.23 kg) a week", 250),
    GAIN_FAST("Gain ~1 lb (0.45 kg) a week", 500),
}

@Serializable
data class Profile(
    val configured: Boolean = false,
    val metric: Boolean = false,
    val sex: Sex = Sex.MALE,
    val age: Int = 30,
    val heightCm: Double = 175.0,
    val weightKg: Double = 75.0,
    val activity: Activity = Activity.LIGHT,
    val goal: Goal = Goal.MAINTAIN,
    val proteinPerKg: Double = 1.6,
    val fatPct: Int = 30,
    val customCalories: Int? = null,
    val usdaKey: String = "DEMO_KEY",
    val spoonKey: String = "",       // optional Spoonacular key for online recipe ideas
)

const val LB_PER_KG = 2.20462

/** [FoodCandidate.source] of foods you made yourself. */
const val CUSTOM_SOURCE = "Custom food"

fun fmt(d: Double): String =
    if (abs(d - d.roundToInt()) < 0.05) d.roundToInt().toString()
    else fmtDec(d, 1)

/** Parses user-typed numbers, accepting "1,5" as well as "1.5". */
fun String.num(): Double? = trim().replace(',', '.').toDoubleOrNull()

/** A saved meal ("Sandwich") that can be added again in one tap. */
@Serializable
data class SavedMeal(
    val id: Long, val name: String, val items: List<Pair<FoodCandidate, Double>>, val lastUsed: Long, val count: Int,
    val photo: String? = null,
) {
    val totals: Nutrients get() = items.fold(Nutrients.ZERO) { a, (c, g) -> a + c.per100.forGrams(g) }
}
