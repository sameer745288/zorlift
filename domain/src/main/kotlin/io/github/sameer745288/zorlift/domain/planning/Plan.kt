package io.github.sameer745288.zorlift.domain.planning

import java.time.DayOfWeek
import java.time.LocalDate

/** The same week again and again. A single week can still differ, see [changes]. */
data class Plan(
    val id: String,
    val name: String,
    val startDate: LocalDate,
    /** Null means until the user changes it. */
    val weeks: Int?,
    /** A day that is missing is a rest day. */
    val days: Map<DayOfWeek, PlannedRoutine>,
    val changes: List<PlanChange> = emptyList(),
    /** When [days] were last edited. Before that they may have been different, so nothing is said about earlier days. */
    val changedOn: LocalDate = startDate,
) {
    fun covers(date: LocalDate): Boolean = date >= startDate && !isOver(date)

    /** Whether there is anything to do from [today] on. */
    fun isInUse(today: LocalDate): Boolean = days.isNotEmpty() && !isOver(today)

    private fun isOver(date: LocalDate) = weeks != null && date >= startDate.plusWeeks(weeks.toLong())
}

/** The plans that the user chose. Each one runs until it is over or until the next one starts. */
data class Schedule(
    /** In the order they start. */
    val plans: List<Plan> = emptyList(),
) {
    /** Null when no plan has started, or when it is over. */
    fun now(today: LocalDate): Plan? = plans.lastOrNull { it.startDate <= today }?.takeIf { it.isInUse(today) }

    /** The plan that takes over later. */
    fun next(today: LocalDate): Plan? = plans.firstOrNull { it.startDate > today && it.days.isNotEmpty() }
}

data class PlannedRoutine(
    val id: String,
    val name: String,
)

/** What the user decided about one workout. The plan itself stays as it is. */
data class PlanChange(
    val originalDate: LocalDate,
    /** Null when the user let the workout go. */
    val newDate: LocalDate?,
)
