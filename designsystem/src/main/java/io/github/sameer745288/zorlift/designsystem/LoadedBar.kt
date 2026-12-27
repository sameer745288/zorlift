package io.github.sameer745288.zorlift.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

/**
 * One side of a barbell with its plates, and the same in words.
 * Give it the full width of the screen: the drawing runs to the edge and the words keep the side padding.
 *
 * @param platesPerSide plate weights in grams, from the inside out. They set the size of the drawn plates.
 * @param plates the same in words, for example "25 + 1.25 kg". Not used for an empty bar.
 * @param bar the weight of the bar in words.
 * @param leftover what the plates cannot make, in words. Null when there is none.
 */
@Composable
fun LoadedBar(
    platesPerSide: List<Int>,
    plates: String,
    bar: String,
    leftover: String?,
    modifier: Modifier = Modifier,
) {
    val colors = ZorliftTheme.colors
    Column(modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(PlateMaxHeight)) {
            drawBar(platesPerSide, firstPlate = colors.hi, other = colors.bar)
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screenEdge).padding(top = Spacing.xs),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text =
                    if (platesPerSide.isEmpty()) {
                        stringResource(R.string.loaded_bar_empty)
                    } else {
                        stringResource(R.string.loaded_bar_each_side, plates)
                    },
                fontWeight = FontWeight.SemiBold,
                color = colors.ink,
            )
            Text(stringResource(R.string.loaded_bar_bar, bar), color = colors.mut)
        }
        if (leftover != null) {
            Text(
                text = stringResource(R.string.loaded_bar_leftover, leftover),
                color = colors.mut,
                modifier = Modifier.padding(horizontal = Spacing.screenEdge),
            )
        }
    }
}

private fun DrawScope.drawBar(
    plates: List<Int>,
    firstPlate: Color,
    other: Color,
) {
    val gap = 3.dp.toPx()
    val shaft = 116.dp.toPx()
    val collar = 14.dp.toPx()
    val endSpace = 56.dp.toPx()
    val shortestSleeve = 24.dp.toPx()

    centred(other, x = 0f, width = shaft, height = 12.dp.toPx(), radius = 0f)
    centred(other, x = shaft, width = collar, height = 44.dp.toPx(), radius = collar / 2)

    var x = shaft + collar + gap
    val sizes = plates.map(::plateSize)
    val wanted = sizes.sumOf { (it.width.toPx() + gap).toDouble() }.toFloat()
    val room = size.width - x - shortestSleeve - endSpace
    // Very heavy bars on a narrow screen: thinner plates, so that every plate can still be counted.
    val squeeze = if (wanted > room) room / wanted else 1f

    sizes.forEachIndexed { index, plate ->
        val width = plate.width.toPx() * squeeze
        centred(if (index == 0) firstPlate else other, x, width, plate.height.toPx(), radius = width / 2)
        x += width + gap * squeeze
    }

    val sleeve = 22.dp.toPx()
    val round = CornerRadius(sleeve / 2)
    drawPath(
        Path().apply {
            addRoundRect(
                RoundRect(
                    Rect(Offset(x, center.y - sleeve / 2), Size(size.width - endSpace - x, sleeve)),
                    topRight = round,
                    bottomRight = round,
                ),
            )
        },
        other,
    )
}

private fun DrawScope.centred(
    color: Color,
    x: Float,
    width: Float,
    height: Float,
    radius: Float,
) = drawRoundRect(color, Offset(x, center.y - height / 2), Size(width, height), CornerRadius(radius))

private val PlateMaxHeight: Dp = 132.dp

private fun plateSize(grams: Int): DpSize =
    when {
        grams >= 25_000 -> DpSize(34.dp, PlateMaxHeight)

        grams >= 20_000 -> DpSize(30.dp, PlateMaxHeight)

        grams >= 15_000 -> DpSize(26.dp, 112.dp)

        grams >= 10_000 -> DpSize(22.dp, 92.dp)

        // From here on the plates in pounds are a little lighter than the ones in kilograms.
        grams >= 4_500 -> DpSize(18.dp, 70.dp)

        grams >= 2_200 -> DpSize(14.dp, 54.dp)

        else -> DpSize(11.dp, 42.dp)
    }
