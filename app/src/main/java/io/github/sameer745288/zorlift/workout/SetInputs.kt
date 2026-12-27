package io.github.sameer745288.zorlift.workout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.NumberStepper
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StepperLabels
import io.github.sameer745288.zorlift.designsystem.ZorliftChip
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.formatKilograms

private const val WEIGHT_STEP_GRAMS = 2_500

internal const val MAX_WEIGHT_GRAMS = 1_000_000
internal const val MAX_REPS = 999
internal const val MAX_SECONDS = 3_599

@Composable
internal fun WeightStepper(
    grams: Int,
    onWeight: (Int) -> Unit,
) = NumberStepper(
    value = formatKilograms(grams),
    unit = stringResource(R.string.unit_kg),
    labels =
        StepperLabels(
            decrease = stringResource(R.string.weight_less),
            increase = stringResource(R.string.weight_more),
            type = stringResource(R.string.weight_type),
        ),
    onDecrease = { onWeight(grams - WEIGHT_STEP_GRAMS) },
    onIncrease = { onWeight(grams + WEIGHT_STEP_GRAMS) },
    onTyped = { text -> parseKilograms(text)?.let(onWeight) },
    keyboardType = KeyboardType.Decimal,
)

@Composable
internal fun RepsStepper(
    reps: Int,
    onReps: (Int) -> Unit,
    style: TextStyle = ZorliftType.setNumber,
) = NumberStepper(
    value = reps.toString(),
    unit = stringResource(R.string.unit_reps),
    labels =
        StepperLabels(
            decrease = stringResource(R.string.reps_less),
            increase = stringResource(R.string.reps_more),
            type = stringResource(R.string.reps_type),
        ),
    onDecrease = { onReps(reps - 1) },
    onIncrease = { onReps(reps + 1) },
    onTyped = { text -> text.trim().toIntOrNull()?.let(onReps) },
    style = style,
)

@Composable
internal fun TimeStepper(
    seconds: Int,
    onSeconds: (Int) -> Unit,
    style: TextStyle = ZorliftType.setNumber,
) = NumberStepper(
    value = clock(seconds),
    unit = null,
    labels =
        StepperLabels(
            decrease = stringResource(R.string.time_less),
            increase = stringResource(R.string.time_more),
            type = stringResource(R.string.time_type),
        ),
    onDecrease = { onSeconds(seconds - TIME_STEP_SECONDS) },
    onIncrease = { onSeconds(seconds + TIME_STEP_SECONDS) },
    onTyped = { text -> parseClock(text)?.let(onSeconds) },
    style = style,
)

@Composable
internal fun RepsLeft(
    selected: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) = FlowRow(
    modifier = modifier.fillMaxWidth(),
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

/** Returns grams. */
internal fun parseKilograms(text: String): Int? = parseDecimal(text, decimals = 3)

/** Accepts a comma as well, because many keyboards offer only that. "1.5" with one decimal is 15. */
internal fun parseDecimal(
    text: String,
    decimals: Int,
): Int? =
    text
        .trim()
        .replace(',', '.')
        .toBigDecimalOrNull()
        ?.takeIf { it.signum() >= 0 && it.precision() - it.scale() <= 4 }
        ?.movePointRight(decimals)
        ?.toInt()
