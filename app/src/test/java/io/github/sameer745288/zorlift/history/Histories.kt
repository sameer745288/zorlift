package io.github.sameer745288.zorlift.history

import io.github.sameer745288.zorlift.domain.training.ExerciseHistory
import io.github.sameer745288.zorlift.domain.training.ExerciseWorkout
import io.github.sameer745288.zorlift.domain.training.LoadType
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.RecordedSet
import io.github.sameer745288.zorlift.domain.training.SetType
import java.time.LocalDate

/** An exercise with one set of 8 reps in each workout, and a workout every week until [last]. */
fun weekly(
    name: String,
    last: LocalDate,
    vararg kilograms: Int,
) = ExerciseHistory(
    exerciseId = name,
    name = name,
    logType = LogType.WEIGHT_REPS,
    loadType = LoadType.EXTERNAL,
    workouts =
        kilograms.mapIndexed { index, weight ->
            ExerciseWorkout(
                workoutId = "$name $index",
                date = last.minusWeeks((kilograms.lastIndex - index).toLong()),
                sets = listOf(RecordedSet(SetType.WORKING, weight * 1_000, reps = 8, bodyweightGrams = null)),
            )
        },
)
