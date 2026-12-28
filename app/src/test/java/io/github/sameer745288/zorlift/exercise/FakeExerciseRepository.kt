package io.github.sameer745288.zorlift.exercise

import io.github.sameer745288.zorlift.domain.training.Exercise
import io.github.sameer745288.zorlift.domain.training.ExerciseRepository
import io.github.sameer745288.zorlift.domain.training.NewExercise
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

class FakeExerciseRepository(
    override val all: Flow<List<Exercise>>,
) : ExerciseRepository {
    constructor(vararg exercises: Exercise) : this(flowOf(exercises.toList()))

    val created = mutableListOf<NewExercise>()
    var isFull = false

    override fun byId(id: String): Flow<Exercise?> = all.map { exercises -> exercises.find { it.id == id } }

    override suspend fun create(exercise: NewExercise): Boolean {
        if (!isFull) created += exercise
        return !isFull
    }
}
