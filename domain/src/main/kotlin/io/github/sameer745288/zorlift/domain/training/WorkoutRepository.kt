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

    /** Copies the routine into a new workout. Does nothing while another workout is open. */
    suspend fun start(routineId: String)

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

    suspend fun finish()
}
