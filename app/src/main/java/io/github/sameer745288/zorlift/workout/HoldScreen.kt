package io.github.sameer745288.zorlift.workout

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.res.stringResource
import io.github.sameer745288.zorlift.DarkStatusBarIcons
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme

/** The timer of a set that is logged by time. The lime rises here, and falls during a rest. */
@Composable
fun HoldScreen(
    state: LiveWorkoutState.Holding,
    onStop: () -> Unit,
) = Column(Modifier.fillMaxSize().keepScreenOn()) {
    BackHandler(onBack = onStop)
    val reachedGoal = state.seconds >= state.goalSeconds
    // The lime needs one more second to rise behind the clock of the phone.
    if (state.seconds > state.goalSeconds) DarkStatusBarIcons()
    TimerPanel(
        title = stringResource(R.string.hold_title),
        spoken =
            if (reachedGoal) {
                stringResource(R.string.spoken_hold_goal)
            } else {
                stringResource(R.string.spoken_hold_started, spokenDuration(state.goalSeconds))
            },
        seconds = state.seconds,
        totalSeconds = state.goalSeconds,
        modifier = Modifier.weight(1f),
    )
    Column(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(start = Spacing.screenEdge, end = Spacing.screenEdge, top = Spacing.xxl, bottom = Spacing.m),
    ) {
        Text(
            text =
                state.lastSeconds?.let {
                    stringResource(
                        R.string.hold_set_last_time,
                        state.exerciseName,
                        state.setNumber,
                        state.plannedSets,
                        clock(it),
                    )
                } ?: stringResource(R.string.hold_set, state.exerciseName, state.setNumber, state.plannedSets),
            color = ZorliftTheme.colors.mut,
        )
        StrongButton(
            text = stringResource(R.string.hold_stop),
            onClick = onStop,
            large = true,
            modifier = Modifier.padding(top = Spacing.screenEdge).fillMaxWidth(),
        )
    }
}
