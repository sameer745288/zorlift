package io.github.sameer745288.zorlift.trial

import io.github.sameer745288.zorlift.data.database.EquipmentGroup
import io.github.sameer745288.zorlift.data.database.ExerciseEntity
import io.github.sameer745288.zorlift.data.database.LoadType
import io.github.sameer745288.zorlift.data.database.LogType
import io.github.sameer745288.zorlift.data.database.MuscleGroup
import io.github.sameer745288.zorlift.data.database.Progression
import io.github.sameer745288.zorlift.data.database.RoutineEntity
import io.github.sameer745288.zorlift.data.database.RoutineExerciseEntity
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import java.time.Instant
import java.util.UUID

data class TrialPlan(
    val exercises: List<TrialExercise>,
    val sets: Int,
    val reps: Int,
    val restSeconds: Int,
)

enum class TrialExercise(
    val label: String,
    val equipment: EquipmentGroup,
    val muscle: MuscleGroup,
) {
    BENCH_PRESS("Bench press", EquipmentGroup.BARBELL, MuscleGroup.CHEST),
    BACK_SQUAT("Back squat", EquipmentGroup.BARBELL, MuscleGroup.LEGS),
    DEADLIFT("Deadlift", EquipmentGroup.BARBELL, MuscleGroup.BACK),
    OVERHEAD_PRESS("Overhead press", EquipmentGroup.BARBELL, MuscleGroup.SHOULDERS),
    BARBELL_ROW("Barbell row", EquipmentGroup.BARBELL, MuscleGroup.BACK),
    INCLINE_DUMBBELL_PRESS("Incline dumbbell press", EquipmentGroup.DUMBBELLS, MuscleGroup.CHEST),
    DUMBBELL_CURL("Dumbbell curl", EquipmentGroup.DUMBBELLS, MuscleGroup.ARMS),
    LATERAL_RAISE("Lateral raise", EquipmentGroup.DUMBBELLS, MuscleGroup.SHOULDERS),
    LAT_PULLDOWN("Lat pulldown", EquipmentGroup.CABLE, MuscleGroup.BACK),
    TRICEPS_PUSHDOWN("Triceps pushdown", EquipmentGroup.CABLE, MuscleGroup.ARMS),
    LEG_PRESS("Leg press", EquipmentGroup.MACHINES, MuscleGroup.LEGS),
    LEG_CURL("Leg curl", EquipmentGroup.MACHINES, MuscleGroup.LEGS),
    ;

    /** The same as in the exercise catalogue. */
    val id = name.lowercase().replace('_', '-')
}

/** Returns the ID of the new routine. */
suspend fun ZorliftDatabase.saveTrialRoutine(plan: TrialPlan): String {
    val now = Instant.now()
    val routine = RoutineEntity(newId(), "Trial", position = 0, archivedAt = null, createdAt = now, updatedAt = now)
    routines().insert(routine)
    plan.exercises.forEachIndexed { index, exercise ->
        if (exercises().byId(exercise.id) == null) exercises().insert(exercise.toEntity(now))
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

private fun TrialExercise.toEntity(now: Instant) =
    ExerciseEntity(
        id = id,
        name = label,
        equipmentGroup = equipment,
        muscleGroup = muscle,
        logType = LogType.WEIGHT_REPS,
        loadType = LoadType.EXTERNAL,
        perHand = equipment == EquipmentGroup.DUMBBELLS,
        steps = "",
        tip = null,
        demoId = null,
        isBuiltIn = true,
        copiedFromId = null,
        archivedAt = null,
        createdAt = now,
        updatedAt = now,
    )
