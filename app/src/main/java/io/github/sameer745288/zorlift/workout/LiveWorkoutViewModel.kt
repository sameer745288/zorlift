package io.github.sameer745288.zorlift.workout

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.settings.SettingsRepository
import io.github.sameer745288.zorlift.domain.training.Exercise
import io.github.sameer745288.zorlift.domain.training.ExerciseRepository
import io.github.sameer745288.zorlift.domain.training.LiveExercise
import io.github.sameer745288.zorlift.domain.training.LiveWorkout
import io.github.sameer745288.zorlift.domain.training.LogResult
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.LoggedSet
import io.github.sameer745288.zorlift.domain.training.SetType
import io.github.sameer745288.zorlift.domain.training.WorkoutRepository
import io.github.sameer745288.zorlift.domain.training.best
import io.github.sameer745288.zorlift.domain.training.blockOf
import io.github.sameer745288.zorlift.domain.training.minutesBetween
import io.github.sameer745288.zorlift.domain.training.nextInRound
import io.github.sameer745288.zorlift.domain.training.nextNumbers
import io.github.sameer745288.zorlift.domain.training.restAfter
import io.github.sameer745288.zorlift.domain.training.swapOptions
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
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import javax.inject.Inject

/** Buttons that follow each other sit in the same place, so a second tap within this time is not meant. */
internal const val DOUBLE_TAP_MS = 600L

/** What one tap adds to a rest or takes away. */
internal const val REST_STEP_SECONDS = 15L

@HiltViewModel
class LiveWorkoutViewModel
    @Inject
    constructor(
        private val repository: WorkoutRepository,
        exercises: ExerciseRepository,
        private val settings: SettingsRepository,
        private val clock: Clock,
        private val saved: SavedStateHandle,
    ) : ViewModel() {
        private val failure = MutableStateFlow<Failure?>(null)
        private val eventChannel = Channel<LiveWorkoutEvent>(Channel.BUFFERED)

        /** When the screen last changed under the user's thumb. */
        private var changedAt: Instant? = null
        private var shownId: String? = null

        val events: Flow<LiveWorkoutEvent> = eventChannel.receiveAsFlow()

        @OptIn(ExperimentalCoroutinesApi::class)
        val state: StateFlow<LiveWorkoutState> =
            combine(
                repository.live,
                saved.getStateFlow<SetDraft?>(DRAFT, null),
                saved.getStateFlow<Chosen?>(CHOSEN, null),
                failure,
                // A set can be logged before the library has been read.
                exercises.all.onStart { emit(emptyList()) },
                ::Input,
            ).combine(settings.units) { input, units ->
                input to units.plates.barGrams
            }.transformLatest { (input, barGrams) ->
                val (workout, draft, chosen, failure, library) = input
                if (workout == null) {
                    emit(LiveWorkoutState.NoWorkout)
                    return@transformLatest
                }
                val end = workout.restEndsAt
                val exercise = workout.shown(chosen)
                // "Swap exercise" sits where "Log set" is after it.
                val isSwappedAway = shownId != null && workout.exercises.none { it.id == shownId && !it.isDone }
                if (isSwappedAway) changedAt = clock.instant()
                shownId = exercise?.id
                if (end != null && exercise != null && end > clock.instant()) {
                    val total = workout.plannedRest ?: exercise.restSeconds
                    countdown(end).collect { emit(exercise.resting(end, it, total, barGrams)) }
                    changedAt = clock.instant()
                    if (settings.lookAndFeel.first().vibratesAfterRest) eventChannel.send(LiveWorkoutEvent.RestOver)
                }
                val startedAt = draft?.takeIf { exercise?.owns(it) == true }?.timerStartedAt
                if (exercise != null && startedAt != null) {
                    time(startedAt, draft.goalSeconds).collect { emit(exercise.holding(it, draft.goalSeconds)) }
                }
                emit(
                    when {
                        exercise != null -> workout.logging(exercise, draft, failure, library, barGrams)
                        workout.isQuick -> workout.whatsNext(clock.instant(), failure)
                        else -> workout.allDone()
                    },
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LiveWorkoutState.Loading)

        fun changeWeight(grams: Int) = edit { it.copy(weightGrams = grams.coerceIn(0, MAX_WEIGHT_GRAMS)) }

        fun changeReps(reps: Int) = edit { it.copy(reps = reps.coerceIn(0, MAX_REPS)) }

        fun changeSeconds(seconds: Int) =
            edit {
                val value = seconds.coerceIn(1, MAX_SECONDS)
                if (it.timedSeconds == null) it.copy(goalSeconds = value) else it.copy(timedSeconds = value)
            }

        fun startTimer() {
            if ((state.value as? LiveWorkoutState.Logging)?.canLog != true || justChanged()) return
            changedAt = clock.instant()
            edit { it.copy(timerStartedAt = clock.millis()) }
        }

        /** Nothing is logged yet, because reaching for the phone takes a few seconds that the user may take off. */
        fun stopTimer() {
            val holding = state.value as? LiveWorkoutState.Holding ?: return
            val draft = saved.get<SetDraft>(DRAFT) ?: return
            if (justChanged()) return
            changedAt = clock.instant()
            saved[DRAFT] = draft.copy(timerStartedAt = null, timedSeconds = holding.seconds.coerceAtLeast(1))
        }

        fun discardTime() {
            if (!justChanged()) edit { it.copy(timedSeconds = null) }
        }

        /** Tapping the chosen number again takes the answer back. */
        fun changeRepsLeft(value: Int) = edit { it.copy(repsLeft = if (it.repsLeft == value) null else value) }

        /** Goes to the other exercise of a superset. */
        fun choose(id: String) {
            if (state.value !is LiveWorkoutState.Logging || justChanged()) return
            viewModelScope.launch {
                repository.live.first()?.let { saved[CHOSEN] = Chosen(id, it.loggedSets) }
            }
        }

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
                        set = exercise.toSet(draft),
                        restSeconds = workout.restAfter(exercise, draft.type),
                    )
                failure.value = Failure.SET.takeIf { result == LogResult.NotSaved }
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

        /** No more sets of this exercise. */
        fun stopExercise() {
            val logging = state.value as? LiveWorkoutState.Logging ?: return
            if (logging.canStop) change { repository.stop(logging.draft.exerciseId) }
        }

        /** More sets of an exercise that was done already. */
        fun goOn(id: String) {
            if (state.value is LiveWorkoutState.WhatsNext) change { repository.goOn(id) }
        }

        fun addExercise() {
            if (!justChanged()) eventChannel.trySend(LiveWorkoutEvent.AddExercise)
        }

        /** Throws the workout away, because nothing was done in it. The screen closes even if that fails. */
        fun leaveNothing() {
            if ((state.value as? LiveWorkoutState.Logging)?.leavesNothing != true) return
            viewModelScope.launch {
                if (!repository.finish()) eventChannel.send(LiveWorkoutEvent.Left)
            }
        }

        private fun change(write: suspend () -> Boolean) {
            if (justChanged()) return
            changedAt = clock.instant()
            viewModelScope.launch { failure.value = Failure.CHANGE.takeIf { !write() } }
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

        /** Counts up and never ends by itself. The user stops it. */
        private fun time(
            startedAt: Long,
            goalSeconds: Int,
        ): Flow<Int> =
            flow {
                var before: Int? = null
                while (true) {
                    val passed = (clock.millis() - startedAt).coerceAtLeast(0)
                    val seconds = (passed / 1_000).coerceAtMost(MAX_SECONDS.toLong()).toInt()
                    emit(seconds)
                    if (before != null && before < goalSeconds && seconds >= goalSeconds) {
                        eventChannel.send(LiveWorkoutEvent.GoalReached)
                    }
                    before = seconds
                    delay(1_000 - passed % 1_000)
                }
            }

        private fun countdown(end: Instant): Flow<Int> =
            flow {
                while (true) {
                    val left = end.toEpochMilli() - clock.millis()
                    if (left <= 0) return@flow
                    emit(secondsLeft(left))
                    delay((left - 1) % 1_000 + 1)
                }
            }

        private companion object {
            const val DRAFT = "draft"
            const val CHOSEN = "chosen"
        }
    }

/** Rounded up, so that the last second is still a second. */
internal fun secondsLeft(millis: Long) = ((millis + 999) / 1_000).toInt()

/** What could not be written, most likely because the phone is full. */
private enum class Failure { SET, CHANGE }

private data class Input(
    val workout: LiveWorkout?,
    val draft: SetDraft?,
    val chosen: Chosen?,
    val failure: Failure?,
    val library: List<Exercise>,
)

/** The exercise whose turn it is, or the other one of the same superset if the user chose that. */
private fun LiveWorkout.shown(chosen: Chosen?): LiveExercise? {
    val now = current ?: return null
    if (chosen?.loggedSets != loggedSets) return now
    return blockOf(now).firstOrNull { it.id == chosen.id && !it.isDone } ?: now
}

private fun LiveWorkout.superset(
    shown: LiveExercise,
    type: SetType,
): SupersetState? {
    val block = blockOf(shown)
    if (block.size == 1) return null
    return SupersetState(
        exercises =
            block.map {
                // Only a routine makes supersets, and it plans every set.
                val planned = it.plannedSets ?: return null
                SupersetExercise(it.id, it.name, it.workingSets, planned, it.id == shown.id)
            },
        next = nextInRound(shown)?.name?.takeIf { type == SetType.WORKING },
        restSeconds = restAfter(shown, type),
    )
}

/** False for numbers that were meant for another set. */
private fun LiveExercise.owns(draft: SetDraft) = draft.exerciseId == id && draft.position == logged.size

/** Only what this exercise is logged by. A push-up has no weight, which is not the same as a weight of zero. */
private fun LiveExercise.toSet(draft: SetDraft): LoggedSet {
    val isTimed = logType == LogType.TIME
    return LoggedSet(
        type = draft.type,
        weightGrams = draft.weightGrams.takeIf { usesWeight },
        reps = draft.reps.takeIf { !isTimed },
        repsLeft = draft.repsLeft.takeIf { !isTimed },
        seconds = draft.seconds.takeIf { isTimed },
    )
}

private fun LiveExercise.holding(
    seconds: Int,
    goalSeconds: Int,
) = LiveWorkoutState.Holding(
    exerciseName = name,
    setNumber = workingSets + 1,
    plannedSets = plannedSets,
    seconds = seconds,
    goalSeconds = goalSeconds,
    lastSeconds = lastTime.getOrNull(workingSets)?.seconds,
)

private fun LiveWorkout.logging(
    exercise: LiveExercise,
    draft: SetDraft?,
    failure: Failure?,
    library: List<Exercise>,
    barGrams: Int,
): LiveWorkoutState.Logging {
    val state = exercise.logging(draft, saveFailed = failure == Failure.SET, barGrams)
    return state.copy(
        canSwap = swapOptions(exercise, library).isNotEmpty(),
        superset = superset(exercise, state.draft.type),
        canStop = exercise.plannedSets == null && loggedSets > 0,
        leavesNothing = isQuick && loggedSets == 0,
        changeFailed = failure == Failure.CHANGE,
    )
}

private fun LiveExercise.logging(
    draft: SetDraft?,
    saveFailed: Boolean,
    barGrams: Int,
): LiveWorkoutState.Logging {
    val numbers = nextNumbers(barGrams)
    val shown =
        draft?.takeIf(::owns)
            ?: SetDraft(
                exerciseId = id,
                position = logged.size,
                type = SetType.WORKING,
                weightGrams = numbers.weightGrams,
                reps = numbers.reps,
                repsLeft = null,
                goalSeconds = numbers.seconds,
            )
    return LiveWorkoutState.Logging(
        exerciseId = exerciseId,
        exerciseName = name,
        logType = logType,
        usesBarbell = usesBarbell,
        usesWeight = usesWeight,
        perHand = perHand,
        setNumber = workingSets + 1,
        plannedSets = plannedSets,
        last = lastTime.getOrNull(workingSets),
        draft = shown,
        canLog = shown.weightGrams > 0 || !needsWeight,
        rows = rows(),
        saveFailed = saveFailed,
        canSwap = false,
        superset = null,
        hasDemo = hasDemo,
    )
}

internal fun LiveExercise.resting(
    endsAt: Instant,
    secondsLeft: Int,
    totalSeconds: Int,
    barGrams: Int,
) = LiveWorkoutState.Resting(
    endsAt = endsAt,
    secondsLeft = secondsLeft,
    totalSeconds = totalSeconds,
    nextExercise = name,
    nextWeightGrams = nextNumbers(barGrams).weightGrams.takeIf { usesWeight },
    nextSet = workingSets + 1,
    plannedSets = plannedSets,
    last = lastTime.getOrNull(workingSets),
    aimReps = repsMax,
    aimSeconds = secondsTarget,
)

private fun LiveWorkout.allDone(): LiveWorkoutState {
    val last = exercises.lastOrNull() ?: return LiveWorkoutState.NoWorkout
    return LiveWorkoutState.AllDone(last.name, last.workingSets, last.rows())
}

private fun LiveWorkout.whatsNext(
    now: Instant,
    failure: Failure?,
) = LiveWorkoutState.WhatsNext(
    sets = exercises.sumOf { it.workingSets },
    minutes = minutesBetween(startedAt, now),
    done = exercises.map { DoneExercise(it.id, it.name, it.workingSets, it.best()) },
    changeFailed = failure == Failure.CHANGE,
)

/** What was logged, in order, and then the planned sets that are left. Without a plan that is only the next one. */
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
        (number until (plannedSets ?: (number + 1))).map {
            SetRow(it + 1, SetType.WORKING, today = null, isNow = it == number, last = lastTime.getOrNull(it))
        }
    return done + left
}
