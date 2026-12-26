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
     * Closes the workout. One without any set is thrown away, because nothing was done.
     *
     * @param atLastSet for a workout that was forgotten, so that it does not seem to have lasted all night.
     */
    suspend fun finish(atLastSet: Boolean = false)
}
