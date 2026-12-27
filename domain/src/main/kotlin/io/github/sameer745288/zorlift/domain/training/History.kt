package io.github.sameer745288.zorlift.domain.training

import kotlinx.coroutines.flow.Flow
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

data class FinishedWorkout(
    val id: String,
    /** The name the routine had on that day. */
    val routineName: String,
    /** The date the user saw. */
    val date: LocalDate,
    val minutes: Int,
    /** Working sets, as in the summary of a workout. */
    val sets: Int,
)

data class WorkoutWeek(
    val monday: LocalDate,
    val workouts: List<FinishedWorkout>,
) {
    val sunday: LocalDate get() = monday.plusDays(6)
}

interface HistoryRepository {
    /** The latest comes first. */
    val workouts: Flow<List<FinishedWorkout>>
}

/** Keeps the order. A week without a workout is left out, so a break is not pointed out. */
fun List<FinishedWorkout>.byWeek(): List<WorkoutWeek> =
    groupBy { it.date.weekStart() }.map { (monday, workouts) -> WorkoutWeek(monday, workouts) }

/** Weeks start on Monday everywhere in the app. */
fun LocalDate.weekStart(): LocalDate = with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
