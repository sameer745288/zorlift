package io.github.sameer745288.zorlift.body

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.domain.body.WeightTrend
import io.github.sameer745288.zorlift.profile.shortDate
import io.github.sameer745288.zorlift.spokenWeight
import java.time.LocalDate
import kotlin.math.max

/** Less than this fills only a part of the height, so that an ordinary day does not look like a big change. */
private const val SMALLEST_RANGE_GRAMS = 2_000

/** Dots for the weigh-ins and a line for their average. */
@Composable
internal fun WeightChart(
    weight: WeightTrend,
    today: LocalDate,
    modifier: Modifier = Modifier,
) {
    val description =
        stringResource(
            R.string.body_chart,
            spokenWeight(weight.points.first().grams, decimals = 1),
            spokenWeight(weight.points.last().grams, decimals = 1),
            shortDate(weight.points.first().date, today),
        )
    val ink = ZorliftTheme.colors.ink
    Canvas(modifier.fillMaxWidth().height(90.dp).semantics { contentDescription = description }) {
        val places = Places(weight, size, edge = 6.dp.toPx())
        weight.weighIns.forEach { drawCircle(ink.copy(alpha = 0.35f), 4.dp.toPx(), places.of(it.date, it.value)) }
        drawPath(places.line, ink, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Only the average, for a small space next to the number in words. */
@Composable
internal fun WeightLine(
    weight: WeightTrend,
    modifier: Modifier = Modifier,
) {
    val color = ZorliftTheme.colors.hi
    Canvas(modifier) {
        val places = Places(weight, size, edge = 6.dp.toPx())
        drawPath(places.line, color, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(color, 6.dp.toPx(), places.of(weight.points.last().date, weight.points.last().grams))
    }
}

/** Where the days and the weights go in a chart of this [size]. */
private class Places(
    private val weight: WeightTrend,
    private val size: Size,
    private val edge: Float,
) {
    private val firstDay =
        weight.points
            .first()
            .date
            .toEpochDay()
    private val days =
        weight.points
            .last()
            .date
            .toEpochDay() - firstDay
    private val all = weight.points.map { it.grams } + weight.weighIns.map { it.value }
    private val range = max(all.max() - all.min(), SMALLEST_RANGE_GRAMS)
    private val middle = (all.max() + all.min()) / 2

    val line: Path
        get() =
            Path().apply {
                weight.points.map { of(it.date, it.grams) }.forEachIndexed { index, point ->
                    if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
                }
            }

    fun of(
        date: LocalDate,
        grams: Int,
    ) = Offset(
        x = edge + (size.width - 2 * edge) * (date.toEpochDay() - firstDay) / days,
        y = size.height / 2 - (size.height - 2 * edge) * (grams - middle) / range,
    )
}
