package com.bbb.app

import kotlinx.serialization.Serializable

/**
 * One line in Today's missions.
 * kind: "weigh", "meals", "train", "protein" (built in: can be moved but not removed),
 *       "routine" (do a saved routine), "custom" (your own text, ticked by hand).
 * [days]: ISO weekdays it shows on (1 = Monday … 7 = Sunday); empty = every day.
 */
@Serializable
data class MissionDef(
    val id: Long,
    val kind: String,
    val text: String = "",
    val routineId: Long? = null,
    val days: List<Int> = emptyList(),
) {
    val builtIn: Boolean get() = kind in Missions.BUILT_IN
    fun on(isoDay: Int) = days.isEmpty() || isoDay in days
}

/** Custom missions ticked on one day. */
@Serializable
data class MissionTicks(val date: String, val ids: List<Long>)

object Missions {
    val BUILT_IN = setOf("weigh", "meals", "train", "protein")
    /** Weigh-in first, as asked; then meals, training and protein. */
    val DEFAULTS = listOf(MissionDef(1, "weigh"), MissionDef(2, "meals"), MissionDef(3, "train"), MissionDef(4, "protein"))
    val DAY_LETTERS = listOf("M", "T", "W", "T", "F", "S", "S")

    fun daysLabel(days: List<Int>): String = when {
        days.isEmpty() || days.size == 7 -> "every day"
        days.sorted() == listOf(1, 2, 3, 4, 5) -> "weekdays"
        days.sorted() == listOf(6, 7) -> "weekends"
        else -> days.sorted().joinToString(" ") { listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")[it - 1] }
    }
}
