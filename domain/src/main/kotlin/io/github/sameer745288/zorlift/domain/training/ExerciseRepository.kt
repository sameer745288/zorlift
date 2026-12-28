package io.github.sameer745288.zorlift.domain.training

import kotlinx.coroutines.flow.Flow

interface ExerciseRepository {
    /** Every exercise that is not archived, in the order of the library. */
    val all: Flow<List<Exercise>>

    /** Also finds archived exercises. Null when there is no such exercise. */
    fun byId(id: String): Flow<Exercise?>

    /** Adds an exercise to the library. Returns false when it could not be written. */
    suspend fun create(exercise: NewExercise): Boolean
}
