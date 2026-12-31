package io.github.sameer745288.zorlift.history

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.BackButton
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.MainButton
import io.github.sameer745288.zorlift.designsystem.PlainButton
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.UndoBar
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftChip
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.training.FinishedWorkout
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.PastExercise
import io.github.sameer745288.zorlift.domain.training.PastSet
import io.github.sameer745288.zorlift.domain.training.SetType
import io.github.sameer745288.zorlift.routine.EditorPage
import io.github.sameer745288.zorlift.workout.RepsLeft
import io.github.sameer745288.zorlift.workout.RepsStepper
import io.github.sameer745288.zorlift.workout.TimeStepper
import io.github.sameer745288.zorlift.workout.WeightStepper
import io.github.sameer745288.zorlift.workout.short
import io.github.sameer745288.zorlift.workout.spoken
import java.time.LocalDate

@Composable
fun PastWorkoutScreen(
    id: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PastWorkoutViewModel =
        hiltViewModel<PastWorkoutViewModel, PastWorkoutViewModel.Factory>(creationCallback = { it.create(id) }),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(modifier.fillMaxSize()) {
        when (val current = state) {
            PastWorkoutState.Loading -> {}

            PastWorkoutState.Gone -> {
                LaunchedEffect(Unit) { onClose() }
            }

            is PastWorkoutState.Open -> {
                val correcting = current.correcting
                if (correcting == null) {
                    Workout(current, viewModel, onClose)
                } else {
                    CorrectSet(correcting, current, viewModel)
                }
            }
        }
    }
}

@Composable
private fun Workout(
    state: PastWorkoutState.Open,
    viewModel: PastWorkoutViewModel,
    onBack: () -> Unit,
) = Box(Modifier.fillMaxSize().safeDrawingPadding()) {
    val workout = state.workout
    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            // Room for the undo bar below the last set.
            .padding(start = Spacing.screenEdge, end = Spacing.screenEdge, bottom = 96.dp),
    ) {
        BackButton(onBack)
        Text(workout.summary.routineName, style = ZorliftType.title, modifier = Modifier.semantics { heading() })
        Text(
            text = summary(workout.summary, state.today),
            color = ZorliftTheme.colors.mut,
            modifier = Modifier.padding(top = 6.dp),
        )
        Text(
            text = stringResource(if (workout.exercises.isEmpty()) R.string.past_nothing_left else R.string.past_hint),
            color = ZorliftTheme.colors.mut,
            modifier = Modifier.padding(top = 6.dp),
        )
        if (state.saveFailed) NotSaved(Modifier.padding(top = Spacing.l))
        workout.exercises.forEach { Exercise(it, viewModel::correct) }
    }
    state.deleted?.let { deleted ->
        UndoBar(
            text = stringResource(R.string.past_deleted, setName(deleted.number, deleted.type), deleted.exerciseName),
            undo = stringResource(R.string.undo),
            onUndo = viewModel::undo,
            onGone = viewModel::forgetDeleted,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = Spacing.m),
        )
    }
}

@Composable
private fun Exercise(
    exercise: PastExercise,
    onSet: (PastSet) -> Unit,
) = Column(Modifier.padding(top = Spacing.xxl), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
    Text(exercise.name, style = ZorliftType.section, modifier = Modifier.semantics { heading() })
    Surface(
        shape = RoundedCornerShape(Radius.cardLarge),
        color = ZorliftTheme.colors.card,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(vertical = 6.dp)) {
            exercise.sets.forEachIndexed { index, set ->
                if (index > 0) {
                    HorizontalDivider(Modifier.padding(horizontal = Spacing.xl), color = ZorliftTheme.colors.line)
                }
                SetLine(set, onClick = { onSet(set) })
            }
        }
    }
}

@Composable
private fun SetLine(
    set: PastSet,
    onClick: () -> Unit,
) {
    val note = note(set)
    val spoken = listOfNotNull(setName(set.number, set.logged.type), set.logged.spoken(), repsLeft(set)).joinToString()
    val correct = stringResource(R.string.past_correct)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .clearAndSetSemantics {
                    contentDescription = spoken
                    role = Role.Button
                    onClick(label = correct) {
                        onClick()
                        true
                    }
                }.heightIn(min = 48.dp)
                .padding(horizontal = Spacing.xl, vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text =
                when (set.logged.type) {
                    SetType.WORKING -> set.number.toString()
                    SetType.WARMUP -> stringResource(R.string.table_warmup)
                    SetType.DROP -> stringResource(R.string.table_drop)
                },
            color = ZorliftTheme.colors.mut,
            modifier = Modifier.widthIn(min = 44.dp),
        )
        // Large text has no room for both next to each other.
        val stacked = LocalDensity.current.fontScale > 1.3f
        Column(Modifier.weight(1f)) {
            Text(set.logged.short(), fontWeight = FontWeight.SemiBold)
            if (stacked && note != null) Text(note, color = ZorliftTheme.colors.mut)
        }
        if (!stacked && note != null) {
            Text(note, color = ZorliftTheme.colors.mut, modifier = Modifier.padding(end = Spacing.s))
        }
        Icon(painterResource(R.drawable.ic_forward), contentDescription = null, tint = ZorliftTheme.colors.mut)
    }
}

@Composable
private fun CorrectSet(
    state: Correcting,
    open: PastWorkoutState.Open,
    viewModel: PastWorkoutViewModel,
) {
    BackHandler(onBack = viewModel::stopCorrecting)
    val correction = state.correction
    val isTimed = state.exercise.logType == LogType.TIME
    EditorPage(
        onBack = viewModel::stopCorrecting,
        action = {},
        button = {
            if (open.saveFailed) NotSaved()
            MainButton(
                text = stringResource(if (state.canSave) R.string.past_save else R.string.log_needs_weight),
                onClick = viewModel::save,
                enabled = state.canSave,
                large = true,
                modifier = Modifier.fillMaxWidth(),
            )
            PlainButton(stringResource(R.string.past_delete), viewModel::delete, Modifier.fillMaxWidth())
        },
    ) {
        Text(state.exercise.name, style = ZorliftType.title, modifier = Modifier.semantics { heading() })
        Text(
            text =
                stringResource(
                    R.string.past_set_on,
                    setName(state.set.number, state.set.logged.type),
                    fullDate(open.workout.summary.date, open.today),
                ),
            color = ZorliftTheme.colors.mut,
            modifier = Modifier.padding(top = 6.dp),
        )
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = Spacing.xxl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.l),
        ) {
            if (state.exercise.usesWeight) WeightStepper(correction.weightGrams, viewModel::changeWeight)
            if (isTimed) {
                TimeStepper(correction.seconds, viewModel::changeSeconds)
            } else {
                RepsStepper(correction.reps, viewModel::changeReps)
            }
        }
        if (!isTimed) {
            RepsLeft(correction.repsLeft, viewModel::changeRepsLeft, Modifier.padding(top = Spacing.xxl))
        }
        KindOfSet(correction.type, viewModel::changeType)
    }
}

@Composable
private fun KindOfSet(
    selected: SetType,
    onSelect: (SetType) -> Unit,
) = Column(Modifier.padding(top = Spacing.xxl), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
    Text(
        text = stringResource(R.string.past_kind),
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.semantics { heading() },
    )
    FlowRow(
        modifier = Modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        SetType.entries.forEach { type ->
            ZorliftChip(typeName(type), selected = type == selected, onClick = { onSelect(type) })
        }
    }
}

@Composable
private fun NotSaved(modifier: Modifier = Modifier) =
    ZorliftCard(
        color = ZorliftTheme.colors.food,
        modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Assertive },
    ) { Text(stringResource(R.string.past_not_saved)) }

/** Such as "Friday 19 December. 31 min, 8 sets." */
@Composable
private fun summary(
    workout: FinishedWorkout,
    today: LocalDate,
): String {
    val sets = pluralStringResource(R.plurals.sets, workout.sets, workout.sets)
    val size = stringResource(R.string.history_minutes_and_sets, workout.minutes, sets)
    return stringResource(R.string.past_summary, fullDate(workout.date, today), size)
}

/** The year only shows when it is another one. */
@Composable
private fun fullDate(
    date: LocalDate,
    today: LocalDate,
): String = date.format(if (date.year == today.year) "EEEEdMMMM" else "EEEEdMMMMyyyy", currentLocale())

@Composable
private fun setName(
    number: Int?,
    type: SetType,
): String = if (number == null) typeName(type) else stringResource(R.string.spoken_set, number)

@Composable
private fun typeName(type: SetType): String =
    stringResource(
        when (type) {
            SetType.WORKING -> R.string.set_type_working
            SetType.WARMUP -> R.string.set_type_warmup
            SetType.DROP -> R.string.set_type_drop
        },
    )

@Composable
private fun note(set: PastSet): String? =
    if (set.logged.type == SetType.WORKING) repsLeft(set) else typeName(set.logged.type)

/** Null when the user did not say. */
@Composable
private fun repsLeft(set: PastSet): String? =
    set.logged.repsLeft?.let { left ->
        stringResource(R.string.past_left, if (left == 3) stringResource(R.string.reps_left_three) else "$left")
    }
