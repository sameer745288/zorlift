package io.github.sameer745288.zorlift.workout

import android.text.format.DateFormat
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.MoveMenuItems
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.MainButton
import io.github.sameer745288.zorlift.designsystem.OnLimeButton
import io.github.sameer745288.zorlift.designsystem.QuietButton
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.SmallCardButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftMenu
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.asButton
import io.github.sameer745288.zorlift.domain.training.LastDone
import io.github.sameer745288.zorlift.domain.training.RoutineSummary
import io.github.sameer745288.zorlift.routine.size
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

@Composable
fun WorkoutHomeScreen(
    onWorkout: () -> Unit,
    onAskAboutOpen: () -> Unit,
    onNewRoutine: () -> Unit,
    onEmptyWorkout: () -> Unit,
    onRoutine: (id: String) -> Unit,
    onExercises: () -> Unit,
    onHistory: () -> Unit,
    onPlans: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WorkoutHomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                WorkoutHomeEvent.Started -> onWorkout()
                WorkoutHomeEvent.AskAboutOpen -> onAskAboutOpen()
            }
        }
    }
    Surface(modifier.fillMaxSize()) {
        Column(
            modifier =
                Modifier
                    // Outside the scrolling part, so that nothing slides under the clock.
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                    ).verticalScroll(rememberScrollState())
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                    .padding(horizontal = Spacing.screenEdge, vertical = Spacing.xxl),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(Spacing.s),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.workout_title),
                    style = ZorliftType.title,
                    modifier = Modifier.semantics { heading() },
                )
                SmallCardButton(stringResource(R.string.workout_new_routine), onClick = onNewRoutine)
            }
            state?.let {
                Content(
                    it,
                    viewModel,
                    onWorkout,
                    onAskAboutOpen,
                    onNewRoutine,
                    onEmptyWorkout,
                    onRoutine,
                    onExercises,
                    onHistory,
                    onPlans,
                )
            }
        }
    }
}

@Composable
private fun Content(
    state: WorkoutHomeState,
    viewModel: WorkoutHomeViewModel,
    onWorkout: () -> Unit,
    onFinishEarly: () -> Unit,
    onNewRoutine: () -> Unit,
    onEmptyWorkout: () -> Unit,
    onRoutine: (String) -> Unit,
    onExercises: () -> Unit,
    onHistory: () -> Unit,
    onPlans: () -> Unit,
) = Column(Modifier.padding(top = Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
    if (state.startFailed) {
        ZorliftCard(Modifier.fillMaxWidth(), color = ZorliftTheme.colors.food) {
            Text(stringResource(R.string.workout_not_started))
        }
    }
    val next = state.upNext
    when {
        state.open != null -> {
            Hero(
                label = stringResource(R.string.workout_not_finished),
                name = state.open.name,
                text = pluralStringResource(R.plurals.sets_logged, state.open.loggedSets, state.open.loggedSets),
                button = stringResource(R.string.workout_continue),
                onClick = onWorkout,
            )
            QuietButton(stringResource(R.string.recover_finish), onFinishEarly, Modifier.fillMaxWidth())
        }

        next != null -> {
            Hero(
                label = stringResource(R.string.workout_up_next),
                name = next.name,
                text = next.size(),
                button = stringResource(R.string.workout_start),
                onClick = { viewModel.start(next.id) },
            )
        }

        else -> {
            NoRoutines(onNewRoutine)
        }
    }
    Tiles(onExercises, onHistory)
    if (state.routines.isEmpty()) {
        QuietButton(stringResource(R.string.plans_start_ready), onPlans, Modifier.fillMaxWidth())
    } else {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.workout_your_routines),
                style = ZorliftType.section,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(R.string.plans_title),
                fontWeight = FontWeight.SemiBold,
                color = ZorliftTheme.colors.hi,
                textDecoration = TextDecoration.Underline,
                modifier =
                    Modifier
                        .clickable(role = Role.Button, onClick = onPlans)
                        .heightIn(min = 48.dp)
                        .wrapContentHeight(),
            )
        }
        Surface(shape = RoundedCornerShape(Radius.cardLarge), color = ZorliftTheme.colors.card) {
            Column {
                state.routines.forEachIndexed { index, routine ->
                    if (index >
                        0
                    ) {
                        HorizontalDivider(
                            Modifier.padding(horizontal = Spacing.xl),
                            color = ZorliftTheme.colors.line,
                        )
                    }
                    RoutineRow(
                        routine = routine,
                        today = state.today,
                        onClick = { onRoutine(routine.id) },
                        onMoveUp = { viewModel.move(routine.id, by = -1) }.takeIf { index > 0 },
                        onMoveDown = { viewModel.move(routine.id, by = 1) }.takeIf { index < state.routines.lastIndex },
                    )
                }
            }
        }
    }
    if (state.open == null) {
        QuietButton(stringResource(R.string.workout_empty), onEmptyWorkout, Modifier.fillMaxWidth())
    }
}

/** The lime card with the one thing to do now. */
@Composable
private fun Hero(
    label: String,
    name: String,
    text: String,
    button: String,
    onClick: () -> Unit,
) = Surface(
    shape = RoundedCornerShape(32.dp),
    color = ZorliftTheme.colors.acc,
    contentColor = ZorliftTheme.colors.on,
    modifier = Modifier.fillMaxWidth(),
) {
    val padding = Modifier.padding(horizontal = Spacing.xxl, vertical = Spacing.screenEdge)
    // Large text leaves no room for the button next to it.
    if (LocalDensity.current.fontScale > 1.3f) {
        Column(padding, verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            HeroText(label, name, text)
            OnLimeButton(button, onClick, Modifier.fillMaxWidth())
        }
    } else {
        Row(
            modifier = padding,
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HeroText(label, name, text, Modifier.weight(1f))
            OnLimeButton(button, onClick, Modifier.widthIn(min = 100.dp))
        }
    }
}

@Composable
private fun HeroText(
    label: String,
    name: String,
    text: String,
    modifier: Modifier = Modifier,
) = Column(modifier) {
    Text(label)
    Text(name, style = ZorliftType.title)
    Text(text, modifier = Modifier.padding(top = 2.dp))
}

@Composable
private fun NoRoutines(onNewRoutine: () -> Unit) =
    ZorliftCard(Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.workout_no_routines), style = ZorliftType.card)
        Text(
            text = stringResource(R.string.workout_no_routines_text),
            color = ZorliftTheme.colors.mut,
            modifier = Modifier.padding(top = 4.dp, bottom = Spacing.l),
        )
        MainButton(stringResource(R.string.workout_new_routine), onNewRoutine, Modifier.fillMaxWidth())
    }

/** Side by side, or below each other when large text needs the width. */
@Composable
private fun Tiles(
    onExercises: () -> Unit,
    onHistory: () -> Unit,
) {
    val colors = ZorliftTheme.colors
    val exercises = @Composable { modifier: Modifier ->
        Tile(stringResource(R.string.workout_exercises), R.drawable.ic_book, colors.food, onExercises, modifier)
    }
    val history = @Composable { modifier: Modifier ->
        Tile(stringResource(R.string.history_title), R.drawable.ic_clock, colors.water, onHistory, modifier)
    }
    if (LocalDensity.current.fontScale > 1.3f) {
        exercises(Modifier.fillMaxWidth())
        history(Modifier.fillMaxWidth())
    } else {
        Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
            exercises(Modifier.weight(1f).fillMaxHeight())
            history(Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
private fun Tile(
    text: String,
    @DrawableRes icon: Int,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier,
) = Surface(
    onClick = onClick,
    shape = RoundedCornerShape(Radius.cardLarge),
    color = color,
    contentColor = ZorliftTheme.colors.ink,
    modifier = modifier.asButton(),
) {
    Column(Modifier.padding(Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.screenEdge)) {
        Icon(painterResource(icon), contentDescription = null)
        Text(text, style = ZorliftType.sub, fontWeight = FontWeight.SemiBold)
    }
}

/** Tap to edit. Hold for a menu that changes the order. */
@Composable
private fun RoutineRow(
    routine: RoutineSummary,
    today: LocalDate,
    onClick: () -> Unit,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
) = Box {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier =
            Modifier
                .combinedClickable(
                    role = Role.Button,
                    onClick = onClick,
                    onLongClickLabel = stringResource(R.string.open_menu_for, routine.name),
                    onLongClick = { menuOpen = onMoveUp != null || onMoveDown != null },
                ).padding(horizontal = Spacing.xl, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(Spacing.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(48.dp).background(ZorliftTheme.colors.surf, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_equipment_barbell), contentDescription = null, Modifier.size(24.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(routine.name, style = ZorliftType.sub, fontWeight = FontWeight.SemiBold)
            Text(lastDone(routine.lastDone, today), color = ZorliftTheme.colors.mut)
        }
        Icon(painterResource(R.drawable.ic_forward), contentDescription = null, tint = ZorliftTheme.colors.mut)
    }
    ZorliftMenu(menuOpen, onDismiss = { menuOpen = false }) {
        MoveMenuItems(onMoveUp, onMoveDown, onDone = { menuOpen = false })
    }
}

@Composable
private fun lastDone(
    last: LastDone?,
    today: LocalDate,
): String {
    val date = last?.date ?: return stringResource(R.string.last_done_never)
    val locale = LocalConfiguration.current.locales[0]
    val days = ChronoUnit.DAYS.between(date, today)
    return when {
        days == 0L -> {
            stringResource(R.string.last_done_today)
        }

        days == 1L -> {
            stringResource(R.string.last_done_yesterday)
        }

        else -> {
            val parts =
                when {
                    days in 2..6 -> "EEEE"
                    date.year == today.year -> DateFormat.getBestDateTimePattern(locale, "dMMMM")
                    else -> DateFormat.getBestDateTimePattern(locale, "dMMMMyyyy")
                }
            stringResource(R.string.last_done_on, date.format(DateTimeFormatter.ofPattern(parts, locale)))
        }
    }
}
