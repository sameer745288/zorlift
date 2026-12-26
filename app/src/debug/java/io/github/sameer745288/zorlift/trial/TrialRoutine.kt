package io.github.sameer745288.zorlift.trial

import io.github.sameer745288.zorlift.data.database.Progression
import io.github.sameer745288.zorlift.data.database.RoutineEntity
import io.github.sameer745288.zorlift.data.database.RoutineExerciseEntity
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.training.Exercise
import java.time.Instant
import java.util.UUID

data class TrialPlan(
    val exercises: List<Exercise>,
    val sets: Int,
    val reps: Int,
    val restSeconds: Int,
)

/** Returns the ID of the new routine. */
suspend fun ZorliftDatabase.saveTrialRoutine(plan: TrialPlan): String {
    val now = Instant.now()
    val routine = RoutineEntity(newId(), "Trial", position = 0, archivedAt = null, createdAt = now, updatedAt = now)
    routines().insert(routine)
    plan.exercises.forEachIndexed { index, exercise ->
        routines().insert(
            RoutineExerciseEntity(
                id = newId(),
                routineId = routine.id,
                exerciseId = exercise.id,
                position = index,
                sets = plan.sets,
                repsMin = plan.reps,
                repsMax = plan.reps,
                secondsTarget = null,
                restSeconds = plan.restSeconds,
                startWeightGrams = null,
                supersetGroup = null,
                progression = Progression.MANUAL,
                createdAt = now,
                updatedAt = now,
            ),
        )
    }
    return routine.id
}

private fun newId() = UUID.randomUUID().toString()
