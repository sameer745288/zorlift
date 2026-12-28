package io.github.sameer745288.zorlift.domain.training

import io.github.sameer745288.zorlift.domain.settings.WeightUnit
import java.time.Duration
import java.time.Instant

/** Stored by name in the database. Renaming one needs a migration. */
enum class SetType { WORKING, WARMUP, DROP }

data class LoggedSet(
    val type: SetType,
    val weightGrams: Int?,
    val reps: Int?,
    /** 0 to 3, where 3 means three or more. Null when the user did not say. */
    val repsLeft: Int? = null,
    /** Only for exercises that are logged by time. */
    val seconds: Int? = null,
)

data class LiveExercise(
    val id: String,
    /** The exercise in the library, for its demo. */
    val exerciseId: String,
    val name: String,
    val logType: LogType,
    val usesBarbell: Boolean,
    val usesWeight: Boolean,
    /** The weight is for one hand. */
    val perHand: Boolean,
    /** A set without a weight means nothing, unlike a pull-up with nothing added. */
    val needsWeight: Boolean,
    /** Null while the user does as many as they like. */
    val plannedSets: Int?,
    val repsMax: Int?,
    val secondsTarget: Int?,
    val restSeconds: Int,
    val startWeightGrams: Int?,
    /** Neighbours with the same number are done in turn. */
    val supersetGroup: Int?,
    val logged: List<LoggedSet>,
    /** The working sets of the latest finished workout with this exercise. */
    val lastTime: List<LoggedSet>,
    /** What the routine had here. Another exercise only after a swap. */
    val plannedExerciseId: String = exerciseId,
    /** False for an exercise the user made. */
    val hasDemo: Boolean = true,
    val repsMin: Int? = null,
    /** Chosen after the last workout with this routine, so it counts more than last time. */
    val hasNewStart: Boolean = false,
) {
    /** Warm-ups and drop sets do not use up a planned set. */
    val workingSets: Int get() = logged.count { it.type == SetType.WORKING }
    val isDone: Boolean get() = plannedSets != null && workingSets >= plannedSets
}

data class LiveWorkout(
    val id: String,
    /** Null for a workout without a routine, and once the routine is gone. */
    val routineId: String?,
    val routineName: String,
    val startedAt: Instant,
    /** When something was last saved, such as a set. */
    val changedAt: Instant,
    val restEndsAt: Instant?,
    /** The exercise of the latest set. The rest belongs to it, even when another exercise is next. */
    val lastLoggedId: String?,
    val exercises: List<LiveExercise>,
) {
    /** Nothing says what comes next, so the user chooses the exercises on the way. */
    val isQuick: Boolean get() = routineId == null

    val blocks: List<List<LiveExercise>> get() = exercises.blocks { it.supersetGroup }

    /** The exercise to do now, or null when every planned set is logged. In a superset it is the one that is behind. */
    val current: LiveExercise?
        get() =
            blocks
                .firstNotNullOfOrNull { block -> block.filterNot { it.isDone }.ifEmpty { null } }
                ?.minByOrNull(::rounds)

    /** How long the rest after the latest set is meant to be. */
    val plannedRest: Int?
        get() = exercises.firstOrNull { it.id == lastLoggedId }?.let { blockOf(it).last().restSeconds }

    val loggedSets: Int get() = exercises.sumOf { it.logged.size }

    /** Left open so long ago that the user has most likely gone home. */
    fun isForgotten(now: Instant): Boolean = changedAt.plus(Duration.ofHours(12)) < now
}

data class SetNumbers(
    val weightGrams: Int,
    val reps: Int,
    val seconds: Int = DEFAULT_SECONDS,
)

/** The numbers to start the next set with, so that repeating a set takes one tap. */
fun LiveExercise.nextNumbers(barGrams: Int = WeightUnit.KILOGRAMS.barGrams): SetNumbers {
    val last = lastTime.firstOrNull()
    if (hasNewStart && logged.isEmpty() && startWeightGrams != null) {
        // More weight means fewer reps at first.
        val isMore = startWeightGrams > (last?.weightGrams ?: 0)
        return SetNumbers(startWeightGrams, reps = (if (isMore) repsMin else last?.reps) ?: repsMax ?: 0)
    }
    val before = logged.lastOrNull() ?: last
    return SetNumbers(
        weightGrams = before?.weightGrams ?: startWeightGrams ?: if (usesBarbell) barGrams else 0,
        reps = before?.reps ?: repsMax ?: 0,
        // The goal, and not the time of the set before, which is rarely a round number.
        seconds = secondsTarget ?: before?.seconds ?: DEFAULT_SECONDS,
    )
}

/** The working sets here, together with those from before a swap. */
fun LiveWorkout.rounds(exercise: LiveExercise): Int =
    exercises.filter { it.plannedExerciseId == exercise.plannedExerciseId }.sumOf { it.workingSets }

/** Null after the very last set, and before the next exercise of a superset. */
fun LiveWorkout.restAfter(
    exercise: LiveExercise,
    type: SetType,
): Int? {
    val isOpenEnded = exercises.any { it.plannedSets == null }
    val left = exercises.sumOf { ((it.plannedSets ?: 0) - it.workingSets).coerceAtLeast(0) }
    val leftAfter = if (type == SetType.WORKING) left - 1 else left
    if (type == SetType.WORKING && nextInRound(exercise) != null) return null
    return blockOf(exercise).last().restSeconds.takeIf { (isOpenEnded || leftAfter > 0) && it > 0 }
}
