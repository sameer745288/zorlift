package io.github.sameer745288.zorlift.domain.training

/** Plates a gym usually has, in grams, heaviest first. */
val StandardPlates: List<Int> = listOf(25_000, 20_000, 15_000, 10_000, 5_000, 2_500, 1_250)

/**
 * What goes on each side of the bar.
 *
 * @property platesPerSide plate weights in grams, from the inside out.
 * @property leftover grams of the whole weight that these plates cannot make. Show it, never round it away.
 */
data class BarLoad(
    val platesPerSide: List<Int>,
    val leftover: Int,
)

/** Returns null when [total] is lighter than the empty [bar]. All weights are in grams. */
fun loadBar(
    total: Int,
    bar: Int,
    plates: List<Int> = StandardPlates,
): BarLoad? {
    require(bar >= 0) { "A bar cannot weigh $bar g" }
    require(plates.all { it > 0 }) { "Every plate needs a weight: $plates" }
    if (total < bar) return null

    var rest = (total - bar) / 2
    val side =
        buildList {
            plates.sortedDescending().forEach { plate ->
                repeat(rest / plate) { add(plate) }
                rest %= plate
            }
        }
    return BarLoad(platesPerSide = side, leftover = total - bar - 2 * side.sum())
}
