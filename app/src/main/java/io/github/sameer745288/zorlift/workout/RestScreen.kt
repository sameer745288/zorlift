package io.github.sameer745288.zorlift.workout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.QuietButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.isTight
import io.github.sameer745288.zorlift.designsystem.spoken
import io.github.sameer745288.zorlift.weightText

@Composable
fun RestScreen(
    state: LiveWorkoutState.Resting,
    onLess: () -> Unit,
    onMore: () -> Unit,
    onSkip: () -> Unit,
) {
    // Speaks at the start, after a change and ten seconds before the end, not every second.
    val startedWith = rememberSaveable { state.secondsLeft }
    val left = rememberSaveable(state.endsAt) { state.secondsLeft }
    val spoken =
        when {
            state.secondsLeft <= 10 -> stringResource(R.string.spoken_rest_ten)
            left == startedWith -> stringResource(R.string.spoken_rest_started, spokenDuration(left))
            else -> stringResource(R.string.spoken_rest_left, spokenDuration(left))
        }
    Column(Modifier.fillMaxSize()) {
        TimerPanel(
            title = stringResource(R.string.rest_title),
            spoken = spoken,
            seconds = state.secondsLeft,
            spokenSeconds = spokenTimeLeft(state.secondsLeft),
            totalSeconds = state.totalSeconds,
            modifier = Modifier.weight(1f),
        )
        Next(state, onLess, onMore, onSkip)
    }
}

@Composable
private fun Next(
    state: LiveWorkoutState.Resting,
    onLess: () -> Unit,
    onMore: () -> Unit,
    onSkip: () -> Unit,
) = Column(
    Modifier
        .fillMaxWidth()
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
        .padding(start = Spacing.screenEdge, end = Spacing.screenEdge, top = Spacing.xxl, bottom = Spacing.m),
) {
    Text(
        text =
            state.plannedSets?.let { stringResource(R.string.rest_next, state.nextSet, it) }
                ?: stringResource(R.string.rest_next_set, state.nextSet),
        color = ZorliftTheme.colors.mut,
    )
    Text(
        text =
            state.nextWeightGrams?.let {
                stringResource(R.string.rest_exercise, state.nextExercise, weightText(it))
            } ?: state.nextExercise,
        style = ZorliftType.heading,
        modifier = Modifier.padding(vertical = 4.dp),
    )
    advice(state) { clock(it) }?.let { Text(it, Modifier.spoken(advice(state) { spokenDuration(it) })) }
    val skip = stringResource(R.string.rest_skip)
    // Three buttons side by side have no room for large text.
    val largeText = isTight()
    Row(
        modifier = Modifier.padding(top = Spacing.screenEdge),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        QuietButton(
            text = stringResource(R.string.rest_less),
            onClick = onLess,
            modifier = Modifier.weight(1f),
            large = true,
            spoken = stringResource(R.string.spoken_rest_less),
        )
        QuietButton(
            text = stringResource(R.string.rest_more),
            onClick = onMore,
            modifier = Modifier.weight(1f),
            large = true,
            spoken = stringResource(R.string.spoken_rest_more),
        )
        if (!largeText) StrongButton(skip, onSkip, Modifier.weight(2.2f), large = true)
    }
    if (largeText) {
        StrongButton(skip, onSkip, Modifier.padding(top = Spacing.s).fillMaxWidth(), large = true)
    }
}

@Composable
private fun advice(
    state: LiveWorkoutState.Resting,
    time: @Composable (seconds: Int) -> String,
): String? {
    val last = state.last?.run { seconds?.let { time(it) } ?: reps?.toString() }
    val aim = if (state.isPastAim) null else state.aimSeconds?.let { time(it) } ?: state.aimReps?.toString()
    val isTimed = state.aimSeconds != null
    return when {
        last != null && aim != null -> {
            stringResource(if (isTimed) R.string.rest_last_time_aim_timed else R.string.rest_last_time_aim, last, aim)
        }

        last != null -> {
            stringResource(if (isTimed) R.string.rest_last_time_timed else R.string.rest_last_time, last)
        }

        aim != null -> {
            stringResource(R.string.rest_aim, aim)
        }

        else -> {
            null
        }
    }
}
