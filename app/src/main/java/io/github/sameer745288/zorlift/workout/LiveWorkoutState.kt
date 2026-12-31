package io.github.sameer745288.zorlift.workout

import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.LoggedSet
import io.github.sameer745288.zorlift.domain.training.SetType
import java.io.Serializable
import java.time.Instant

sealed interface LiveWorkoutState {
    data object Loading : LiveWorkoutState

    data object NoWorkout : LiveWorkoutState

    data class Logging(
        /** The exercise in the library, for its demo. */
        val exerciseId: String,
        val exerciseName: String,
        val logType: LogType,
        val usesBarbell: Boolean,
        val usesWeight: Boolean,
        val perHand: Boolean,
        /** Counts working sets from 1. */
        val setNumber: Int,
        /** Null while the user does as many as they like. */
        val plannedSets: Int?,
        /** The same set last time. */
        val last: LoggedSet?,
        val draft: SetDraft,
        /** False while a weight is needed and not known yet. */
        val canLog: Boolean,
        val rows: List<SetRow>,
        val saveFailed: Boolean,
        /** False when no other exercise has the same main muscle. */
        val canSwap: Boolean,
        /** Null for an ordinary exercise. */
        val superset: SupersetState?,
        /** The user says when this exercise is done, instead of a plan. */
        val canStop: Boolean = false,
        /** Nothing is logged yet in a workout without a routine, so leaving it keeps nothing. */
        val leavesNothing: Boolean = false,
        val changeFailed: Boolean = false,
        val hasDemo: Boolean = true,
    ) : LiveWorkoutState

    /** The timer of a plank or a carry is running. */
    data class Holding(
        val exerciseName: String,
        val setNumber: Int,
        val plannedSets: Int?,
        val seconds: Int,
        val goalSeconds: Int,
        val lastSeconds: Int?,
    ) : LiveWorkoutState

    data class Resting(
        /** Changes when the user makes the rest longer or shorter. */
        val endsAt: Instant,
        val secondsLeft: Int,
        val totalSeconds: Int,
        val nextExercise: String,
        /** Null for an exercise without a weight. */
        val nextWeightGrams: Int?,
        val nextSet: Int,
        val plannedSets: Int?,
        val last: LoggedSet?,
        val aimReps: Int?,
        val aimSeconds: Int?,
    ) : LiveWorkoutState {
        /** More than the goal, with no less weight. Then the goal would be a step back. */
        val isPastAim: Boolean
            get() {
                if (last == null || (nextWeightGrams ?: 0) > (last.weightGrams ?: 0)) return false
                return isMore(last.reps, aimReps) || isMore(last.seconds, aimSeconds)
            }

        private fun isMore(
            done: Int?,
            aim: Int?,
        ) = done != null && aim != null && done > aim
    }

    data class AllDone(
        val exerciseName: String,
        val sets: Int,
        val rows: List<SetRow>,
    ) : LiveWorkoutState

    /** Between two exercises of a workout without a routine. */
    data class WhatsNext(
        val sets: Int,
        val minutes: Int,
        val done: List<DoneExercise>,
        val changeFailed: Boolean,
    ) : LiveWorkoutState
}

data class DoneExercise(
    /** Its place in the workout, not the exercise in the library. */
    val id: String,
    val name: String,
    val sets: Int,
    val best: LoggedSet?,
)

data class SupersetState(
    val exercises: List<SupersetExercise>,
    /** What follows this set without a rest. Null at the end of a round. */
    val next: String?,
    /** The rest after this set. Null when there is none. */
    val restSeconds: Int?,
)

data class SupersetExercise(
    /** Its place in the workout, not the exercise in the library. */
    val id: String,
    val name: String,
    val sets: Int,
    val plannedSets: Int,
    val isShown: Boolean,
) {
    val isDone: Boolean get() = sets >= plannedSets
}

/** The exercise of a superset that the user chose. It counts until the next set is logged. */
data class Chosen(
    val id: String,
    val loggedSets: Int,
) : Serializable

/** The numbers on screen that are not logged yet. They survive the app being closed by Android. */
data class SetDraft(
    /** The set these numbers belong to, so that they never leak into the next one. */
    val exerciseId: String,
    val position: Int,
    val type: SetType,
    val weightGrams: Int,
    val reps: Int,
    val repsLeft: Int?,
    val goalSeconds: Int,
    /** When the timer started, in UTC milliseconds. Null while it is not running. */
    val timerStartedAt: Long? = null,
    /** What the timer showed when it stopped, or what the user made of it. */
    val timedSeconds: Int? = null,
) : Serializable {
    val seconds: Int get() = timedSeconds ?: goalSeconds
}

data class SetRow(
    /** Counts working sets from 1. Null for a warm-up or a drop set. */
    val number: Int?,
    val type: SetType,
    val today: LoggedSet?,
    val isNow: Boolean,
    val last: LoggedSet?,
)

enum class LiveWorkoutEvent { SetLogged, GoalReached, RestOver, AddExercise, Finished, Left }
