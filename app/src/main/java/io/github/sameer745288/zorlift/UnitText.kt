package io.github.sameer745288.zorlift

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.res.stringResource
import io.github.sameer745288.zorlift.domain.settings.LengthUnit
import io.github.sameer745288.zorlift.domain.settings.Units
import io.github.sameer745288.zorlift.domain.settings.WeightUnit
import java.math.BigDecimal
import java.text.DecimalFormat

/** Given once for the whole app, because nearly every screen shows a weight. */
val LocalUnits = staticCompositionLocalOf { Units() }

/** Whether the numbers of a workout are larger than usual. */
internal val LocalLargerNumbers = staticCompositionLocalOf { false }

/** Leaves out decimals that say nothing: "72.5" and "20". */
internal fun BigDecimal.short(): String = DecimalFormat("0.##").format(this)

/** Without the unit, in the one that the user chose. */
@Composable
internal fun weightNumber(
    grams: Int,
    decimals: Int = 2,
): String =
    LocalUnits.current.weights
        .numberOf(grams.toLong(), decimals)
        .short()

@Composable
internal fun lengthNumber(millimetres: Int): String =
    LocalUnits.current.lengths
        .numberOf(millimetres)
        .short()

@get:StringRes
internal val WeightUnit.symbolText: Int
    get() = if (this == WeightUnit.KILOGRAMS) R.string.unit_kg else R.string.unit_lb

@get:StringRes
internal val LengthUnit.symbolText: Int
    get() = if (this == LengthUnit.CENTIMETRES) R.string.unit_cm else R.string.unit_in

@Composable
internal fun WeightUnit.symbol(): String = stringResource(symbolText)

@Composable
internal fun LengthUnit.symbol(): String = stringResource(symbolText)

/** For example "72.5 kg". */
@Composable
internal fun weightText(
    grams: Int,
    decimals: Int = 2,
): String = numberAndUnit(weightNumber(grams, decimals), LocalUnits.current.weights.symbol())

/** For example "35.5 cm". */
@Composable
internal fun lengthText(millimetres: Int): String =
    numberAndUnit(lengthNumber(millimetres), LocalUnits.current.lengths.symbol())

@Composable
internal fun numberAndUnit(
    number: String,
    unit: String,
): String = stringResource(R.string.number_and_unit, number, unit)

/** For a screen reader, which would spell out "kg". */
@Composable
internal fun spokenWeight(
    grams: Int,
    decimals: Int = 2,
): String {
    val isMetric = LocalUnits.current.weights == WeightUnit.KILOGRAMS
    return stringResource(
        if (isMetric) R.string.spoken_kilograms else R.string.spoken_pounds,
        weightNumber(grams, decimals),
    )
}

/** Accepts a comma as well, because many keyboards offer only that. */
internal fun parseNumber(text: String): BigDecimal? =
    text
        .trim()
        .replace(',', '.')
        .toBigDecimalOrNull()
        ?.takeIf { it.signum() >= 0 && it.precision() - it.scale() <= 4 }
