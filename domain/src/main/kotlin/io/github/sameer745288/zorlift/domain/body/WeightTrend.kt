package io.github.sameer745288.zorlift.domain.body

import java.time.LocalDate
import kotlin.math.roundToInt

private const val AVERAGE_DAYS = 7L
private const val CHART_DAYS = 30L

/** Shown with one decimal, so changes are counted between rounded numbers. Otherwise they would not add up. */
private const val SHOWN_GRAMS = 100

data class TrendPoint(
    val date: LocalDate,
    /** The average of this day and the six before it. One day of water or salt says little by itself. */
    val grams: Int,
)

data class WeightTrend(
    val grams: Int,
    /** Null when [grams] is the average of the last seven days, and otherwise the day of that one weigh-in. */
    val weighedOn: LocalDate?,
    /** Weigh-ins of the last thirty days. */
    val weighIns: List<BodyEntry>,
    /** The same days as [weighIns]. */
    val points: List<TrendPoint>,
) {
    /** From the first point to [grams]. Null when there is only one, or when [grams] is not an average. */
    val change: Int? get() = if (points.size < 2 || weighedOn != null) null else grams - points.first().grams
}

/** Null when there is no weigh-in yet. Expects the oldest entry first. */
fun List<BodyEntry>.weightTrend(today: LocalDate): WeightTrend? {
    val all = filter { it.kind == MeasurementKind.WEIGHT }
    val last = all.lastOrNull() ?: return null
    val recent = all.filter { it.date > today.minusDays(CHART_DAYS) }
    val isAverage = all.size > 1 && last.date > today.minusDays(AVERAGE_DAYS)
    return WeightTrend(
        grams = if (isAverage) all.averageOn(today) else last.value,
        weighedOn = last.date.takeIf { !isAverage },
        weighIns = recent,
        points = recent.map { TrendPoint(it.date, all.averageOn(it.date)) },
    )
}

private fun List<BodyEntry>.averageOn(date: LocalDate): Int {
    val week = filter { it.date <= date && it.date > date.minusDays(AVERAGE_DAYS) }
    return (week.map { it.value }.average() / SHOWN_GRAMS).roundToInt() * SHOWN_GRAMS
}

data class MeasurementChange(
    val kind: MeasurementKind,
    val value: Int,
    /** Null when there is only one entry. */
    val change: Int?,
    /** The day of the first entry. */
    val since: LocalDate,
)

/** Everything but the weight, in a fixed order. Leaves out what was never measured. */
fun List<BodyEntry>.measurementChanges(): List<MeasurementChange> =
    (MeasurementKind.entries - MeasurementKind.WEIGHT).mapNotNull { kind ->
        val entries = filter { it.kind == kind }
        val first = entries.firstOrNull() ?: return@mapNotNull null
        val last = entries.last()
        MeasurementChange(kind, last.value, (last.value - first.value).takeIf { entries.size > 1 }, first.date)
    }
