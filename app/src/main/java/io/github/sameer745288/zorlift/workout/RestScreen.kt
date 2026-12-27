package io.github.sameer745288.zorlift.workout

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.QuietButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.formatKilograms

@Composable
fun RestScreen(
    state: LiveWorkoutState.Resting,
    onLess: () -> Unit,
    onMore: () -> Unit,
    onSkip: () -> Unit,
) {
    // Speaks at the start and ten seconds before the end, not every second.
    val spoken =
        if (state.secondsLeft <= 10) {
            stringResource(R.string.spoken_rest_ten)
        } else {
            stringResource(R.string.spoken_rest_started, clock(state.totalSeconds))
        }
    Column(Modifier.fillMaxSize()) {
        TimerPanel(
            title = stringResource(R.string.rest_title),
            spoken = spoken,
            seconds = state.secondsLeft,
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
        text = stringResource(R.string.rest_next, state.nextSet, state.plannedSets),
        color = ZorliftTheme.colors.mut,
    )
    Text(
        text =
            state.nextWeightGrams?.let {
                stringResource(R.string.rest_exercise, state.nextExercise, formatKilograms(it))
            } ?: state.nextExercise,
        style = ZorliftType.heading,
        modifier = Modifier.padding(vertical = 4.dp),
    )
    advice(state)?.let { Text(it) }
    val skip = stringResource(R.string.rest_skip)
    // Three buttons side by side have no room for large text.
    val largeText = LocalDensity.current.fontScale > 1.3f
    Row(
        modifier = Modifier.padding(top = Spacing.screenEdge),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        QuietButton(stringResource(R.string.rest_less), onLess, Modifier.weight(1f), large = true)
        QuietButton(stringResource(R.string.rest_more), onMore, Modifier.weight(1f), large = true)
        if (!largeText) StrongButton(skip, onSkip, Modifier.weight(2.2f), large = true)
    }
    if (largeText) {
        StrongButton(skip, onSkip, Modifier.padding(top = Spacing.s).fillMaxWidth(), large = true)
    }
}

@Composable
private fun advice(state: LiveWorkoutState.Resting): String? {
    val last = state.last?.run { seconds?.let(::clock) ?: reps?.toString() }
    val aim = state.aimSeconds?.let(::clock) ?: state.aimReps?.toString()
    val isTimed = state.aimSeconds != null
    return when {
        last != null && aim != null -> {
            stringResource(if (isTimed) R.string.rest_last_time_aim_timed else R.string.rest_last_time_aim, last, aim)
        }

        last != null -> {
            stringResource(R.string.rest_last_time, last)
        }

        aim != null -> {
            stringResource(R.string.rest_aim, aim)
        }

        else -> {
            null
        }
    }
}
