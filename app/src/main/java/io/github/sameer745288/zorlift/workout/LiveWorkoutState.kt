package io.github.sameer745288.zorlift.workout

import io.github.sameer745288.zorlift.domain.training.LoggedSet
import io.github.sameer745288.zorlift.domain.training.SetType
import java.io.Serializable

sealed interface LiveWorkoutState {
    data object Loading : LiveWorkoutState

    data object NoWorkout : LiveWorkoutState

    data class Logging(
        /** The exercise in the library, for its demo. */
        val exerciseId: String,
        val exerciseName: String,
        val usesBarbell: Boolean,
        val perHand: Boolean,
        /** Counts working sets from 1. */
        val setNumber: Int,
        val plannedSets: Int,
        val lastReps: Int?,
        val draft: SetDraft,
        /** False while a weight is needed and not known yet. */
        val canLog: Boolean,
        val rows: List<SetRow>,
        val saveFailed: Boolean,
    ) : LiveWorkoutState

    data class Resting(
        val secondsLeft: Int,
        val totalSeconds: Int,
        val nextExercise: String,
        val nextWeightGrams: Int,
        val nextSet: Int,
        val plannedSets: Int,
        val lastReps: Int?,
        val aimReps: Int?,
    ) : LiveWorkoutState

    data class AllDone(
        val exerciseName: String,
        val sets: Int,
        val rows: List<SetRow>,
    ) : LiveWorkoutState
}

/** The numbers on screen that are not logged yet. They survive the app being closed by Android. */
data class SetDraft(
    /** The set these numbers belong to, so that they never leak into the next one. */
    val exerciseId: String,
    val position: Int,
    val type: SetType,
    val weightGrams: Int,
    val reps: Int,
    val repsLeft: Int?,
) : Serializable

data class SetRow(
    /** Counts working sets from 1. Null for a warm-up or a drop set. */
    val number: Int?,
    val type: SetType,
    val today: LoggedSet?,
    val isNow: Boolean,
    val last: LoggedSet?,
)

enum class LiveWorkoutEvent { SetLogged, RestOver, Finished }
