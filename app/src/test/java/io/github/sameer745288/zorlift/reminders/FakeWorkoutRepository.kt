package io.github.sameer745288.zorlift.reminders

import io.github.sameer745288.zorlift.domain.training.LiveWorkout
import io.github.sameer745288.zorlift.domain.training.LoggedSet
import io.github.sameer745288.zorlift.domain.training.WorkoutRepository
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.Instant

/** Only starts a workout, and changes its rest. */
class FakeWorkoutRepository : WorkoutRepository {
    override val live = MutableStateFlow<LiveWorkout?>(null)

    override suspend fun start(routineId: String): Boolean {
        live.value = open(routineId)
        return true
    }

    override suspend fun lastTime(exerciseId: String) = emptyList<LoggedSet>()

    fun open(routineId: String) =
        LiveWorkout(
            id = "live",
            routineId = routineId,
            routineName = "Push A",
            startedAt = Instant.EPOCH,
            changedAt = Instant.EPOCH,
            restEndsAt = null,
            lastLoggedId = null,
            exercises = emptyList(),
        )

    override suspend fun startWith(
        exerciseId: String,
        name: String,
    ) = error("Not used here")

    override suspend fun add(exerciseId: String) = error("Not used here")

    override suspend fun stop(id: String) = error("Not used here")

    override suspend fun goOn(id: String) = error("Not used here")

    override suspend fun log(
        exerciseId: String,
        position: Int,
        set: LoggedSet,
        restSeconds: Int?,
    ) = error("Not used here")

    override suspend fun changeRestEnd(end: Instant?) {
        live.value = live.value?.copy(restEndsAt = end)
    }

    override suspend fun swap(
        exerciseId: String,
        newExerciseId: String,
        inRoutine: Boolean,
    ) = error("Not used here")

    override suspend fun summary() = error("Not used here")

    override suspend fun finish() = error("Not used here")
}
