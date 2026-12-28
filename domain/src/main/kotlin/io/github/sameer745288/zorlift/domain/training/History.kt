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
    /** Null without a routine, and once the routine is gone. */
    val routineId: String? = null,
)

data class WorkoutWeek(
    val monday: LocalDate,
    val workouts: List<FinishedWorkout>,
) {
    val sunday: LocalDate get() = monday.plusDays(6)
}

/** A finished workout with everything that was logged in it. */
data class PastWorkout(
    val summary: FinishedWorkout,
    /** Only those with a set. */
    val exercises: List<PastExercise>,
)

data class PastExercise(
    /** Its place in the workout, not the exercise in the library. */
    val id: String,
    val name: String,
    val logType: LogType,
    val usesWeight: Boolean,
    /** A set without a weight means nothing, unlike a pull-up with nothing added. */
    val needsWeight: Boolean,
    val sets: List<PastSet>,
)

data class PastSet(
    val id: String,
    /** Counts working sets from 1. Null for a warm-up or a drop set. */
    val number: Int?,
    val logged: LoggedSet,
)

/** Everything that is needed to put a deleted set back. */
interface DeletedSet

interface HistoryRepository {
    /** The latest comes first. */
    val workouts: Flow<List<FinishedWorkout>>

    /** Null when it is not there, or not finished yet. */
    fun workout(id: String): Flow<PastWorkout?>

    /** Every exercise with a working set in a finished workout. */
    val exercises: Flow<List<ExerciseHistory>>

    /** Null when it has not been done yet. */
    fun exercise(
        id: String,
        withOpenWorkout: Boolean = false,
    ): Flow<ExerciseHistory?>

    /** Returns false when nothing was saved. */
    suspend fun correct(
        setId: String,
        set: LoggedSet,
    ): Boolean

    /** A workout goes with its last set, because one without sets never happened. Null when nothing was deleted. */
    suspend fun delete(setId: String): DeletedSet?

    /** Returns false when nothing was put back. */
    suspend fun putBack(deleted: DeletedSet): Boolean
}

/** Keeps the order. A week without a workout is left out, so a break is not pointed out. */
fun List<FinishedWorkout>.byWeek(): List<WorkoutWeek> =
    groupBy { it.date.weekStart() }.map { (monday, workouts) -> WorkoutWeek(monday, workouts) }

/** Weeks with at least one workout. This week does not break the row while it is still running. */
fun List<FinishedWorkout>.weeksInARow(today: LocalDate): Int {
    val weeks = map { it.date.weekStart() }.toSet()
    val thisWeek = today.weekStart()
    val last = if (thisWeek in weeks) thisWeek else thisWeek.minusWeeks(1)
    return generateSequence(last) { it.minusWeeks(1) }.takeWhile { it in weeks }.count()
}

/** Weeks start on Monday everywhere in the app. */
fun LocalDate.weekStart(): LocalDate = with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
