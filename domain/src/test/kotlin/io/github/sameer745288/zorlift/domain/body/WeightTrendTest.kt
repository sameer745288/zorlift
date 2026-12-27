package io.github.sameer745288.zorlift.domain.body

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class WeightTrendTest {
    private val today = LocalDate.of(2026, 12, 27)

    @Test
    fun `shows the average of the last seven days`() {
        val trend = checkNotNull(listOf(weight(20, 90_000), weight(6, 71_000), weight(0, 71_500)).weightTrend(today))
        assertEquals("71.25 is shown as 71.3", 71_300, trend.grams)
        assertNull(trend.weighedOn)
    }

    @Test
    fun `an old weigh-in keeps its date instead of passing for an average`() {
        val trend = checkNotNull(listOf(weight(50, 70_000), weight(7, 71_250)).weightTrend(today))
        assertEquals(71_250, trend.grams)
        assertEquals(today.minusDays(7), trend.weighedOn)
        assertNull("One point is no change", trend.change)
    }

    @Test
    fun `one weigh-in is not an average`() {
        assertEquals(today, listOf(weight(0, 71_250)).weightTrend(today)?.weighedOn)
    }

    @Test
    fun `the change goes from the first point to the last`() {
        val entries = listOf(weight(31, 60_000), weight(29, 70_840), weight(10, 71_000), weight(0, 71_440))
        val trend = checkNotNull(entries.weightTrend(today))
        assertEquals(listOf(29L, 10L, 0L), trend.weighIns.map { today.toEpochDay() - it.date.toEpochDay() })
        assertEquals("The first point still averages the week before it", 65_400, trend.points.first().grams)
        assertEquals(71_400 - 65_400, trend.change)
    }

    @Test
    fun `there is no trend without a weigh-in`() {
        assertNull(emptyList<BodyEntry>().weightTrend(today))
        assertNull(listOf(waist(0, 810)).weightTrend(today))
    }

    @Test
    fun `a measurement changes from its own first entry`() {
        val changes = listOf(waist(30, 810), weight(20, 71_000), waist(10, 820), waist(0, 805)).measurementChanges()
        assertEquals(listOf(MeasurementChange(MeasurementKind.WAIST, 805, -5, today.minusDays(30))), changes)
        assertNull(listOf(waist(0, 810)).measurementChanges().single().change)
    }

    private fun weight(
        daysAgo: Long,
        grams: Int,
    ) = BodyEntry(MeasurementKind.WEIGHT, grams, today.minusDays(daysAgo))

    private fun waist(
        daysAgo: Long,
        millimetres: Int,
    ) = BodyEntry(MeasurementKind.WAIST, millimetres, today.minusDays(daysAgo))
}
