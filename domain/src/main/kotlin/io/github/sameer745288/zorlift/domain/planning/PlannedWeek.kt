package io.github.sameer745288.zorlift.domain.planning

import io.github.sameer745288.zorlift.domain.training.FinishedWorkout
import io.github.sameer745288.zorlift.domain.training.weekStart
import java.time.LocalDate

enum class PlannedStatus { DONE, NOT_DONE, LET_GO, TODAY, COMING }

data class PlannedWorkout(
    /** The day it was planned for before it was moved. */
    val originalDate: LocalDate,
    val date: LocalDate,
    val routine: PlannedRoutine,
    val status: PlannedStatus,
    /** The workout that was done for it, maybe on another day of the week. */
    val workout: FinishedWorkout?,
)

/** The planned workouts from [monday] to Sunday, in order. One that was moved to another week is only in that week. */
fun Schedule.week(
    monday: LocalDate,
    workouts: List<FinishedWorkout>,
    today: LocalDate,
): List<PlannedWorkout> {
    val week = monday..monday.plusDays(6)
    val planned = plannedIn(week, today)
    val done = matches(planned, workouts.filter { it.date in week })
    return planned.filter { it in done || it.date >= it.since }.map {
        PlannedWorkout(
            originalDate = it.originalDate,
            date = it.date,
            routine = it.routine,
            status =
                when {
                    it in done -> PlannedStatus.DONE
                    it.isLetGo -> PlannedStatus.LET_GO
                    it.date < today -> PlannedStatus.NOT_DONE
                    it.date == today -> PlannedStatus.TODAY
                    else -> PlannedStatus.COMING
                },
            workout = done[it],
        )
    }
}

/**
 * What to do today, or else the next planned workout.
 * Null when nothing is planned for the coming three weeks, or when no plan has started yet.
 */
fun Schedule.nextUp(
    workouts: List<FinishedWorkout>,
    today: LocalDate,
): PlannedWorkout? =
    if (now(today) == null) {
        null
    } else {
        soon(workouts, today).firstOrNull { it.status == PlannedStatus.TODAY || it.status == PlannedStatus.COMING }
    }

/** The next [count] planned workouts after today, or fewer when the coming three weeks have fewer. */
fun Schedule.comingUp(
    workouts: List<FinishedWorkout>,
    today: LocalDate,
    count: Int,
): List<PlannedWorkout> = soon(workouts, today).filter { it.status == PlannedStatus.COMING }.take(count).toList()

private fun Schedule.soon(
    workouts: List<FinishedWorkout>,
    today: LocalDate,
) = (0L..3L).asSequence().flatMap { week(today.weekStart().plusWeeks(it), workouts, today) }

/** The first day from [today] on that has no workout yet, planned or done. Null when the next seven days are full. */
fun Schedule.freeDay(
    workouts: List<FinishedWorkout>,
    today: LocalDate,
): LocalDate? {
    val days = today..today.plusDays(6)
    val taken = plannedIn(days, today).filter { !it.isLetGo }.map { it.date } + workouts.map { it.date }
    return (0L..6L).map(today::plusDays).firstOrNull { it !in taken }
}

private data class Occurrence(
    val originalDate: LocalDate,
    val date: LocalDate,
    val routine: PlannedRoutine,
    val isLetGo: Boolean,
    /** Nothing is said about the days before, because the plan was different then. */
    val since: LocalDate,
)

/** The plan of today gives way to the next one on the day that one starts. */
private fun Schedule.plannedIn(
    days: ClosedRange<LocalDate>,
    today: LocalDate,
): List<Occurrence> {
    val next = next(today)
    val now = now(today)?.plannedIn(days).orEmpty().filter { next == null || it.originalDate < next.startDate }
    return (now + next?.plannedIn(days).orEmpty()).sortedWith(compareBy({ it.date }, { it.originalDate }))
}

private fun Plan.plannedIn(days: ClosedRange<LocalDate>): List<Occurrence> {
    val changeOf = changes.associateBy { it.originalDate }
    val dates = generateSequence(days.start) { it.plusDays(1) }.takeWhile { it <= days.endInclusive }
    return (dates + changeOf.keys)
        .distinct()
        .filter(::covers)
        .mapNotNull { original ->
            val routine = this.days[original.dayOfWeek] ?: return@mapNotNull null
            val change = changeOf[original]
            Occurrence(
                original,
                change?.newDate ?: original,
                routine,
                isLetGo =
                    change != null && change.newDate == null,
                since = maxOf(startDate, changedOn),
            )
        }.filter { it.date in days }
        .toList()
}

/**
 * A workout on the planned day comes first. After that the same routine on any other day of the week counts too,
 * but only since the days were last edited, see [Occurrence.since].
 */
private fun matches(
    planned: List<Occurrence>,
    workouts: List<FinishedWorkout>,
): Map<Occurrence, FinishedWorkout> {
    val left = workouts.sortedBy { it.date }.toMutableList()
    val done = mutableMapOf<Occurrence, FinishedWorkout>()

    fun match(fits: (Occurrence, FinishedWorkout) -> Boolean) =
        planned.filter { it !in done }.forEach { occurrence ->
            left.firstOrNull { it.routineId == occurrence.routine.id && fits(occurrence, it) }?.let {
                done[occurrence] = it
                left.remove(it)
            }
        }
    match { occurrence, workout -> workout.date == occurrence.date }
    match { it, workout -> !it.isLetGo && it.date >= it.since && workout.date >= it.since }
    match { it, workout -> it.date >= it.since && workout.date >= it.since }
    return done
}
