package io.github.sameer745288.zorlift.domain.training

import kotlinx.coroutines.flow.Flow
import java.time.Instant

enum class LogResult {
    Logged,

    /** This set is already there, for example after a double tap. */
    AlreadyLogged,

    /** The phone could not write it. The set is not logged. */
    NotSaved,
}

interface WorkoutRepository {
    /** The open workout, or null. The database is the only copy, so this survives the app being closed. */
    val live: Flow<LiveWorkout?>

    /**
     * Copies the routine into a new workout. While another workout is open that one stays as it is.
     * Returns false when it could not be written.
     */
    suspend fun start(routineId: String): Boolean

    /**
     * Starts a workout without a routine, with this exercise from the library.
     * While another workout is open that one stays as it is. Returns false when it could not be written.
     *
     * @param name what the history calls it.
     */
    suspend fun startWith(
        exerciseId: String,
        name: String,
    ): Boolean

    /** Goes on with this exercise from the library, for as many sets as the user likes. False when not written. */
    suspend fun add(exerciseId: String): Boolean

    /** No more sets of this exercise. Without any set it leaves the workout. False when not written. */
    suspend fun stop(id: String): Boolean

    /** More sets of an exercise that was stopped. False when not written. */
    suspend fun goOn(id: String): Boolean

    /**
     * Saves the set and the end of the rest together.
     *
     * @param position how many sets of this exercise were logged before this one.
     */
    suspend fun log(
        exerciseId: String,
        position: Int,
        set: LoggedSet,
        restSeconds: Int?,
    ): LogResult

    suspend fun changeRestEnd(end: Instant?)

    /**
     * Does the sets that are left with another exercise. The ones that are logged stay with the old exercise.
     *
     * @param exerciseId the place in the workout, as in [log].
     * @param inRoutine also changes the routine, for the next workouts.
     * @return false when it could not be written. Nothing has changed then.
     */
    suspend fun swap(
        exerciseId: String,
        newExerciseId: String,
        inRoutine: Boolean,
    ): Boolean

    /** The working sets of the latest finished workout with this exercise in the library. */
    suspend fun lastTime(exerciseId: String): List<LoggedSet>

    /** The open workout next to the one before it with the same routine. Null when none is open. */
    suspend fun summary(): WorkoutSummary?

    /**
     * Closes the workout at the moment of its last set. One without any set is thrown away, because nothing was done.
     * Returns false when it could not be written. The workout is then still open.
     */
    suspend fun finish(): Boolean
}
