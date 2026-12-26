package io.github.sameer745288.zorlift.data.database

import java.time.Instant

internal val Now: Instant = Instant.parse("2026-12-26T18:00:00Z")

internal val BenchPress =
    ExerciseEntity(
        id = "bench-press",
        name = "Bench press",
        equipmentGroup = EquipmentGroup.BARBELL,
        muscleGroup = MuscleGroup.CHEST,
        logType = LogType.WEIGHT_REPS,
        loadType = LoadType.EXTERNAL,
        perHand = false,
        steps = "Lower the bar to your chest.\nPress it up.",
        tip = null,
        demoId = "bench-press",
        isBuiltIn = true,
        copiedFromId = null,
        archivedAt = null,
        createdAt = Now,
        updatedAt = Now,
    )

internal val PushA =
    RoutineEntity(id = "push-a", name = "Push A", position = 0, archivedAt = null, createdAt = Now, updatedAt = Now)

internal val PushABench =
    RoutineExerciseEntity(
        id = "push-a-bench",
        routineId = PushA.id,
        exerciseId = BenchPress.id,
        position = 0,
        sets = 4,
        repsMin = 6,
        repsMax = 8,
        secondsTarget = null,
        restSeconds = 150,
        startWeightGrams = 72_500,
        supersetGroup = null,
        progression = Progression.ADD_WEIGHT,
        createdAt = Now,
        updatedAt = Now,
    )
