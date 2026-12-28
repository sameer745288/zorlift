package io.github.sameer745288.zorlift.history

import io.github.sameer745288.zorlift.domain.training.DeletedSet
import io.github.sameer745288.zorlift.domain.training.ExerciseHistory
import io.github.sameer745288.zorlift.domain.training.FinishedWorkout
import io.github.sameer745288.zorlift.domain.training.HistoryRepository
import io.github.sameer745288.zorlift.domain.training.LoggedSet
import io.github.sameer745288.zorlift.domain.training.PastExercise
import io.github.sameer745288.zorlift.domain.training.PastWorkout
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** Holds one opened workout. A workout without sets is gone, as in the database. */
class FakeHistoryRepository(
    workouts: List<FinishedWorkout> = emptyList(),
    past: PastWorkout? = null,
) : HistoryRepository {
    val past = MutableStateFlow(past)
    var canSave = true

    override val workouts = MutableStateFlow(workouts)

    override val exercises = MutableStateFlow(emptyList<ExerciseHistory>())

    override fun exercise(
        id: String,
        withOpenWorkout: Boolean,
    ): Flow<ExerciseHistory?> = exercises.map { all -> all.firstOrNull { it.exerciseId == id } }

    override fun workout(id: String): Flow<PastWorkout?> =
        past.map { workout -> workout?.takeIf { it.exercises.isNotEmpty() } }

    override suspend fun correct(
        setId: String,
        set: LoggedSet,
    ): Boolean {
        if (canSave) {
            change { exercise ->
                exercise.copy(sets = exercise.sets.map { if (it.id == setId) it.copy(logged = set) else it })
            }
        }
        return canSave
    }

    override suspend fun delete(setId: String): DeletedSet? {
        val before = past.value
        if (!canSave || before == null) return null
        change { exercise -> exercise.copy(sets = exercise.sets.filter { it.id != setId }) }
        return Deleted(before)
    }

    override suspend fun putBack(deleted: DeletedSet): Boolean {
        if (canSave) past.value = (deleted as Deleted).before
        return canSave
    }

    private fun change(change: (PastExercise) -> PastExercise) {
        past.value = past.value?.let { workout(it, change) }
    }

    private fun workout(
        workout: PastWorkout,
        change: (PastExercise) -> PastExercise,
    ) = workout.copy(exercises = workout.exercises.map(change).filter { it.sets.isNotEmpty() })

    private class Deleted(
        val before: PastWorkout,
    ) : DeletedSet
}
