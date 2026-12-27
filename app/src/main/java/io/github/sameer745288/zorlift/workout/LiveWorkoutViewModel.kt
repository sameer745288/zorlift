package io.github.sameer745288.zorlift.workout

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.training.LiveExercise
import io.github.sameer745288.zorlift.domain.training.LiveWorkout
import io.github.sameer745288.zorlift.domain.training.LogResult
import io.github.sameer745288.zorlift.domain.training.LoggedSet
import io.github.sameer745288.zorlift.domain.training.SetType
import io.github.sameer745288.zorlift.domain.training.WorkoutRepository
import io.github.sameer745288.zorlift.domain.training.nextNumbers
import io.github.sameer745288.zorlift.domain.training.restAfter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import javax.inject.Inject

/** Buttons that follow each other sit in the same place, so a second tap within this time is not meant. */
internal const val DOUBLE_TAP_MS = 600L

@HiltViewModel
class LiveWorkoutViewModel
    @Inject
    constructor(
        private val repository: WorkoutRepository,
        private val clock: Clock,
        private val saved: SavedStateHandle,
    ) : ViewModel() {
        private val saveFailed = MutableStateFlow(false)
        private val eventChannel = Channel<LiveWorkoutEvent>(Channel.BUFFERED)

        /** When the screen last changed under the user's thumb. */
        private var changedAt: Instant? = null

        val events: Flow<LiveWorkoutEvent> = eventChannel.receiveAsFlow()

        @OptIn(ExperimentalCoroutinesApi::class)
        val state: StateFlow<LiveWorkoutState> =
            combine(repository.live, saved.getStateFlow<SetDraft?>(DRAFT, null), saveFailed, ::Triple)
                .transformLatest { (workout, draft, failed) ->
                    if (workout == null) {
                        emit(LiveWorkoutState.NoWorkout)
                        return@transformLatest
                    }
                    val end = workout.restEndsAt
                    val exercise = workout.current
                    if (end != null && exercise != null && end > clock.instant()) {
                        countdown(end).collect { emit(exercise.resting(it)) }
                        changedAt = clock.instant()
                        eventChannel.send(LiveWorkoutEvent.RestOver)
                    }
                    emit(exercise?.logging(draft, failed) ?: workout.allDone())
                }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LiveWorkoutState.Loading)

        fun changeWeight(grams: Int) = edit { it.copy(weightGrams = grams.coerceIn(0, MAX_WEIGHT_GRAMS)) }

        fun changeReps(reps: Int) = edit { it.copy(reps = reps.coerceIn(0, MAX_REPS)) }

        /** Tapping the chosen number again takes the answer back. */
        fun changeRepsLeft(value: Int) = edit { it.copy(repsLeft = if (it.repsLeft == value) null else value) }

        fun nextSetType() = edit { it.copy(type = SetType.entries[(it.type.ordinal + 1) % SetType.entries.size]) }

        fun logSet() {
            val logging = state.value as? LiveWorkoutState.Logging ?: return
            if (!logging.canLog || justChanged()) return
            val draft = logging.draft
            changedAt = clock.instant()
            viewModelScope.launch {
                val workout = repository.live.first() ?: return@launch
                val exercise = workout.exercises.firstOrNull { it.id == draft.exerciseId } ?: return@launch
                val result =
                    repository.log(
                        exerciseId = draft.exerciseId,
                        position = draft.position,
                        set = LoggedSet(draft.type, draft.weightGrams, draft.reps, draft.repsLeft),
                        restSeconds = workout.restAfter(exercise, draft.type),
                    )
                saveFailed.value = result == LogResult.NotSaved
                if (result == LogResult.Logged) eventChannel.send(LiveWorkoutEvent.SetLogged)
            }
        }

        fun skipRest() {
            if (state.value !is LiveWorkoutState.Resting || justChanged()) return
            changedAt = clock.instant()
            viewModelScope.launch { repository.changeRestEnd(null) }
        }

        fun changeRest(seconds: Long) {
            if (state.value !is LiveWorkoutState.Resting || justChanged()) return
            viewModelScope.launch {
                val end = repository.live.first()?.restEndsAt ?: return@launch
                val newEnd = end.plusSeconds(seconds).takeIf { it > clock.instant() }
                if (newEnd == null) changedAt = clock.instant()
                repository.changeRestEnd(newEnd)
            }
        }

        /** Only shows the summary. The workout is saved from there. */
        fun finish() {
            if (justChanged()) return
            eventChannel.trySend(LiveWorkoutEvent.Finished)
        }

        /**
         * "Log set" and "Skip rest" sit in the same place. Without this pause a double tap would skip the rest,
         * or log a set that nobody did.
         */
        private fun justChanged() = changedAt?.let { clock.instant() < it.plusMillis(DOUBLE_TAP_MS) } ?: false

        private fun edit(change: (SetDraft) -> SetDraft) {
            val draft = (state.value as? LiveWorkoutState.Logging)?.draft ?: return
            saved[DRAFT] = change(draft)
        }

        private fun countdown(end: Instant): Flow<Int> =
            flow {
                while (true) {
                    val left = end.toEpochMilli() - clock.millis()
                    if (left <= 0) return@flow
                    emit(((left + 999) / 1_000).toInt())
                    delay((left - 1) % 1_000 + 1)
                }
            }

        private companion object {
            const val DRAFT = "draft"
            const val MAX_WEIGHT_GRAMS = 1_000_000
            const val MAX_REPS = 999
        }
    }

private fun LiveExercise.logging(
    draft: SetDraft?,
    saveFailed: Boolean,
): LiveWorkoutState.Logging {
    val numbers = nextNumbers()
    val shown =
        draft?.takeIf { it.exerciseId == id && it.position == logged.size }
            ?: SetDraft(id, logged.size, SetType.WORKING, numbers.weightGrams, numbers.reps, repsLeft = null)
    return LiveWorkoutState.Logging(
        exerciseId = exerciseId,
        exerciseName = name,
        usesBarbell = usesBarbell,
        perHand = perHand,
        setNumber = workingSets + 1,
        plannedSets = plannedSets,
        lastReps = lastTime.getOrNull(workingSets)?.reps,
        draft = shown,
        canLog = shown.weightGrams > 0 || !needsWeight,
        rows = rows(),
        saveFailed = saveFailed,
    )
}

private fun LiveExercise.resting(secondsLeft: Int) =
    LiveWorkoutState.Resting(
        secondsLeft = secondsLeft,
        totalSeconds = restSeconds,
        nextExercise = name,
        nextWeightGrams = nextNumbers().weightGrams,
        nextSet = workingSets + 1,
        plannedSets = plannedSets,
        lastReps = lastTime.getOrNull(workingSets)?.reps,
        aimReps = repsMax,
    )

private fun LiveWorkout.allDone(): LiveWorkoutState {
    val last = exercises.lastOrNull() ?: return LiveWorkoutState.NoWorkout
    return LiveWorkoutState.AllDone(last.name, last.workingSets, last.rows())
}

/** What was logged, in order, and then the planned sets that are left. */
private fun LiveExercise.rows(): List<SetRow> {
    var number = 0
    val done =
        logged.map { set ->
            if (set.type == SetType.WORKING) {
                SetRow(number + 1, set.type, set, isNow = false, last = lastTime.getOrNull(number)).also { number++ }
            } else {
                SetRow(number = null, set.type, set, isNow = false, last = null)
            }
        }
    val left =
        (number until plannedSets).map {
            SetRow(it + 1, SetType.WORKING, today = null, isNow = it == number, last = lastTime.getOrNull(it))
        }
    return done + left
}
