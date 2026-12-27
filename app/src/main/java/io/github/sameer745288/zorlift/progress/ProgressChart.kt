package io.github.sameer745288.zorlift.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import io.github.sameer745288.zorlift.LocalUnits
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.training.BestSet
import io.github.sameer745288.zorlift.domain.training.Measure
import io.github.sameer745288.zorlift.domain.training.measure
import io.github.sameer745288.zorlift.history.currentLocale
import io.github.sameer745288.zorlift.history.format
import io.github.sameer745288.zorlift.profile.shortDate
import io.github.sameer745288.zorlift.workout.clock
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.math.floor

/** The best set of each workout as a line, with a few round numbers next to it. */
@Composable
internal fun ProgressChart(
    measure: Measure,
    best: List<BestSet>,
    today: LocalDate,
    modifier: Modifier = Modifier,
) {
    val colors = ZorliftTheme.colors
    val description =
        stringResource(
            R.string.progress_chart,
            measure.amount(best.first().value),
            measure.amount(best.last().value),
            shortDate(best.first().date, today),
        )
    val weights = LocalUnits.current.weights
    // In the unit on the screen, or the lines would not be at round numbers.
    val values =
        best.map {
            if (measure == Measure.ONE_REP_MAX) weights.numberOf(it.value.toLong(), 1).toFloat() else it.value.toFloat()
        }
    val lines = gridLines(values)
    val measurer = rememberTextMeasurer()
    val style = ZorliftType.label.copy(color = colors.mut)
    val labels = lines.map { measurer.measure(if (measure == Measure.TIME) clock(it) else it.toString(), style) }
    val locale = currentLocale()
    Column(modifier.clearAndSetSemantics { contentDescription = description }) {
        Canvas(Modifier.fillMaxWidth().height(170.dp)) {
            val dot = 8.dp.toPx()
            val room = size.width - labels.maxOf { it.size.width } - 12.dp.toPx()
            val edge = maxOf(dot, labels.first().size.height / 2f)
            val y = { value: Float ->
                size.height - edge - (size.height - 2 * edge) * (value - lines.first()) / (lines.last() - lines.first())
            }
            lines.forEachIndexed { index, line ->
                val height = y(line.toFloat())
                drawLine(colors.line, Offset(0f, height), Offset(room, height), 1.dp.toPx())
                val label = labels[index]
                drawText(label, topLeft = Offset(size.width - label.size.width, height - label.size.height / 2f))
            }
            val points =
                best.places().mapIndexed { index, place -> Offset(dot + (room - 2 * dot) * place, y(values[index])) }
            val path =
                Path().apply {
                    points.forEachIndexed { index, point ->
                        if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
                    }
                }
            drawPath(path, colors.hi, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawCircle(colors.hi, dot, points.last())
        }
        Row(Modifier.fillMaxWidth().padding(top = Spacing.xs), Arrangement.SpaceBetween) {
            listOf(best.first(), best.last()).forEach {
                Text(it.date.format("dMMM", locale), style = ZorliftType.label, color = colors.mut)
            }
        }
    }
}

/** From 0 to 1 by date. Workouts that were all on one day go next to each other. */
internal fun List<BestSet>.places(): List<Float> {
    val first = first().date
    val days = ChronoUnit.DAYS.between(first, last().date)
    return mapIndexed { index, set ->
        if (days > 0) ChronoUnit.DAYS.between(first, set.date).toFloat() / days else index.toFloat() / lastIndex
    }
}

private val Steps = listOf(1, 2, 5, 10, 20, 25, 50, 100, 200, 500, 1_000, 2_000)

/** Two to four round numbers that all the values fit between. */
internal fun gridLines(values: List<Float>): List<Int> {
    val low = values.min()
    val high = values.max()
    val step = Steps.firstOrNull { (high - low) / it <= 2 } ?: Steps.last()
    val from = floor(low / step).toInt() * step
    val to = (ceil(high / step).toInt() * step).coerceAtLeast(from + step)
    return (from..to step step).toList()
}
