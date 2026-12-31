package io.github.sameer745288.zorlift.exercise

import android.animation.ValueAnimator
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.BackButton
import io.github.sameer745288.zorlift.LinkRow
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.Figure
import io.github.sameer745288.zorlift.designsystem.FigureCanvas
import io.github.sameer745288.zorlift.designsystem.MainButton
import io.github.sameer745288.zorlift.designsystem.MovingFigure
import io.github.sameer745288.zorlift.designsystem.PageHeading
import io.github.sameer745288.zorlift.designsystem.PlainButton
import io.github.sameer745288.zorlift.designsystem.QuestionSheet
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Sizes
import io.github.sameer745288.zorlift.designsystem.SmallCardButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftChip
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.isTight

@Composable
fun ExerciseScreen(
    exerciseId: String,
    onBack: () -> Unit,
    onProgress: () -> Unit,
    /** Null where the user is busy with a routine already. A routine without an id is a new one. */
    onAddToRoutine: ((routineId: String?) -> Unit)?,
    /** Only for an exercise the user made. */
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ExerciseViewModel =
        hiltViewModel<ExerciseViewModel, ExerciseViewModel.Factory>(
            creationCallback = { it.create(exerciseId) },
        ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var choosesRoutine by rememberSaveable { mutableStateOf(false) }
    Surface(modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding()) {
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.screenEdge)
                    .padding(bottom = Spacing.xxl),
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    BackButton(onBack)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        if (state?.hasHistory == true) {
                            SmallCardButton(stringResource(R.string.demo_progress), onClick = onProgress)
                        }
                        if (state?.exercise?.isOwn == true) {
                            SmallCardButton(stringResource(R.string.demo_edit), onClick = onEdit)
                        }
                    }
                }
                state?.let { ExerciseContent(it) }
            }
            val current = state
            if (onAddToRoutine != null && current != null) {
                MainButton(
                    text = stringResource(R.string.demo_add),
                    onClick = { if (current.routines.isEmpty()) onAddToRoutine(null) else choosesRoutine = true },
                    large = true,
                    modifier =
                        Modifier.fillMaxWidth().padding(horizontal = Spacing.screenEdge, vertical = Spacing.m),
                )
                if (choosesRoutine) {
                    RoutineChoices(
                        exercise = current.exercise.name,
                        routines = current.routines,
                        onDismiss = { choosesRoutine = false },
                        onChoose = {
                            choosesRoutine = false
                            onAddToRoutine(it)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun RoutineChoices(
    exercise: String,
    routines: List<RoutineChoice>,
    onDismiss: () -> Unit,
    onChoose: (routineId: String?) -> Unit,
) = QuestionSheet(
    title = stringResource(R.string.demo_add_title),
    text = stringResource(R.string.demo_add_text, exercise),
    onDismiss = onDismiss,
) {
    Surface(
        shape = RoundedCornerShape(Radius.cardLarge),
        color = ZorliftTheme.colors.card,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(vertical = 6.dp)) {
            routines.forEachIndexed { index, routine ->
                if (index > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = Spacing.xl),
                        color = ZorliftTheme.colors.line,
                    )
                }
                LinkRow(
                    icon = null,
                    title = routine.name,
                    text =
                        if (routine.hasExercise) {
                            stringResource(R.string.demo_add_already, exercise)
                        } else {
                            pluralStringResource(R.plurals.library_count, routine.exercises, routine.exercises)
                        },
                    onClick = if (routine.hasExercise) null else ({ onChoose(routine.id) }),
                )
            }
        }
    }
    PlainButton(stringResource(R.string.demo_add_new), { onChoose(null) }, Modifier.fillMaxWidth())
}

@Composable
private fun ExerciseContent(state: ExerciseState) {
    val exercise = state.exercise
    val colors = ZorliftTheme.colors
    PageHeading(exercise.name)
    Row(
        modifier = Modifier.padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(14.dp).background(colors.workingMuscle, CircleShape))
        Text(
            text = stringResource(R.string.demo_works, exercise.muscleNames().replaceFirstChar(Char::lowercase)),
            style = ZorliftType.sub,
            fontWeight = FontWeight.SemiBold,
        )
    }
    exercise.needs?.let { Text(it, color = colors.mut, modifier = Modifier.padding(top = 4.dp)) }
    state.figure?.let { Demo(it) }
    if (exercise.steps.isNotEmpty()) Steps(exercise.steps)
    exercise.tip?.let { tip ->
        ZorliftCard(color = colors.food, modifier = Modifier.fillMaxWidth().padding(top = Spacing.xs)) {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                        append(stringResource(R.string.demo_good_to_know))
                    }
                    append(" $tip")
                },
            )
        }
    }
}

private const val WATCH = 0

@Composable
private fun Demo(figure: Figure) {
    // Someone who turned animations off starts with a still picture, but can still choose to watch.
    val first = if (ValueAnimator.areAnimatorsEnabled() || figure.stills.isEmpty()) WATCH else 1
    var view by rememberSaveable { mutableIntStateOf(first) }
    var slow by rememberSaveable { mutableStateOf(false) }

    val picture =
        Modifier
            .padding(top = Spacing.l)
            .fillMaxWidth()
            .aspectRatio(figure.moving.box.width / figure.moving.box.height)
            .clip(RoundedCornerShape(32.dp))
            .background(ZorliftTheme.colors.water)
    if (view == WATCH) {
        MovingFigure(figure, slow, picture)
    } else {
        FigureCanvas(figure.stills[view - 1].drawing, picture)
    }

    if (figure.stills.isEmpty()) {
        Text(
            text = stringResource(R.string.demo_hold),
            color = ZorliftTheme.colors.mut,
            modifier = Modifier.padding(top = Spacing.xl),
        )
        return
    }
    val names = listOf(stringResource(R.string.demo_watch)) + figure.stills.map { it.name }
    val onSlow = {
        slow = !slow
        view = WATCH
    }
    if (isTight()) {
        // Large words need the whole width.
        Column(Modifier.padding(top = Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            ViewChoices(names, view, Modifier.fillMaxWidth()) { view = it }
            ZorliftChip(stringResource(R.string.demo_slow), slow, onSlow, role = Role.Checkbox)
        }
    } else {
        Row(
            modifier = Modifier.padding(top = Spacing.s),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ViewChoices(names, view, Modifier.weight(1f)) { view = it }
            ZorliftChip(stringResource(R.string.demo_slow), slow, onSlow, role = Role.Checkbox)
        }
    }
}

@Composable
private fun ViewChoices(
    names: List<String>,
    selected: Int,
    modifier: Modifier,
    onSelect: (Int) -> Unit,
) = Row(modifier.background(ZorliftTheme.colors.surf, CircleShape).selectableGroup()) {
    names.forEachIndexed { index, name ->
        // A longer word gets more room.
        ViewChoice(name, selected == index, Modifier.weight(name.length + 3f)) { onSelect(index) }
    }
}

@Composable
private fun ViewChoice(
    text: String,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = ZorliftTheme.colors
    Surface(
        selected = selected,
        onClick = onClick,
        modifier = modifier.semantics { role = Role.RadioButton },
        shape = CircleShape,
        color = if (selected) colors.ink else colors.surf,
        contentColor = if (selected) colors.bg else colors.ink,
    ) {
        Box(Modifier.heightIn(min = Sizes.chip).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
            Text(text, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun Steps(steps: List<String>) {
    Text(
        text = stringResource(R.string.demo_how),
        style = ZorliftType.section,
        modifier = Modifier.padding(top = Spacing.xl, bottom = 4.dp).semantics { heading() },
    )
    steps.forEachIndexed { index, step ->
        Row(
            modifier = Modifier.padding(vertical = 6.dp).semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            Box(
                modifier =
                    Modifier
                        .background(
                            ZorliftTheme.colors.surf,
                            CircleShape,
                        ).sizeIn(minWidth = 26.dp, minHeight = 26.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text((index + 1).toString(), fontWeight = FontWeight.SemiBold)
            }
            Text(step, modifier = Modifier.padding(top = 2.dp))
        }
    }
}
