package io.github.sameer745288.zorlift.domain.training

import io.github.sameer745288.zorlift.domain.settings.WeightUnit

/**
 * What goes on each side of the bar, in hundredths of the unit of the plates.
 *
 * @property platesPerSide from the inside out.
 * @property leftover what these plates cannot make of the whole weight. Show it, never round it away.
 */
data class BarLoad(
    val platesPerSide: List<Int>,
    val leftover: Int,
)

/** Returns null when [totalGrams] is lighter than the empty bar. */
fun loadBar(
    totalGrams: Int,
    plates: WeightUnit = WeightUnit.KILOGRAMS,
): BarLoad? {
    val total = plates.hundredths(totalGrams)
    if (total < plates.bar) return null

    var rest = (total - plates.bar) / 2
    val side =
        buildList {
            plates.plates.forEach { plate ->
                repeat(rest / plate) { add(plate) }
                rest %= plate
            }
        }
    return BarLoad(platesPerSide = side, leftover = total - plates.bar - 2 * side.sum())
}
