package io.github.sameer745288.zorlift.workout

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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.LoadedBar
import io.github.sameer745288.zorlift.designsystem.MainButton
import io.github.sameer745288.zorlift.designsystem.NumberStepper
import io.github.sameer745288.zorlift.designsystem.Sizes
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StepperLabels
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftChip
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.formatKilograms
import io.github.sameer745288.zorlift.domain.training.STANDARD_BAR_GRAMS
import io.github.sameer745288.zorlift.domain.training.SetType
import io.github.sameer745288.zorlift.domain.training.loadBar

private const val WEIGHT_STEP_GRAMS = 2_500

@Composable
fun LogSetScreen(
    state: LiveWorkoutState.Logging,
    onBack: () -> Unit,
    onSetType: () -> Unit,
    onWeight: (Int) -> Unit,
    onReps: (Int) -> Unit,
    onRepsLeft: (Int) -> Unit,
    onLog: () -> Unit,
) {
    val draft = state.draft
    WorkoutPage(
        onBack = onBack,
        button = {
            if (state.saveFailed) {
                ZorliftCard(
                    color = ZorliftTheme.colors.food,
                    modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Assertive },
                ) { Text(stringResource(R.string.log_failed)) }
            }
            MainButton(
                text =
                    when (draft.type.takeIf { state.canLog }) {
                        null -> stringResource(R.string.log_needs_weight)
                        SetType.WORKING -> stringResource(R.string.log_set, state.setNumber)
                        SetType.WARMUP -> stringResource(R.string.log_warmup)
                        SetType.DROP -> stringResource(R.string.log_drop)
                    },
                onClick = onLog,
                enabled = state.canLog,
                large = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screenEdge),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            ExerciseTitle(state.exerciseName)
            SetTypeButton(draft.type, onSetType)
        }
        Text(
            text =
                state.lastReps?.let {
                    stringResource(R.string.set_of_last_time, state.setNumber, state.plannedSets, it)
                } ?: stringResource(R.string.set_of, state.setNumber, state.plannedSets),
            color = ZorliftTheme.colors.mut,
            modifier = Modifier.padding(horizontal = Spacing.screenEdge),
        )
        Load(state)
        Numbers(draft, onWeight, onReps)
        RepsLeft(draft.repsLeft, onRepsLeft)
        SetTable(state.rows, Modifier.padding(start = Spacing.screenEdge, end = Spacing.screenEdge, top = Spacing.l))
    }
}

@Composable
fun AllDoneScreen(
    state: LiveWorkoutState.AllDone,
    onBack: () -> Unit,
    onFinish: () -> Unit,
) = WorkoutPage(
    onBack = onBack,
    button = {
        MainButton(
            text = stringResource(R.string.finish_workout),
            onClick = onFinish,
            large = true,
            modifier = Modifier.fillMaxWidth(),
        )
    },
) {
    Column(Modifier.padding(horizontal = Spacing.screenEdge)) {
        ExerciseTitle(state.exerciseName)
        Text(
            text = pluralStringResource(R.plurals.all_sets_logged, state.sets, state.sets),
            color = ZorliftTheme.colors.mut,
        )
        SetTable(state.rows, Modifier.padding(top = Spacing.xxl))
    }
}

/** The content scrolls when it has to. The button always stays under the thumb. */
@Composable
private fun WorkoutPage(
    onBack: () -> Unit,
    button: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            IconButton(
                onClick = onBack,
                // Puts the arrow itself, not its larger touch area, on the edge of the text.
                modifier = Modifier.padding(start = Spacing.screenEdge).offset(x = (-14).dp),
            ) {
                Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
            }
            content()
        }
        Column(
            modifier = Modifier.padding(horizontal = Spacing.screenEdge, vertical = Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
            content = button,
        )
    }
}

@Composable
private fun ExerciseTitle(name: String) =
    Text(name, style = ZorliftType.title, modifier = Modifier.padding(vertical = 6.dp).semantics { heading() })

@Composable
private fun SetTypeButton(
    type: SetType,
    onClick: () -> Unit,
) {
    val change = stringResource(R.string.set_type_change)
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = ZorliftTheme.colors.water,
        contentColor = ZorliftTheme.colors.ink,
        modifier =
            Modifier.semantics {
                liveRegion = LiveRegionMode.Polite
                onClick(label = change, action = null)
            },
    ) {
        Box(Modifier.heightIn(min = Sizes.chip).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
            Text(
                text =
                    stringResource(
                        when (type) {
                            SetType.WORKING -> R.string.set_type_working
                            SetType.WARMUP -> R.string.set_type_warmup
                            SetType.DROP -> R.string.set_type_drop
                        },
                    ),
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun Load(state: LiveWorkoutState.Logging) {
    if (state.usesBarbell) {
        loadBar(total = state.draft.weightGrams, bar = STANDARD_BAR_GRAMS)?.let { load ->
            LoadedBar(
                platesPerSide = load.platesPerSide,
                bar = STANDARD_BAR_GRAMS,
                leftover = load.leftover,
                modifier = Modifier.padding(top = Spacing.xl),
            )
        }
    } else if (state.perHand) {
        Text(
            text = stringResource(R.string.weight_in_each_hand),
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = Spacing.screenEdge, end = Spacing.screenEdge, top = Spacing.xl),
        )
    }
}

@Composable
private fun Numbers(
    draft: SetDraft,
    onWeight: (Int) -> Unit,
    onReps: (Int) -> Unit,
) = Column(
    modifier = Modifier.padding(horizontal = Spacing.screenEdge).padding(top = Spacing.xxl),
    verticalArrangement = Arrangement.spacedBy(Spacing.l),
) {
    NumberStepper(
        value = formatKilograms(draft.weightGrams),
        unit = stringResource(R.string.unit_kg),
        labels =
            StepperLabels(
                decrease = stringResource(R.string.weight_less),
                increase = stringResource(R.string.weight_more),
                type = stringResource(R.string.weight_type),
            ),
        onDecrease = { onWeight(draft.weightGrams - WEIGHT_STEP_GRAMS) },
        onIncrease = { onWeight(draft.weightGrams + WEIGHT_STEP_GRAMS) },
        onTyped = { text -> parseKilograms(text)?.let(onWeight) },
        keyboardType = KeyboardType.Decimal,
    )
    NumberStepper(
        value = draft.reps.toString(),
        unit = stringResource(R.string.unit_reps),
        labels =
            StepperLabels(
                decrease = stringResource(R.string.reps_less),
                increase = stringResource(R.string.reps_more),
                type = stringResource(R.string.reps_type),
            ),
        onDecrease = { onReps(draft.reps - 1) },
        onIncrease = { onReps(draft.reps + 1) },
        onTyped = { text -> text.trim().toIntOrNull()?.let(onReps) },
    )
}

@Composable
private fun RepsLeft(
    selected: Int?,
    onSelect: (Int) -> Unit,
) = FlowRow(
    modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screenEdge).padding(top = Spacing.xl),
    horizontalArrangement = Arrangement.SpaceBetween,
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    Text(stringResource(R.string.reps_left), color = ZorliftTheme.colors.mut)
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        for (value in 0..3) {
            ZorliftChip(
                text = if (value == 3) stringResource(R.string.reps_left_three) else value.toString(),
                selected = value == selected,
                onClick = { onSelect(value) },
                fill = ZorliftTheme.colors.surf,
            )
        }
    }
}

/** Accepts a comma as well, because many keyboards offer only that. Returns grams. */
internal fun parseKilograms(text: String): Int? =
    text
        .trim()
        .replace(',', '.')
        .toBigDecimalOrNull()
        ?.takeIf { it.signum() >= 0 && it.precision() - it.scale() <= 4 }
        ?.movePointRight(3)
        ?.toInt()
