package io.github.sameer745288.zorlift.history

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.training.DeletedSet
import io.github.sameer745288.zorlift.domain.training.HistoryRepository
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.LoggedSet
import io.github.sameer745288.zorlift.domain.training.PastExercise
import io.github.sameer745288.zorlift.domain.training.PastSet
import io.github.sameer745288.zorlift.domain.training.PastWorkout
import io.github.sameer745288.zorlift.domain.training.SetType
import io.github.sameer745288.zorlift.workout.DOUBLE_TAP_MS
import io.github.sameer745288.zorlift.workout.MAX_REPS
import io.github.sameer745288.zorlift.workout.MAX_SECONDS
import io.github.sameer745288.zorlift.workout.MAX_WEIGHT_GRAMS
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.Serializable
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

sealed interface PastWorkoutState {
    data object Loading : PastWorkoutState

    /** It is no longer there, so there is nothing to show. */
    data object Gone : PastWorkoutState

    data class Open(
        val workout: PastWorkout,
        val today: LocalDate,
        /** Null while the whole workout is shown. */
        val correcting: Correcting?,
        /** What can still be put back. */
        val deleted: Deleted?,
        val saveFailed: Boolean,
    ) : PastWorkoutState
}

data class Correcting(
    val exercise: PastExercise,
    /** As it is saved now. */
    val set: PastSet,
    val correction: Correction,
) {
    val canSave: Boolean get() = correction.weightGrams > 0 || !exercise.needsWeight
}

/** The numbers on screen that are not saved yet. They survive the app being closed by Android. */
data class Correction(
    val setId: String,
    val type: SetType,
    val weightGrams: Int,
    val reps: Int,
    val seconds: Int,
    val repsLeft: Int?,
) : Serializable

data class Deleted(
    val exerciseName: String,
    val number: Int?,
    val type: SetType,
    val rows: DeletedSet,
)

@HiltViewModel(assistedFactory = PastWorkoutViewModel.Factory::class)
class PastWorkoutViewModel
    @AssistedInject
    constructor(
        @Assisted id: String,
        private val history: HistoryRepository,
        private val clock: Clock,
        private val saved: SavedStateHandle,
    ) : ViewModel() {
        private val deleted = MutableStateFlow<Deleted?>(null)
        private val saveFailed = MutableStateFlow(false)

        private var lastSeen: PastWorkout? = null
        private var changedAt: Instant? = null
        private var isSaving = false

        val state: StateFlow<PastWorkoutState> =
            combine(
                workout(id),
                saved.getStateFlow<Correction?>(CORRECTION, null),
                deleted,
                saveFailed,
            ) { workout, correction, deleted, failed ->
                if (workout == null) {
                    PastWorkoutState.Gone
                } else {
                    PastWorkoutState.Open(
                        workout = workout,
                        today = clock.instant().atZone(ZoneId.systemDefault()).toLocalDate(),
                        correcting = correction?.let(workout::correcting),
                        deleted = deleted,
                        saveFailed = failed,
                    )
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PastWorkoutState.Loading)

        /** A workout goes with its last set. Its empty page stays open, because that is where Undo is. */
        private fun workout(id: String): Flow<PastWorkout?> =
            history.workout(id).map { workout ->
                if (workout != null) lastSeen = workout
                workout ?: lastSeen?.let { it.copy(summary = it.summary.copy(sets = 0), exercises = emptyList()) }
            }

        fun correct(set: PastSet) {
            if (justChanged()) return
            saveFailed.value = false
            saved[CORRECTION] =
                Correction(
                    setId = set.id,
                    type = set.logged.type,
                    weightGrams = set.logged.weightGrams ?: 0,
                    reps = set.logged.reps ?: 0,
                    seconds = set.logged.seconds ?: 1,
                    repsLeft = set.logged.repsLeft,
                )
        }

        fun changeWeight(grams: Int) = edit { it.copy(weightGrams = grams.coerceIn(0, MAX_WEIGHT_GRAMS)) }

        fun changeReps(reps: Int) = edit { it.copy(reps = reps.coerceIn(0, MAX_REPS)) }

        fun changeSeconds(seconds: Int) = edit { it.copy(seconds = seconds.coerceIn(1, MAX_SECONDS)) }

        /** Tapping the chosen number again takes the answer back. */
        fun changeRepsLeft(value: Int) = edit { it.copy(repsLeft = if (it.repsLeft == value) null else value) }

        fun changeType(type: SetType) = edit { it.copy(type = type) }

        fun stopCorrecting() {
            saveFailed.value = false
            saved[CORRECTION] = null
        }

        fun save() {
            val correcting = open()?.correcting?.takeIf { it.canSave } ?: return
            change {
                history.correct(correcting.set.id, correcting.exercise.toSet(correcting.correction))
            }
        }

        fun delete() {
            val (exercise, set) = open()?.correcting ?: return
            change {
                val rows = history.delete(set.id)
                if (rows != null) deleted.value = Deleted(exercise.name, set.number, set.logged.type, rows)
                rows != null
            }
        }

        fun undo() {
            val rows = deleted.value?.rows ?: return
            viewModelScope.launch {
                saveFailed.value = !history.putBack(rows)
                if (!saveFailed.value) deleted.value = null
            }
        }

        fun forgetDeleted() {
            deleted.value = null
        }

        /** The sets are where the buttons were, so a double tap on "Save changes" must not open one. */
        private fun justChanged() = changedAt?.let { clock.instant() < it.plusMillis(DOUBLE_TAP_MS) } ?: false

        /** Goes back to the workout, but only once the change is in the database. */
        private fun change(save: suspend () -> Boolean) {
            if (isSaving) return
            isSaving = true
            viewModelScope.launch {
                val isSaved = save()
                if (isSaved) {
                    changedAt = clock.instant()
                    saved[CORRECTION] = null
                }
                saveFailed.value = !isSaved
                isSaving = false
            }
        }

        private fun edit(change: (Correction) -> Correction) {
            saved[CORRECTION] = change(saved.get<Correction>(CORRECTION) ?: return)
        }

        private fun open() = state.value as? PastWorkoutState.Open

        @AssistedFactory
        interface Factory {
            fun create(id: String): PastWorkoutViewModel
        }

        private companion object {
            const val CORRECTION = "correction"
        }
    }

private fun PastWorkout.correcting(correction: Correction): Correcting? =
    exercises.firstNotNullOfOrNull { exercise ->
        exercise.sets.firstOrNull { it.id == correction.setId }?.let { Correcting(exercise, it, correction) }
    }

/** Only what this exercise is logged by, as while training. */
private fun PastExercise.toSet(correction: Correction): LoggedSet {
    val isTimed = logType == LogType.TIME
    return LoggedSet(
        type = correction.type,
        weightGrams = correction.weightGrams.takeIf { usesWeight },
        reps = correction.reps.takeIf { !isTimed },
        repsLeft = correction.repsLeft.takeIf { !isTimed },
        seconds = correction.seconds.takeIf { isTimed },
    )
}
