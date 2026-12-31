package io.github.sameer745288.zorlift.workout

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.LocalLargerNumbers
import io.github.sameer745288.zorlift.designsystem.LocalNumberScale
import io.github.sameer745288.zorlift.vibrate

private const val LARGER_NUMBERS = 1.35f

/** Milliseconds on and off, in turn. */
internal val RestOverPattern = longArrayOf(300, 150, 300, 150, 500)

/** The open workout: logging a set, resting, and the end. */
@Composable
fun LiveWorkoutScreen(
    onBack: () -> Unit,
    onDemo: (exerciseId: String) -> Unit,
    /** The place in the workout, not the exercise in the library. */
    onSwap: (id: String) -> Unit,
    onAddExercise: () -> Unit,
    onFinish: () -> Unit,
    onNoWorkout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LiveWorkoutViewModel = hiltViewModel(),
    restTimer: RestTimerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val asksForLockScreen by restTimer.asks.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LifecycleStartEffect(restTimer) {
        restTimer.look(isOnScreen = true)
        onStopOrDispose { restTimer.look(isOnScreen = false) }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                LiveWorkoutEvent.SetLogged -> haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                LiveWorkoutEvent.GoalReached -> context.vibrate(400)
                LiveWorkoutEvent.RestOver -> if (lifecycle.isOnScreen) context.vibrate(*RestOverPattern)
                LiveWorkoutEvent.AddExercise -> onAddExercise()
                LiveWorkoutEvent.Finished -> onFinish()
                LiveWorkoutEvent.Left -> onBack()
            }
        }
    }

    val scale = if (LocalLargerNumbers.current) LARGER_NUMBERS else 1f
    CompositionLocalProvider(LocalNumberScale provides scale) {
        Surface(modifier.fillMaxSize()) {
            if (asksForLockScreen) {
                LockScreenQuestion(isResting = state is LiveWorkoutState.Resting, onAnswer = restTimer::answer)
            }
            when (val current = state) {
                LiveWorkoutState.Loading -> {}

                LiveWorkoutState.NoWorkout -> {
                    LaunchedEffect(Unit) { onNoWorkout() }
                }

                is LiveWorkoutState.Logging -> {
                    BackHandler(enabled = current.leavesNothing, onBack = viewModel::leaveNothing)
                    LogSetScreen(
                        state = current,
                        onBack = if (current.leavesNothing) viewModel::leaveNothing else onBack,
                        onDemo = { onDemo(current.exerciseId) },
                        onSwap = { onSwap(current.draft.exerciseId) },
                        onChoose = viewModel::choose,
                        onSetType = viewModel::nextSetType,
                        onWeight = viewModel::changeWeight,
                        onReps = viewModel::changeReps,
                        onSeconds = viewModel::changeSeconds,
                        onRepsLeft = viewModel::changeRepsLeft,
                        onStartTimer = viewModel::startTimer,
                        onDiscardTime = viewModel::discardTime,
                        onLog = viewModel::logSet,
                        onStop = viewModel::stopExercise,
                    )
                }

                is LiveWorkoutState.Holding -> {
                    HoldScreen(current, onStop = viewModel::stopTimer)
                }

                is LiveWorkoutState.Resting -> {
                    RestScreen(
                        state = current,
                        onLess = { viewModel.changeRest(-15) },
                        onMore = { viewModel.changeRest(15) },
                        onSkip = viewModel::skipRest,
                    )
                }

                is LiveWorkoutState.WhatsNext -> {
                    WhatsNextScreen(
                        state = current,
                        onBack = onBack,
                        onExercise = viewModel::goOn,
                        onAddExercise = viewModel::addExercise,
                        onFinish = viewModel::finish,
                    )
                }

                is LiveWorkoutState.AllDone -> {
                    AllDoneScreen(current, onBack = onBack, onFinish = viewModel::finish)
                }
            }
        }
    }
}

/** Otherwise the rest timer on the lock screen says it, and not both. */
private val Lifecycle.isOnScreen get() = currentState >= Lifecycle.State.STARTED
