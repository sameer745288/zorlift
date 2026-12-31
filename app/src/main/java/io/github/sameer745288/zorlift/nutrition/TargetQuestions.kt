package io.github.sameer745288.zorlift.nutrition

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.sameer745288.zorlift.LocalUnits
import io.github.sameer745288.zorlift.NumberInput
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.PlainButton
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.SmallStepper
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftChip
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.isTight
import io.github.sameer745288.zorlift.domain.food.BodyAnswers
import io.github.sameer745288.zorlift.domain.food.Formula
import io.github.sameer745288.zorlift.domain.food.UsualDay
import io.github.sameer745288.zorlift.lengthNumber
import io.github.sameer745288.zorlift.parseNumber
import io.github.sameer745288.zorlift.profile.shortDate
import io.github.sameer745288.zorlift.routine.EditorPage
import io.github.sameer745288.zorlift.symbol
import io.github.sameer745288.zorlift.weightNumber

@Composable
internal fun TargetQuestions(
    state: TargetsState,
    viewModel: TargetsViewModel,
    onBack: () -> Unit,
) {
    val answers = state.draft.answers
    EditorPage(
        onBack = onBack,
        action = {},
        button = {
            StrongButton(
                text = stringResource(state.missing ?: R.string.targets_work_out),
                onClick = viewModel::workOut,
                enabled = state.missing == null,
                large = true,
                modifier = Modifier.fillMaxWidth(),
            )
            val hasAge = state.ageYears in BodyAnswers.AgeYears
            PlainButton(
                text = stringResource(if (hasAge) R.string.targets_type_own else R.string.targets_type_own_needs_age),
                onClick = viewModel::typeOwn,
                enabled = hasAge,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        PageTitle(stringResource(R.string.targets_title))
        PageText(stringResource(R.string.targets_text))
        BodyTiles(state, viewModel)
        Question(stringResource(R.string.targets_formula))
        FlowRow(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Formula.entries.forEach {
                ZorliftChip(
                    text = stringResource(it.label),
                    selected = it == answers.formula,
                    onClick = { viewModel.choose(it) },
                )
            }
        }
        Text(
            text = stringResource(R.string.targets_formula_middle),
            color = ZorliftTheme.colors.mut,
            modifier = Modifier.padding(top = Spacing.xs),
        )
        Question(stringResource(R.string.targets_day))
        Column(Modifier.selectableGroup(), Arrangement.spacedBy(Spacing.xs)) {
            UsualDay.entries.forEach { DayCard(it, it == answers.day, onClick = { viewModel.choose(it) }) }
        }
        SmallStepper(
            name = stringResource(R.string.targets_workouts),
            text = stringResource(R.string.targets_from_plan).takeIf { state.draft.hasWorkoutsOfPlan },
            value = (answers.workoutsAWeek ?: 0).toString(),
            decreaseLabel = stringResource(R.string.targets_fewer_workouts),
            increaseLabel = stringResource(R.string.targets_more_workouts),
            onDecrease = { viewModel.changeWorkouts(-1) },
            onIncrease = { viewModel.changeWorkouts(+1) },
            canDecrease = (answers.workoutsAWeek ?: 0) > 0,
            fill = ZorliftTheme.colors.card,
            modifier = Modifier.padding(vertical = Spacing.s),
        )
    }
}

@Composable
private fun Question(text: String) =
    Text(
        text = text,
        style = ZorliftType.section,
        modifier = Modifier.padding(top = 24.dp, bottom = Spacing.s).semantics { heading() },
    )

/** Next to each other, or below each other when large text needs the width. */
@Composable
private fun BodyTiles(
    state: TargetsState,
    viewModel: TargetsViewModel,
) {
    val units = LocalUnits.current
    val draft = state.draft
    val weight: @Composable (Modifier) -> Unit = {
        Tile(
            label = stringResource(R.string.body_weight),
            initial = draft.weightGrams?.let { grams -> weightNumber(grams, decimals = 1) }.orEmpty(),
            unit = units.weights.symbol(),
            note =
                when (draft.weightFrom) {
                    WeightFrom.AVERAGE -> stringResource(R.string.targets_weight_average)
                    WeightFrom.ONE_DAY -> draft.weighedOn?.let { day -> shortDate(day, state.today) }
                    WeightFrom.TYPED -> null
                },
            decimals = 1,
            onTyped = { text -> viewModel.typeWeight(parseNumber(text)?.let(units.weights::grams)) },
            modifier = it,
        )
    }
    val height: @Composable (Modifier) -> Unit = {
        Tile(
            label = stringResource(R.string.targets_height),
            initial =
                draft.answers.heightMillimetres
                    ?.let { millimetres -> lengthNumber(millimetres) }
                    .orEmpty(),
            unit = units.lengths.symbol(),
            decimals = 1,
            onTyped = { text -> viewModel.typeHeight(parseNumber(text)?.let(units.lengths::millimetres)) },
            modifier = it,
        )
    }
    val age: @Composable (Modifier) -> Unit = {
        Tile(
            label = stringResource(R.string.targets_age),
            initial = state.ageYears?.toString().orEmpty(),
            isLast = true,
            onTyped = { text -> viewModel.typeAge(text.toIntOrNull()) },
            modifier = it,
        )
    }
    if (isTight()) {
        Column(Modifier.padding(top = 18.dp), Arrangement.spacedBy(Spacing.s)) {
            listOf(weight, height, age).forEach { it(Modifier.fillMaxWidth()) }
        }
    } else {
        Row(Modifier.padding(top = 18.dp).height(IntrinsicSize.Min), Arrangement.spacedBy(Spacing.s)) {
            // Two digits without a unit need less room.
            listOf(weight to 1.2f, height to 1.2f, age to 0.8f).forEach { (tile, share) ->
                tile(Modifier.weight(share).fillMaxHeight())
            }
        }
    }
}

@Composable
private fun Tile(
    label: String,
    initial: String,
    onTyped: (String) -> Unit,
    modifier: Modifier,
    unit: String? = null,
    note: String? = null,
    decimals: Int = 0,
    isLast: Boolean = false,
) = NumberInput(
    initial = initial,
    label = listOfNotNull(label, unit, note).joinToString(),
    onTyped = onTyped,
    style = ZorliftType.heading,
    decimals = decimals,
    isLast = isLast,
    modifier = modifier.background(ZorliftTheme.colors.card, RoundedCornerShape(Radius.card)),
) { number ->
    Column(Modifier.padding(Spacing.m)) {
        Text(label, color = ZorliftTheme.colors.mut)
        Row(
            modifier = Modifier.padding(top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            number()
            unit?.let { Text(it, color = ZorliftTheme.colors.mut, maxLines = 1, softWrap = false) }
        }
        note?.let { Text(it, style = ZorliftType.label, color = ZorliftTheme.colors.mut) }
    }
}

@Composable
private fun DayCard(
    day: UsualDay,
    isChosen: Boolean,
    onClick: () -> Unit,
) {
    val colors = ZorliftTheme.colors
    val textColor = if (isChosen) colors.on else colors.ink
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Radius.card))
                .background(if (isChosen) colors.acc else colors.card)
                .selectable(isChosen, role = Role.RadioButton, onClick = onClick)
                .heightIn(min = 68.dp)
                .padding(horizontal = 20.dp, vertical = Spacing.s),
        horizontalArrangement = Arrangement.spacedBy(Spacing.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(day.label), style = ZorliftType.section, color = textColor)
            Text(stringResource(day.examples), color = textColor)
        }
        Box(
            modifier =
                Modifier.size(24.dp).then(
                    if (isChosen) {
                        Modifier.background(
                            colors.on,
                            CircleShape,
                        )
                    } else {
                        Modifier.border(2.dp, colors.mut, CircleShape)
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (isChosen) Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = colors.acc)
        }
    }
}

@get:StringRes
private val Formula.label: Int
    get() =
        when (this) {
            Formula.MAN -> R.string.targets_man
            Formula.WOMAN -> R.string.targets_woman
            Formula.MIDDLE -> R.string.targets_rather_not_say
        }

@get:StringRes
private val UsualDay.label: Int
    get() =
        when (this) {
            UsualDay.SITTING -> R.string.targets_sitting
            UsualDay.ON_FEET -> R.string.targets_on_feet
            UsualDay.HEAVY_WORK -> R.string.targets_heavy_work
        }

@get:StringRes
private val UsualDay.examples: Int
    get() =
        when (this) {
            UsualDay.SITTING -> R.string.targets_sitting_text
            UsualDay.ON_FEET -> R.string.targets_on_feet_text
            UsualDay.HEAVY_WORK -> R.string.targets_heavy_work_text
        }
