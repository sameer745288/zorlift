package io.github.sameer745288.zorlift.domain.training

import java.time.LocalDate

/** The working sets of one exercise in the library, from finished workouts only. */
data class ExerciseHistory(
    val exerciseId: String,
    val name: String,
    val logType: LogType,
    val loadType: LoadType,
    /** The oldest comes first. */
    val workouts: List<ExerciseWorkout>,
)

data class ExerciseWorkout(
    val workoutId: String,
    /** The date the user saw. */
    val date: LocalDate,
    val sets: List<RecordedSet>,
)

/** What one set of an exercise is compared by. */
enum class Measure { ONE_REP_MAX, REPS, TIME }

/** The best set of one workout. */
data class BestSet(
    val date: LocalDate,
    val set: RecordedSet,
    /** Grams, reps or seconds. */
    val value: Int,
)

data class LiftRecord(
    val exerciseId: String,
    val name: String,
    val measure: Measure,
    val best: BestSet,
)

/** Above this, the formula says too little to show a number. */
private const val MOST_REPS_FOR_ESTIMATE = 12

/** The formula of Epley. Null when there is nothing to estimate from. */
fun estimatedOneRepMax(
    grams: Int,
    reps: Int,
): Int? =
    when {
        grams <= 0 || reps !in 1..MOST_REPS_FOR_ESTIMATE -> null
        reps == 1 -> grams
        else -> ((grams.toLong() * (30 + reps) + 15) / 30).toInt()
    }

/**
 * Null when the exercise has no number to compare.
 * A pull-up is compared by reps for as long as the body weight is not known.
 */
val ExerciseHistory.measure: Measure?
    get() =
        when {
            logType == LogType.TIME -> Measure.TIME
            logType == LogType.REPS -> Measure.REPS
            workouts.any { workout -> workout.sets.any { it.oneRepMax(loadType) != null } } -> Measure.ONE_REP_MAX
            loadType == LoadType.EXTERNAL -> null
            else -> Measure.REPS
        }

/** The best set of each workout, the oldest first. A workout without a set that can be compared is left out. */
fun ExerciseHistory.bestSets(): List<BestSet> {
    val measure = measure ?: return emptyList()
    return workouts.mapNotNull { workout ->
        workout.sets
            .mapNotNull { set -> set.value(measure, loadType)?.let { BestSet(workout.date, set, it) } }
            .maxByOrNull { it.value }
    }
}

/** Every time the best so far was beaten. The first workout is where it starts, and a tie is no record. */
fun ExerciseHistory.records(): List<LiftRecord> {
    val measure = measure ?: return emptyList()
    val sets = bestSets()
    var best = sets.firstOrNull() ?: return emptyList()
    return buildList {
        sets.forEach { set ->
            if (set.value > best.value) {
                best = set
                add(LiftRecord(exerciseId, name, measure, set))
            }
        }
    }
}

private fun RecordedSet.oneRepMax(loadType: LoadType): Int? {
    val grams = loadGrams(loadType) ?: return null
    return estimatedOneRepMax(grams, reps ?: return null)
}

private fun RecordedSet.value(
    measure: Measure,
    loadType: LoadType,
): Int? =
    when (measure) {
        Measure.ONE_REP_MAX -> oneRepMax(loadType)
        Measure.REPS -> reps
        Measure.TIME -> seconds
    }?.takeIf { it > 0 }
