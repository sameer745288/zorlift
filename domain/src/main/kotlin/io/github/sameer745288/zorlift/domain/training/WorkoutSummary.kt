package io.github.sameer745288.zorlift.domain.training

import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/** What was logged in one workout. */
data class WorkoutRecord(
    val startedAt: Instant,
    /** The date the user saw. */
    val date: LocalDate,
    val lastSetAt: Instant,
    val exercises: List<RecordedExercise>,
)

data class RecordedExercise(
    val exerciseId: String,
    val name: String,
    val loadType: LoadType,
    /** The weight is for one hand, so it counts twice. */
    val perHand: Boolean,
    val sets: List<RecordedSet>,
)

data class RecordedSet(
    val type: SetType,
    val weightGrams: Int?,
    val reps: Int?,
    val bodyweightGrams: Int?,
)

data class WorkoutSummary(
    val date: LocalDate,
    val minutes: Int,
    val sets: Int,
    val volumeGrams: Long,
    /** Names of exercises that [volumeGrams] leaves out, because a weight is not known. */
    val withoutVolume: List<String>,
    val exercises: List<ExerciseReps>,
    /** When this routine was done before. Null the first time. */
    val lastDate: LocalDate?,
    /** Null when it was not more than last time. Fewer reps are never pointed out. */
    val moreReps: Int?,
)

data class ExerciseReps(
    val name: String,
    val reps: Int,
    /** Null when this exercise was not part of the last workout. */
    val lastReps: Int?,
)

/** Compares with [last], the workout before this one with the same routine. */
fun WorkoutRecord.summary(last: WorkoutRecord?): WorkoutSummary {
    val reps = repsByExercise()
    val lastReps = last?.repsByExercise().orEmpty()
    val volumes = exercises.filter { it.sets.isNotEmpty() }.map { it.name to it.volumeGrams() }
    return WorkoutSummary(
        date = date,
        minutes = minutes(),
        sets = exercises.sumOf { exercise -> exercise.sets.count { it.type == SetType.WORKING } },
        volumeGrams = volumes.sumOf { (_, volume) -> volume ?: 0 },
        withoutVolume = volumes.filter { (_, volume) -> volume == null }.map { (name, _) -> name }.distinct(),
        exercises =
            reps.map { (id, count) ->
                ExerciseReps(exercises.first { it.exerciseId == id }.name, count, lastReps[id])
            },
        lastDate = last?.date,
        moreReps = (reps.values.sum() - lastReps.values.sum()).takeIf { last != null && it > 0 },
    )
}

/** From the start to the last set. Looking at the summary for an hour does not make the workout longer. */
fun WorkoutRecord.minutes(): Int = minutesBetween(startedAt, lastSetAt)

/** Rounded, and at least one. */
fun minutesBetween(
    start: Instant,
    end: Instant,
): Int = ((Duration.between(start, end).seconds + 30) / 60).toInt().coerceAtLeast(1)

/** Only working sets, and only exercises that have one. */
private fun WorkoutRecord.repsByExercise(): Map<String, Int> =
    exercises
        .flatMap { exercise ->
            exercise.sets.filter { it.type == SetType.WORKING }.map { exercise.exerciseId to (it.reps ?: 0) }
        }.groupBy({ it.first }, { it.second })
        .mapValues { (_, reps) -> reps.sum() }

/**
 * Weight times reps, without warm-ups. Null when a weight is not known, because a guess would be wrong.
 * An exercise that has no weight at all, such as a push-up, has a volume of zero.
 */
fun RecordedExercise.volumeGrams(): Long? {
    if (loadType == LoadType.NONE) return 0
    return sets
        .filter { it.type != SetType.WARMUP }
        .map { set ->
            val load = set.loadGrams(loadType) ?: return null
            load.toLong() * (set.reps ?: return null) * if (perHand) 2 else 1
        }.sum()
}

private fun RecordedSet.loadGrams(loadType: LoadType): Int? =
    when (loadType) {
        LoadType.EXTERNAL -> weightGrams
        LoadType.BODYWEIGHT_PLUS -> bodyweightGrams?.plus(weightGrams ?: 0)
        LoadType.ASSISTED -> bodyweightGrams?.minus(weightGrams ?: 0)?.coerceAtLeast(0)
        LoadType.NONE -> null
    }
