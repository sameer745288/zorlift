package io.github.sameer745288.zorlift.planner

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.MainButton
import io.github.sameer745288.zorlift.designsystem.QuestionSheet
import io.github.sameer745288.zorlift.designsystem.QuietButton
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.training.RoutineSummary
import io.github.sameer745288.zorlift.exercise.ChoiceRing
import io.github.sameer745288.zorlift.routine.EditorPage
import io.github.sameer745288.zorlift.routine.Question
import io.github.sameer745288.zorlift.routine.size
import java.time.DayOfWeek
import java.time.format.TextStyle

/** Gives each day of the week a routine or a rest. */
@Composable
fun EditPlanScreen(
    onClose: () -> Unit,
    onNewRoutine: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EditPlanViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val planName = stringResource(R.string.plan_title)
    var asksToLeave by rememberSaveable { mutableStateOf(false) }
    Surface(modifier.fillMaxSize()) {
        val current = state ?: return@Surface
        LaunchedEffect(current.isDone) { if (current.isDone) onClose() }
        val leave = { if (current.isChanged) asksToLeave = true else onClose() }
        BackHandler(enabled = current.isChanged, onBack = leave)
        EditorPage(
            onBack = leave,
            action = {},
            button = {
                if (current.saveFailed) {
                    ZorliftCard(
                        color = ZorliftTheme.colors.food,
                        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Assertive },
                    ) { Text(stringResource(R.string.plan_not_saved)) }
                }
                MainButton(
                    text = stringResource(if (current.canSave) R.string.plan_save else R.string.plan_needs_workout),
                    onClick = { viewModel.save(planName) },
                    enabled = current.canSave,
                    large = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
        ) {
            Text(planName, style = ZorliftType.title, modifier = Modifier.semantics { heading() })
            Text(
                text = stringResource(R.string.plan_text),
                style = ZorliftType.sub,
                color = ZorliftTheme.colors.mut,
                modifier = Modifier.padding(top = Spacing.xs, bottom = Spacing.l),
            )
            Days(current.days, onDay = viewModel::ask)
        }
        current.choosing?.let { day ->
            ChooseRoutine(
                day = day,
                chosen = current.days[day]?.id,
                routines = current.routines,
                onDismiss = { viewModel.ask(null) },
                onChoose = viewModel::choose,
                onNewRoutine = {
                    viewModel.waitForNewRoutine()
                    onNewRoutine()
                },
            )
        }
        if (asksToLeave) {
            Question(
                title =
                    stringResource(
                        if (current.canSave) R.string.routine_leave_title else R.string.routine_leave_unfinished,
                    ),
                confirm = stringResource(if (current.canSave) R.string.plan_save else R.string.routine_keep_editing),
                onConfirm = { if (current.canSave) viewModel.save(planName) },
                other = stringResource(R.string.routine_leave),
                onOther = onClose,
                onDismiss = { asksToLeave = false },
            )
        }
    }
}

@Composable
private fun Days(
    days: Map<DayOfWeek, RoutineSummary?>,
    onDay: (DayOfWeek) -> Unit,
) = Surface(shape = RoundedCornerShape(Radius.cardLarge), color = ZorliftTheme.colors.card) {
    val colors = ZorliftTheme.colors
    val locale = LocalConfiguration.current.locales[0]
    // Wide enough for every short name, so that the routines start in one line.
    val nameWidth = 52.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
    Column(Modifier.padding(vertical = 4.dp)) {
        days.entries.forEachIndexed { index, (day, routine) ->
            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = Spacing.xl), color = colors.line)
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable { onDay(day) }
                        .heightIn(min = 53.dp)
                        .padding(horizontal = Spacing.xl, vertical = Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = day.getDisplayName(TextStyle.SHORT, locale),
                    color = colors.mut,
                    modifier = Modifier.widthIn(min = nameWidth),
                )
                Text(
                    text = routine?.name ?: stringResource(R.string.planner_rest),
                    style = ZorliftType.sub,
                    fontWeight = if (routine == null) FontWeight.Normal else FontWeight.SemiBold,
                    color = if (routine == null) colors.mut else colors.ink,
                    modifier = Modifier.weight(1f),
                )
                Icon(painterResource(R.drawable.ic_forward), contentDescription = null, tint = colors.mut)
            }
        }
    }
}

@Composable
private fun ChooseRoutine(
    day: DayOfWeek,
    chosen: String?,
    routines: List<RoutineSummary>,
    onDismiss: () -> Unit,
    onChoose: (routineId: String?) -> Unit,
    onNewRoutine: () -> Unit,
) = QuestionSheet(
    title = day.getDisplayName(TextStyle.FULL, LocalConfiguration.current.locales[0]),
    text = null,
    onDismiss = onDismiss,
    hasHandle = true,
) {
    Surface(shape = RoundedCornerShape(Radius.cardLarge), color = ZorliftTheme.colors.card) {
        Column(Modifier.selectableGroup().padding(vertical = 4.dp)) {
            routines.forEach { routine ->
                Choice(routine.name, routine.size(), isChosen = routine.id == chosen) { onChoose(routine.id) }
                HorizontalDivider(Modifier.padding(horizontal = Spacing.xl), color = ZorliftTheme.colors.line)
            }
            Choice(
                name = stringResource(R.string.planner_rest),
                text = stringResource(R.string.plan_rest_text),
                isChosen = chosen == null,
                onClick = { onChoose(null) },
            )
        }
    }
    QuietButton(stringResource(R.string.workout_new_routine), onNewRoutine, Modifier.fillMaxWidth())
}

@Composable
private fun Choice(
    name: String,
    text: String,
    isChosen: Boolean,
    onClick: () -> Unit,
) = Row(
    modifier =
        Modifier
            .fillMaxWidth()
            .selectable(isChosen, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = Spacing.xl, vertical = Spacing.s),
    horizontalArrangement = Arrangement.spacedBy(Spacing.l),
    verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f)) {
        Text(name, style = ZorliftType.sub, fontWeight = FontWeight.SemiBold)
        Text(text, color = ZorliftTheme.colors.mut)
    }
    ChoiceRing(isChosen)
}
