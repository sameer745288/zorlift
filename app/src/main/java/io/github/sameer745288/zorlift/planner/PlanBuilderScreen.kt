package io.github.sameer745288.zorlift.planner

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.BackButton
import io.github.sameer745288.zorlift.NameField
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.PageName
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.SmallStrongButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftChip
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.isTight
import io.github.sameer745288.zorlift.designsystem.spoken
import io.github.sameer745288.zorlift.domain.planning.ENOUGH_WEEKLY_SETS
import io.github.sameer745288.zorlift.domain.planning.WeekCheck
import io.github.sameer745288.zorlift.domain.training.MuscleGroup
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.estimatedMinutes
import io.github.sameer745288.zorlift.exercise.label
import io.github.sameer745288.zorlift.history.currentLocale
import io.github.sameer745288.zorlift.routine.Question
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.format.TextStyle

/** Makes or changes a plan: first the days, then a look at the whole week before it starts. */
@Composable
fun PlanBuilderScreen(
    /** Null makes a new plan, which can start as a copy of a ready one. */
    planId: String?,
    readyPlanId: String?,
    onClose: () -> Unit,
    onStarted: () -> Unit,
    onNewRoutine: () -> Unit,
    onAddExercises: (routineId: String) -> Unit,
    onTargets: (routineId: String, id: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PlanBuilderViewModel =
        hiltViewModel<PlanBuilderViewModel, PlanBuilderViewModel.Factory>(
            creationCallback = { it.create(planId, readyPlanId) },
        ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var asksToLeave by rememberSaveable { mutableStateOf(false) }
    val close = {
        viewModel.discardCopies()
        onClose()
    }
    Surface(modifier.fillMaxSize()) {
        val current = state ?: return@Surface
        LaunchedEffect(current.isDone) {
            if (current.isDone) {
                if (current.isNew) onStarted() else onClose()
            }
        }
        if (current.isReviewing) {
            BackHandler { viewModel.review(false) }
            PlanReview(current, viewModel)
        } else {
            val leave = { if (current.isChanged) asksToLeave = true else close() }
            BackHandler(enabled = current.isChanged || readyPlanId != null, onBack = leave)
            val scope = rememberCoroutineScope()
            Builder(
                state = current,
                viewModel = viewModel,
                onBack = leave,
                onNewRoutine = onNewRoutine,
                onAddExercises = { scope.launch { if (viewModel.saveCopy(it)) onAddExercises(it) } },
                onTargets = { routine, id -> scope.launch { if (viewModel.saveCopy(routine)) onTargets(routine, id) } },
            )
        }
        if (asksToLeave) {
            Question(
                title = stringResource(R.string.routine_leave_unfinished),
                confirm = stringResource(R.string.routine_keep_editing),
                onConfirm = {},
                other = stringResource(R.string.routine_leave),
                onOther = close,
                onDismiss = { asksToLeave = false },
            )
        }
    }
}

@Composable
internal fun NotSaved(modifier: Modifier = Modifier) =
    ZorliftCard(
        color = ZorliftTheme.colors.food,
        modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Assertive },
    ) { Text(stringResource(R.string.plan_not_saved)) }

/** The page below the back button, which scrolls as a whole. */
@Composable
internal fun PlanPage(
    onBack: () -> Unit,
    action: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) = Column(
    Modifier
        .fillMaxSize()
        .safeDrawingPadding()
        .imePadding()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = Spacing.screenEdge)
        .padding(bottom = Spacing.xxl),
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BackButton(onBack)
        action()
    }
    content()
}

@Composable
private fun Builder(
    state: PlanBuilderState,
    viewModel: PlanBuilderViewModel,
    onBack: () -> Unit,
    onNewRoutine: () -> Unit,
    onAddExercises: (routineId: String) -> Unit,
    onTargets: (routineId: String, id: String) -> Unit,
) = PlanPage(
    onBack = onBack,
    action = { SmallStrongButton(stringResource(R.string.builder_review), onClick = { viewModel.review(true) }) },
) {
    PageName(stringResource(if (state.isNew) R.string.equipment_build_plan else R.string.planner_edit))
    if (state.saveFailed) NotSaved()
    NameField(
        label = stringResource(R.string.builder_name),
        name = state.name,
        onName = viewModel::rename,
        startsTyping = false,
        placeholder = stringResource(R.string.builder_name_empty),
    )
    DayCircles(state.days, Modifier.padding(top = Spacing.l), selected = state.day, onDay = viewModel::open)
    DayCard(
        state = state,
        onChoose = viewModel::choose,
        onNewRoutine = {
            viewModel.waitForNewRoutine()
            onNewRoutine()
        },
        onAddExercises = onAddExercises,
        onTargets = onTargets,
    )
    WeeklySets(state.check)
}

@Composable
private fun DayCard(
    state: PlanBuilderState,
    onChoose: (routineId: String?) -> Unit,
    onNewRoutine: () -> Unit,
    onAddExercises: (routineId: String) -> Unit,
    onTargets: (routineId: String, id: String) -> Unit,
) = Surface(
    shape = RoundedCornerShape(Radius.cardLarge),
    color = ZorliftTheme.colors.card,
    modifier = Modifier.fillMaxWidth().padding(top = Spacing.l),
) {
    val routine = state.days[state.day]
    Column(Modifier.padding(horizontal = Spacing.xl).padding(top = Spacing.l, bottom = Spacing.xs)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = state.day.getDisplayName(TextStyle.FULL, currentLocale()),
                style = ZorliftType.card,
                modifier = Modifier.semantics { heading() },
            )
            if (routine != null) {
                val sets = pluralStringResource(R.plurals.sets, routine.sets, routine.sets)
                Text(
                    text = stringResource(R.string.builder_day_size, sets, estimatedMinutes(routine.sets)),
                    color = ZorliftTheme.colors.mut,
                )
            }
        }
        FlowRow(
            modifier = Modifier.padding(top = Spacing.xs).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val fill = ZorliftTheme.colors.surf
            state.routines.forEach {
                ZorliftChip(it.name, selected = it.id == routine?.id, onClick = { onChoose(it.id) }, fill = fill)
            }
            ZorliftChip(
                text = stringResource(R.string.planner_rest),
                selected = routine == null,
                onClick = { onChoose(null) },
                fill = fill,
            )
        }
        if (routine == null) {
            Rest(hasRoutines = state.routines.isNotEmpty())
        } else {
            Exercises(routine, onTargets = { onTargets(routine.id, it) })
            AddRow(stringResource(R.string.builder_add_exercises), onClick = { onAddExercises(routine.id) })
            SharedWith(routine, days = state.days.filterValues { it?.id == routine.id }.keys - state.day)
        }
        if (routine == null) AddRow(stringResource(R.string.workout_new_routine), onNewRoutine)
    }
}

@Composable
private fun Rest(hasRoutines: Boolean) =
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.builder_rest), style = ZorliftType.section)
        Text(
            text = stringResource(if (hasRoutines) R.string.builder_rest_text else R.string.builder_no_routines),
            color = ZorliftTheme.colors.mut,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp),
        )
    }

@Composable
private fun Exercises(
    routine: Routine,
    onTargets: (id: String) -> Unit,
) = Column(Modifier.padding(top = Spacing.xs)) {
    routine.exercises.forEach { exercise ->
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { onTargets(exercise.id) }
                    .heightIn(min = 48.dp)
                    .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = exercise.name,
                style = ZorliftType.sub,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = pluralStringResource(R.plurals.sets, exercise.targets.sets, exercise.targets.sets),
                color = ZorliftTheme.colors.mut,
            )
        }
        HorizontalDivider(color = ZorliftTheme.colors.line)
    }
}

@Composable
private fun AddRow(
    text: String,
    onClick: () -> Unit,
) = Row(
    modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 50.dp),
    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    verticalAlignment = Alignment.CenterVertically,
) {
    val color = ZorliftTheme.colors.hi
    Icon(painterResource(R.drawable.ic_plus), contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
    Text(text, style = ZorliftType.sub, fontWeight = FontWeight.SemiBold, color = color)
}

/** A routine is one thing, on however many days it is used. */
@Composable
private fun SharedWith(
    routine: Routine,
    days: Set<DayOfWeek>,
) {
    if (days.isEmpty()) return
    Text(
        text = stringResource(R.string.builder_shared, routine.name, days.names()),
        color = ZorliftTheme.colors.mut,
        modifier = Modifier.padding(bottom = Spacing.s),
    )
}

@Composable
private fun WeeklySets(check: WeekCheck) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.xl),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.builder_weekly_sets),
            style = ZorliftType.section,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = pluralStringResource(R.plurals.builder_training_days, check.trainingDays, check.trainingDays),
            color = ZorliftTheme.colors.mut,
        )
    }
    // An empty week is not low. It is only not filled in yet.
    val low = if (check.trainingDays == 0) emptyList() else check.low
    BoxWithConstraints(Modifier.padding(top = Spacing.s)) {
        val inOneRow =
            when {
                isTight() -> 2
                maxWidth < 350.dp * LocalDensity.current.fontScale -> 3
                else -> check.weeklySets.size
            }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            check.weeklySets.entries.chunked(inOneRow).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    row.forEach { (group, sets) -> SetsTile(group, sets, isLow = group in low, Modifier.weight(1f)) }
                    repeat(inOneRow - row.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
    }
    if (low.isNotEmpty()) {
        Text(
            text = pluralStringResource(R.plurals.builder_low, low.wordCount, low.names(), ENOUGH_WEEKLY_SETS),
            modifier = Modifier.padding(top = Spacing.m),
        )
    }
}

@Composable
private fun SetsTile(
    group: MuscleGroup,
    sets: Int,
    isLow: Boolean,
    modifier: Modifier,
) = Column(
    modifier =
        modifier
            .spoken(stringResource(group.label) + ", " + pluralStringResource(R.plurals.sets, sets, sets))
            .background(
                if (isLow) ZorliftTheme.colors.food else ZorliftTheme.colors.card,
                RoundedCornerShape(22.dp),
            ).padding(horizontal = 2.dp, vertical = Spacing.m),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(2.dp),
) {
    Text(sets.toString(), style = ZorliftType.heading)
    Text(stringResource(group.label), style = ZorliftType.label, fontWeight = FontWeight.Normal, maxLines = 1)
}
