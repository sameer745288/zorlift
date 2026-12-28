package io.github.sameer745288.zorlift.domain.training

import kotlinx.coroutines.flow.Flow

interface ExerciseRepository {
    /** Every exercise that is not archived, in the order of the library. */
    val all: Flow<List<Exercise>>

    /** Also finds archived exercises. Null when there is no such exercise. */
    fun byId(id: String): Flow<Exercise?>

    /** Adds an exercise to the library. Returns false when it could not be written. */
    suspend fun create(exercise: NewExercise): Boolean

    /**
     * Changes an exercise the user made, everywhere it is used. With logged sets, what they count stays as it was.
     * Returns false when it could not be written.
     */
    suspend fun change(
        id: String,
        exercise: NewExercise,
    ): Boolean

    /** Takes it out of the library. Past workouts and routines keep it. Returns false when it could not be written. */
    suspend fun remove(id: String): Boolean

    /** Whether a set was ever logged with it, also in the open workout. */
    suspend fun hasSets(id: String): Boolean
}
