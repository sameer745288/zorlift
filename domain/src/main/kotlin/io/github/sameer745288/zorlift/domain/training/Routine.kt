package io.github.sameer745288.zorlift.domain.training

import java.io.Serializable
import java.time.Instant
import java.time.LocalDate
import kotlin.math.roundToInt

/** Serializable, so that an unsaved routine survives Android closing the app. */
data class Routine(
    val id: String,
    val name: String,
    val exercises: List<RoutineExercise>,
) : Serializable {
    val sets: Int get() = exercises.sumOf { it.targets.sets }
}

data class RoutineExercise(
    /** Not the exercise itself, but its place in this routine. */
    val id: String,
    val exerciseId: String,
    val name: String,
    val logType: LogType,
    val usesBarbell: Boolean,
    val usesWeight: Boolean,
    val muscleGroup: MuscleGroup,
    val targets: Targets = Targets(),
    /** Neighbours with the same number are done in turn. */
    val supersetGroup: Int? = null,
    /** False for an exercise the user made. */
    val hasDemo: Boolean = true,
    /** A set without a weight means nothing, unlike a pull-up with nothing added. */
    val needsWeight: Boolean = usesWeight,
) : Serializable {
    val progressions: List<Progression> get() = progressionsFor(logType, needsWeight)
}

const val DEFAULT_SECONDS = 30

internal const val MOST_SETS = 10

/** One set of targets for all sets of an exercise. Every change stays inside the limits. */
data class Targets(
    val sets: Int = 3,
    val repsMin: Int = 8,
    val repsMax: Int = 12,
    /** Used instead of the reps when an exercise is logged by time. */
    val seconds: Int = DEFAULT_SECONDS,
    val restSeconds: Int = 90,
    /** Null while the user has not said. */
    val startWeightGrams: Int? = null,
    val progression: Progression = Progression.MANUAL,
    /** What [Progression.ADD_WEIGHT] adds. Null is the usual step of the unit. */
    val weightStepGrams: Int? = null,
) : Serializable {
    fun withSets(value: Int) = copy(sets = value.coerceIn(1, MOST_SETS))

    fun withRepsMin(value: Int) = copy(repsMin = value.coerceIn(1, repsMax))

    fun withRepsMax(value: Int) = copy(repsMax = value.coerceIn(repsMin, 100))

    fun withSeconds(value: Int) = copy(seconds = value.coerceIn(5, 600))

    fun withRest(seconds: Int) = copy(restSeconds = seconds.coerceIn(0, 600))

    fun withStartWeight(grams: Int) = copy(startWeightGrams = grams.coerceAtMost(1_000_000).takeIf { it > 0 })
}

data class RoutineSummary(
    val id: String,
    val name: String,
    val exercises: Int,
    val sets: Int,
    val lastDone: LastDone?,
)

data class LastDone(
    val startedAt: Instant,
    /** The date the user saw at that moment. */
    val date: LocalDate,
)

/** The routine after the one that was done last. It starts again from the top after the end of the list. */
fun List<RoutineSummary>.upNext(): RoutineSummary? {
    val last =
        filter { it.lastDone != null }.maxByOrNull { checkNotNull(it.lastDone).startedAt } ?: return firstOrNull()
    return this[(indexOf(last) + 1) % size]
}

/** About three and a half minutes for each set, rounded to five minutes. */
fun estimatedMinutes(sets: Int): Int = ((sets * 3.5 / 5).roundToInt() * 5).coerceAtLeast(5)

fun <T> List<T>.moved(
    from: Int,
    to: Int,
): List<T> = toMutableList().apply { add(to, removeAt(from)) }
