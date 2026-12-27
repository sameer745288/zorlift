package io.github.sameer745288.zorlift.workout

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.sameer745288.zorlift.LocalUnits
import io.github.sameer745288.zorlift.designsystem.LoadedBar
import io.github.sameer745288.zorlift.domain.training.loadBar
import io.github.sameer745288.zorlift.numberAndUnit
import io.github.sameer745288.zorlift.short
import io.github.sameer745288.zorlift.symbol
import java.math.BigDecimal

/** Draws nothing for a weight that is lighter than the bar. */
@Composable
internal fun PlatesOnBar(
    grams: Int,
    modifier: Modifier = Modifier,
) {
    val unit = LocalUnits.current.plates
    val load = loadBar(grams, unit) ?: return
    LoadedBar(
        platesPerSide = load.platesPerSide.map(unit::grams),
        plates = numberAndUnit(load.platesPerSide.joinToString(" + ", transform = ::written), unit.symbol()),
        bar = numberAndUnit(written(unit.bar), unit.symbol()),
        leftover = if (load.leftover > 0) numberAndUnit(written(load.leftover), unit.symbol()) else null,
        modifier = modifier,
    )
}

private fun written(hundredths: Int) = BigDecimal.valueOf(hundredths.toLong(), 2).short()
