package io.github.sameer745288.zorlift.reminders

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.BackButton
import io.github.sameer745288.zorlift.ChooseTime
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.SwitchRow
import io.github.sameer745288.zorlift.designsystem.PageHeading
import io.github.sameer745288.zorlift.designsystem.QuietButton
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.reminders.DinnerTime
import io.github.sameer745288.zorlift.domain.reminders.MINUTES_BEFORE
import io.github.sameer745288.zorlift.domain.reminders.ReminderKind
import io.github.sameer745288.zorlift.domain.reminders.WaterTime
import io.github.sameer745288.zorlift.domain.reminders.workoutReminderTime
import java.time.LocalTime

@Composable
fun RemindersScreen(
    onBack: () -> Unit,
    onMessages: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RemindersViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LifecycleResumeEffect(viewModel) {
        viewModel.lookAgain()
        onPauseOrDispose {}
    }
    // Kept while Android asks, and turned on whatever the answer is. A no from Android is then shown on this screen.
    var waiting by rememberSaveable { mutableStateOf<ReminderKind?>(null) }
    var restTimerWaits by rememberSaveable { mutableStateOf(false) }
    val askAndroid =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            viewModel.lookAgain()
            waiting?.let { viewModel.turn(it, isOn = true) }
            waiting = null
            if (restTimerWaits) viewModel.turnRestTimer(isOn = true)
            restTimerWaits = false
        }
    val canAskAndroid = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    Surface(modifier.fillMaxSize()) {
        Column(
            Modifier
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenEdge)
                .padding(bottom = Spacing.xxl),
        ) {
            BackButton(onBack)
            PageHeading(stringResource(R.string.reminders_title))
            Text(
                text = stringResource(R.string.reminders_text),
                style = ZorliftType.sub,
                color = ZorliftTheme.colors.mut,
                modifier = Modifier.padding(top = 6.dp),
            )
            val current = state ?: return@Column
            if (current.isBlocked) Blocked(onOpenSettings = { context.openNotificationSettings() })
            if (current.saveFailed) {
                Text(stringResource(R.string.past_not_saved), Modifier.padding(top = Spacing.l))
            }
            Choices(
                state = current,
                onTurn = { kind, isOn ->
                    if (isOn && kind in current.blocked && canAskAndroid) {
                        waiting = kind
                        askAndroid.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        viewModel.turn(kind, isOn)
                    }
                },
                onTurnRestTimer = { isOn ->
                    if (isOn && current.isRestTimerBlocked && canAskAndroid) {
                        restTimerWaits = true
                        askAndroid.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        viewModel.turnRestTimer(isOn)
                    }
                },
                onWorkoutTime = viewModel::changeWorkoutTime,
                onHideNumbers = viewModel::hideNumbers,
            )
            QuietButton(
                text = stringResource(R.string.reminders_messages),
                onClick = onMessages,
                modifier = Modifier.fillMaxWidth().padding(top = Spacing.xl),
            )
            Text(
                text = stringResource(R.string.reminders_about),
                color = ZorliftTheme.colors.mut,
                modifier = Modifier.padding(top = Spacing.l),
            )
        }
    }
}

@Composable
private fun Choices(
    state: RemindersState,
    onTurn: (ReminderKind, Boolean) -> Unit,
    onTurnRestTimer: (Boolean) -> Unit,
    onWorkoutTime: (LocalTime) -> Unit,
    onHideNumbers: (Boolean) -> Unit,
) {
    Group(stringResource(R.string.reminders_training)) {
        KindRow(
            kind = ReminderKind.WORKOUT,
            title = stringResource(R.string.reminders_workout),
            text = workoutText(state),
            state = state,
            onTurn = onTurn,
        )
        HorizontalDivider(Modifier.padding(horizontal = Spacing.xl), color = ZorliftTheme.colors.line)
        WorkoutTimeRow(state.choices.workoutTime, onWorkoutTime)
        HorizontalDivider(Modifier.padding(horizontal = Spacing.xl), color = ZorliftTheme.colors.line)
        SwitchRow(
            title = stringResource(R.string.reminders_rest),
            text = stringResource(R.string.reminders_rest_text),
            isOn = state.showsRestTimer,
            onChange = onTurnRestTimer,
            isEnabled = !state.showsRestTimer || !state.isRestTimerBlocked,
        )
        HorizontalDivider(Modifier.padding(horizontal = Spacing.xl), color = ZorliftTheme.colors.line)
        KindRow(
            kind = ReminderKind.LOOK_BACK,
            title = stringResource(R.string.reminders_look_back),
            text = stringResource(R.string.reminders_look_back_text),
            state = state,
            onTurn = onTurn,
        )
    }
    Group(stringResource(R.string.reminders_food)) {
        KindRow(
            kind = ReminderKind.SOAK,
            title = stringResource(R.string.reminders_soak),
            text = stringResource(R.string.reminders_soak_text),
            state = state,
            onTurn = onTurn,
        )
        HorizontalDivider(Modifier.padding(horizontal = Spacing.xl), color = ZorliftTheme.colors.line)
        KindRow(
            kind = ReminderKind.DINNER,
            title = stringResource(R.string.reminders_dinner),
            text = stringResource(R.string.reminders_around, DinnerTime.text(LocalContext.current)),
            state = state,
            onTurn = onTurn,
        )
        HorizontalDivider(Modifier.padding(horizontal = Spacing.xl), color = ZorliftTheme.colors.line)
        KindRow(
            kind = ReminderKind.WATER,
            title = stringResource(R.string.reminders_water),
            text =
                if (state.hasWaterGoal) {
                    stringResource(R.string.reminders_water_text, WaterTime.text(LocalContext.current))
                } else {
                    stringResource(R.string.reminders_no_water_goal)
                },
            state = state,
            onTurn = onTurn,
        )
    }
    Group(stringResource(R.string.reminders_body)) {
        KindRow(
            kind = ReminderKind.WEIGH_IN,
            title = stringResource(R.string.reminders_weigh_in),
            text = stringResource(R.string.reminders_weigh_in_text),
            state = state,
            onTurn = onTurn,
        )
        HorizontalDivider(Modifier.padding(horizontal = Spacing.xl), color = ZorliftTheme.colors.line)
        KindRow(
            kind = ReminderKind.BACKUP,
            title = stringResource(R.string.reminders_backup),
            text = stringResource(R.string.reminders_backup_text),
            state = state,
            onTurn = onTurn,
        )
    }
    Group(stringResource(R.string.reminders_privacy)) {
        SwitchRow(
            title = stringResource(R.string.reminders_hide_numbers),
            text = stringResource(R.string.reminders_hide_numbers_text),
            isOn = state.choices.hidesNumbers,
            onChange = onHideNumbers,
        )
    }
}

@Composable
private fun workoutText(state: RemindersState): String {
    val workoutTime = state.choices.workoutTime
    return when {
        !state.hasPlan -> {
            stringResource(R.string.reminders_no_plan)
        }

        workoutReminderTime(workoutTime) != null -> {
            val time = workoutTime.text(LocalContext.current)
            stringResource(R.string.reminders_workout_text, MINUTES_BEFORE.toInt(), time)
        }

        // The quiet hours go from evening to morning.
        workoutTime.minusMinutes(MINUTES_BEFORE) < LocalTime.NOON -> {
            stringResource(R.string.reminders_too_early)
        }

        else -> {
            stringResource(R.string.reminders_too_late)
        }
    }
}

@Composable
private fun WorkoutTimeRow(
    time: LocalTime,
    onTime: (LocalTime) -> Unit,
) {
    var isChoosing by rememberSaveable { mutableStateOf(false) }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) { isChoosing = true }
                .padding(horizontal = Spacing.xl, vertical = Spacing.s),
        horizontalArrangement = Arrangement.spacedBy(Spacing.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.reminders_workout_time),
                style = ZorliftType.sub,
                fontWeight = FontWeight.SemiBold,
            )
            Text(time.text(LocalContext.current), color = ZorliftTheme.colors.mut)
        }
        Text(stringResource(R.string.reminders_change), color = ZorliftTheme.colors.mut)
    }
    if (isChoosing) {
        ChooseTime(
            title = stringResource(R.string.reminders_workout_time_question),
            time = time,
            onTime = onTime,
            onClose = { isChoosing = false },
        )
    }
}

@Composable
private fun KindRow(
    kind: ReminderKind,
    title: String,
    text: String,
    state: RemindersState,
    onTurn: (ReminderKind, Boolean) -> Unit,
) {
    val isOn = kind in state.choices.on
    SwitchRow(
        title = title,
        text = text,
        isOn = isOn,
        onChange = { onTurn(kind, it) },
        isEnabled = !isOn || kind !in state.blocked,
    )
}

@Composable
private fun Group(
    title: String,
    rows: @Composable ColumnScope.() -> Unit,
) {
    Text(
        text = title,
        style = ZorliftType.section,
        modifier = Modifier.padding(top = Spacing.xl, bottom = Spacing.s).semantics { heading() },
    )
    Surface(
        shape = RoundedCornerShape(Radius.cardLarge),
        color = ZorliftTheme.colors.card,
        modifier = Modifier.fillMaxWidth(),
    ) { Column(Modifier.padding(vertical = 4.dp), content = rows) }
}

@Composable
private fun Blocked(onOpenSettings: () -> Unit) =
    Surface(
        shape = RoundedCornerShape(Radius.cardLarge),
        color = ZorliftTheme.colors.food,
        contentColor = ZorliftTheme.colors.ink,
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.l),
    ) {
        Column(Modifier.padding(horizontal = Spacing.screenEdge, vertical = Spacing.xl)) {
            Text(
                text = stringResource(R.string.reminders_blocked),
                style = ZorliftType.card,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(R.string.reminders_blocked_text),
                modifier = Modifier.padding(top = 6.dp, bottom = Spacing.l),
            )
            StrongButton(stringResource(R.string.reminders_open_settings), onOpenSettings)
        }
    }

private fun Context.openNotificationSettings() =
    startActivity(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
    )
