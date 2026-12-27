package io.github.sameer745288.zorlift.workout

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** The open workout: logging a set, resting, and the end. */
@Composable
fun LiveWorkoutScreen(
    onBack: () -> Unit,
    onDemo: (exerciseId: String) -> Unit,
    onFinish: () -> Unit,
    onNoWorkout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LiveWorkoutViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                LiveWorkoutEvent.SetLogged -> haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                LiveWorkoutEvent.RestOver -> context.vibrateRestOver()
                LiveWorkoutEvent.Finished -> onFinish()
            }
        }
    }

    Surface(modifier.fillMaxSize()) {
        when (val current = state) {
            LiveWorkoutState.Loading -> {}

            LiveWorkoutState.NoWorkout -> {
                LaunchedEffect(Unit) { onNoWorkout() }
            }

            is LiveWorkoutState.Logging -> {
                LogSetScreen(
                    state = current,
                    onBack = onBack,
                    onDemo = { onDemo(current.exerciseId) },
                    onSetType = viewModel::nextSetType,
                    onWeight = viewModel::changeWeight,
                    onReps = viewModel::changeReps,
                    onRepsLeft = viewModel::changeRepsLeft,
                    onLog = viewModel::logSet,
                )
            }

            is LiveWorkoutState.Resting -> {
                RestScreen(
                    state = current,
                    onLess = { viewModel.changeRest(-15) },
                    onMore = { viewModel.changeRest(15) },
                    onSkip = viewModel::skipRest,
                )
            }

            is LiveWorkoutState.AllDone -> {
                AllDoneScreen(current, onBack = onBack, onFinish = viewModel::finish)
            }
        }
    }
}

private fun Context.vibrateRestOver() {
    val pattern = longArrayOf(0, 300, 150, 300, 150, 500)
    getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createWaveform(pattern, -1))
}
