package io.github.sameer745288.zorlift.routine

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.BackButton
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.MainButton
import io.github.sameer745288.zorlift.designsystem.QuietButton
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.ReorderableColumn
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftChip
import io.github.sameer745288.zorlift.designsystem.ZorliftMenu
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.RoutineExercise
import io.github.sameer745288.zorlift.domain.training.blocks
import io.github.sameer745288.zorlift.domain.training.estimatedMinutes
import io.github.sameer745288.zorlift.routine.RoutineEditorState.Page
import io.github.sameer745288.zorlift.workout.clock

/** Makes or changes a routine. The picker and the targets belong to it, because nothing is saved before the end. */
@Composable
fun RoutineScreen(
    routineId: String?,
    onClose: () -> Unit,
    onDemo: (exerciseId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RoutineViewModel =
        hiltViewModel<RoutineViewModel, RoutineViewModel.Factory>(creationCallback = { it.create(routineId) }),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(modifier.fillMaxSize()) {
        val current = state ?: return@Surface
        LaunchedEffect(current.isDone) { if (current.isDone) onClose() }
        val toOverview = { viewModel.open(Page.Overview) }
        when (val page = current.page) {
            Page.Overview -> {
                Overview(current, viewModel, onClose)
            }

            Page.Picker -> {
                BackHandler(onBack = toOverview)
                PickerScreen(current.routine, onBack = toOverview, onAdd = { viewModel.add(it) })
            }

            Page.SupersetPicker -> {
                BackHandler(onBack = toOverview)
                PickerScreen(
                    routine = current.routine,
                    onBack = toOverview,
                    onAdd = { viewModel.add(it, asSuperset = true) },
                    forSuperset = true,
                )
            }

            is Page.ForTargets -> {
                BackHandler(onBack = toOverview)
                val index = current.routine.exercises.indexOfFirst { it.id == page.id }
                if (index != -1) {
                    TargetsScreen(
                        routine = current.routine,
                        index = index,
                        onBack = toOverview,
                        onDemo = onDemo,
                        onSave = {
                            viewModel.changeTargets(page.id, it)
                            toOverview()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun Overview(
    state: RoutineEditorState,
    viewModel: RoutineViewModel,
    onClose: () -> Unit,
) {
    var asksToLeave by rememberSaveable { mutableStateOf(false) }
    var asksToRemove by rememberSaveable { mutableStateOf(false) }
    val leave = { if (state.isChanged) asksToLeave = true else onClose() }
    BackHandler(enabled = state.isChanged, onBack = leave)

    val routine = state.routine
    EditorPage(
        onBack = leave,
        action = {
            if (state.saved != null) {
                ZorliftChip(stringResource(R.string.remove), selected = false, onClick = { asksToRemove = true })
            }
        },
        button = {
            if (state.saveFailed) {
                ZorliftCard(
                    color = ZorliftTheme.colors.food,
                    modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Assertive },
                ) { Text(stringResource(R.string.routine_not_saved)) }
            }
            MainButton(
                text =
                    when {
                        routine.name.isBlank() -> stringResource(R.string.routine_needs_name)
                        routine.exercises.isEmpty() -> stringResource(R.string.routine_needs_exercise)
                        else -> stringResource(R.string.routine_save)
                    },
                onClick = viewModel::save,
                enabled = state.canSave,
                large = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        // A new routine starts with its name. Coming back from the picker does not open the keyboard again.
        val isUntouched = state.saved == null && !state.isChanged
        NameField(routine.name, viewModel::rename, startsTyping = isUntouched)
        if (routine.exercises.isNotEmpty()) {
            Text(
                text =
                    stringResource(
                        R.string.routine_length,
                        pluralStringResource(R.plurals.sets, routine.sets, routine.sets),
                        estimatedMinutes(routine.sets),
                    ),
                color = ZorliftTheme.colors.mut,
                modifier = Modifier.padding(top = Spacing.s),
            )
            ExerciseCards(routine, viewModel)
        }
        AddButtons(
            onExercise = { viewModel.open(Page.Picker) },
            onSuperset = { viewModel.open(Page.SupersetPicker) },
        )
    }

    if (asksToLeave) {
        Question(
            title =
                stringResource(
                    if (state.canSave) R.string.routine_leave_title else R.string.routine_leave_unfinished,
                ),
            confirm = stringResource(if (state.canSave) R.string.routine_save else R.string.routine_keep_editing),
            onConfirm = { if (state.canSave) viewModel.save() },
            other = stringResource(R.string.routine_leave),
            onOther = onClose,
            onDismiss = { asksToLeave = false },
        )
    }
    if (asksToRemove) {
        Question(
            title = stringResource(R.string.routine_remove_title, state.saved?.name.orEmpty()),
            text = stringResource(R.string.routine_remove_text),
            confirm = stringResource(R.string.remove),
            onConfirm = viewModel::remove,
            other = stringResource(R.string.cancel),
            onOther = {},
            onDismiss = { asksToRemove = false },
        )
    }
}

/** The content scrolls. The main button always stays under the thumb. */
@Composable
fun EditorPage(
    onBack: () -> Unit,
    action: @Composable () -> Unit,
    button: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) = Column(
    Modifier
        .fillMaxSize()
        .safeDrawingPadding()
        .imePadding()
        .padding(horizontal = Spacing.screenEdge),
) {
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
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
    Column(
        modifier = Modifier.padding(vertical = Spacing.m),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
        content = button,
    )
}

@Composable
private fun NameField(
    name: String,
    onName: (String) -> Unit,
    startsTyping: Boolean,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (startsTyping) focus.requestFocus() }
    val label = stringResource(R.string.routine_name)
    val field = rememberTextFieldState(name)
    val latest by rememberUpdatedState(onName)
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect { latest(it) } }
    Text(label, color = ZorliftTheme.colors.mut)
    BasicTextField(
        state = field,
        inputTransformation = InputTransformation.maxLengthTrim(40),
        textStyle = ZorliftType.title.copy(color = ZorliftTheme.colors.ink),
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
        cursorBrush = SolidColor(ZorliftTheme.colors.hi),
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(vertical = 4.dp)
                .focusRequester(focus)
                .semantics { contentDescription = label },
    )
    HorizontalDivider(thickness = 2.dp, color = ZorliftTheme.colors.line)
}

/** Side by side, or below each other when large text needs the width. */
@Composable
private fun AddButtons(
    onExercise: () -> Unit,
    onSuperset: () -> Unit,
) {
    val exercise = stringResource(R.string.routine_add_exercise)
    val superset = stringResource(R.string.routine_add_superset)
    if (LocalDensity.current.fontScale > 1.3f) {
        Column(Modifier.padding(vertical = Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            QuietButton(exercise, onExercise, Modifier.fillMaxWidth())
            QuietButton(superset, onSuperset, Modifier.fillMaxWidth())
        }
    } else {
        Row(Modifier.padding(vertical = Spacing.l), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            QuietButton(exercise, onExercise, Modifier.weight(1f))
            QuietButton(superset, onSuperset, Modifier.weight(1f))
        }
    }
}

/** Ordinary exercises that follow each other share a white card. Every superset has a blue one. */
@Composable
private fun ExerciseCards(
    routine: Routine,
    viewModel: RoutineViewModel,
) = ReorderableColumn(
    items = routine.blocks,
    key = { it.first().id },
    onMove = viewModel::move,
    modifier = Modifier.padding(top = 16.dp),
) { blocks, index, handle ->
    val block = blocks[index]
    val group = block.first().supersetGroup
    val onOpen = { exercise: RoutineExercise -> viewModel.open(Page.ForTargets(exercise.id)) }
    val up = R.string.move_up to { viewModel.move(index, index - 1) }
    val down = R.string.move_down to { viewModel.move(index, index + 1) }
    val moves = listOfNotNull(up.takeIf { index > 0 }, down.takeIf { index < blocks.lastIndex })
    if (group != null && block.size > 1) {
        Superset(
            exercises = block,
            handle = handle,
            onOpen = onOpen,
            menu = { exercise ->
                moves +
                    listOf(
                        R.string.superset_turn to { viewModel.turnSuperset(group) },
                        R.string.superset_split to { viewModel.splitSuperset(group) },
                        R.string.remove to { viewModel.removeExercise(exercise.id) },
                    )
            },
            modifier = Modifier.padding(top = if (index > 0) Spacing.m else 0.dp),
        )
    } else {
        val startsCard = index == 0 || blocks[index - 1].size > 1
        val endsCard = index == blocks.lastIndex || blocks[index + 1].size > 1
        val exercise = block.first()
        Surface(
            shape = cardPart(startsCard, endsCard),
            color = ZorliftTheme.colors.card,
            modifier = Modifier.padding(top = if (startsCard && index > 0) Spacing.m else 0.dp),
        ) {
            Column(Modifier.padding(top = if (startsCard) 6.dp else 0.dp, bottom = if (endsCard) 6.dp else 0.dp)) {
                if (!startsCard) {
                    HorizontalDivider(Modifier.padding(horizontal = Spacing.xl), color = ZorliftTheme.colors.line)
                }
                ExerciseRow(
                    exercise = exercise,
                    rest = restText(exercise.targets.restSeconds),
                    handle = handle,
                    onClick = { onOpen(exercise) },
                    menu = moves + (R.string.remove to { viewModel.removeExercise(exercise.id) }),
                )
            }
        }
    }
}

private fun cardPart(
    isTop: Boolean,
    isBottom: Boolean,
): Shape {
    val top = if (isTop) Radius.cardLarge else 0.dp
    val bottom = if (isBottom) Radius.cardLarge else 0.dp
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

@Composable
private fun Superset(
    exercises: List<RoutineExercise>,
    handle: Modifier,
    onOpen: (RoutineExercise) -> Unit,
    menu: (RoutineExercise) -> List<Pair<Int, () -> Unit>>,
    modifier: Modifier,
) = Surface(
    shape = RoundedCornerShape(Radius.cardLarge),
    color = ZorliftTheme.colors.water,
    contentColor = ZorliftTheme.colors.ink,
    modifier = modifier,
) {
    Column(Modifier.padding(top = Spacing.l, bottom = 4.dp)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.xl).semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(stringResource(R.string.superset), fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.superset_no_rest))
        }
        exercises.forEach { exercise ->
            ExerciseRow(
                exercise = exercise,
                rest = if (exercise == exercises.last()) restText(exercise.targets.restSeconds) else null,
                handle = handle,
                onClick = { onOpen(exercise) },
                menu = menu(exercise),
            )
        }
    }
}

@Composable
private fun ExerciseRow(
    exercise: RoutineExercise,
    rest: String?,
    handle: Modifier,
    onClick: () -> Unit,
    menu: List<Pair<Int, () -> Unit>>,
) = Row(
    modifier =
        Modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .clickable(onClick = onClick)
            .padding(end = Spacing.xl),
    verticalAlignment = Alignment.CenterVertically,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val label = stringResource(R.string.open_menu_move_remove, exercise.name)
    Box(
        modifier =
            Modifier
                .size(width = 50.dp, height = 66.dp)
                .clickable { menuOpen = true }
                .then(handle)
                .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(R.drawable.ic_handle), contentDescription = null, tint = ZorliftTheme.colors.mut)
        ZorliftMenu(menuOpen, onDismiss = { menuOpen = false }) {
            menu.forEach { (text, action) ->
                DropdownMenuItem(
                    text = { Text(stringResource(text)) },
                    onClick = {
                        menuOpen = false
                        action()
                    },
                )
            }
        }
    }
    val largeText = LocalDensity.current.fontScale > 1.3f
    Column(Modifier.weight(1f).padding(vertical = Spacing.s)) {
        Text(exercise.name, style = ZorliftType.sub, fontWeight = FontWeight.SemiBold)
        Text(exercise.setsAndGoal(), color = ZorliftTheme.colors.mut)
        if (largeText && rest != null) Text(rest, color = ZorliftTheme.colors.mut)
    }
    if (!largeText && rest != null) Text(rest, color = ZorliftTheme.colors.mut)
}

@Composable
private fun restText(seconds: Int): String =
    if (seconds == 0) {
        stringResource(R.string.routine_no_rest)
    } else {
        stringResource(R.string.routine_rest, clock(seconds))
    }

/** For example "4 sets of 6 to 8", "4 sets of 8" or "3 sets of 1:00". */
@Composable
private fun RoutineExercise.setsAndGoal(): String {
    val goal =
        when {
            logType == LogType.TIME -> clock(targets.seconds)
            targets.repsMin == targets.repsMax -> targets.repsMax.toString()
            else -> stringResource(R.string.routine_reps_range, targets.repsMin, targets.repsMax)
        }
    return pluralStringResource(R.plurals.routine_sets_of, targets.sets, targets.sets, goal)
}

@Composable
private fun Question(
    title: String,
    confirm: String,
    onConfirm: () -> Unit,
    other: String,
    onOther: () -> Unit,
    onDismiss: () -> Unit,
    text: String? = null,
) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title, style = ZorliftType.heading) },
    text = text?.let { { Text(it) } },
    containerColor = ZorliftTheme.colors.card,
    confirmButton = {
        TextButton(
            onClick = {
                onDismiss()
                onConfirm()
            },
        ) { Text(confirm, style = ZorliftType.section, color = ZorliftTheme.colors.hi) }
    },
    dismissButton = {
        TextButton(
            onClick = {
                onDismiss()
                onOther()
            },
        ) { Text(other, style = ZorliftType.section, color = ZorliftTheme.colors.hi) }
    },
)
