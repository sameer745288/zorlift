package io.github.sameer745288.zorlift.progress

import io.github.sameer745288.zorlift.domain.training.BestSet
import io.github.sameer745288.zorlift.domain.training.RecordedSet
import io.github.sameer745288.zorlift.domain.training.SetType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ProgressChartTest {
    private val day = LocalDate.of(2026, 11, 7)

    @Test
    fun `lines are at round numbers around the values`() {
        assertEquals(listOf(80, 85, 90, 95), gridLines(listOf(82.3f, 85.5f, 91.8f)))
        assertEquals(listOf(12, 13), gridLines(listOf(12f, 12f)))
        assertEquals(listOf(0, 50, 100, 150), gridLines(listOf(20f, 110f)))
    }

    @Test
    fun `every value fits between two to four lines`() {
        for (low in 1..400 step 7) {
            for (range in 0..1_500 step 13) {
                val lines = gridLines(listOf(low.toFloat(), low + range + 0.3f))
                assertTrue("$low + $range: $lines", lines.size in 2..4)
                assertTrue("$low + $range: $lines", lines.first() <= low && lines.last() >= low + range + 0.3f)
            }
        }
    }

    @Test
    fun `workouts are placed by date, also when all were on one day`() {
        assertEquals(listOf(0f, 0.25f, 1f), listOf(best(0), best(7), best(28)).places())
        assertEquals(listOf(0f, 0.5f, 1f), listOf(best(0), best(0), best(0)).places())
    }

    private fun best(daysLater: Long) =
        BestSet(day.plusDays(daysLater), RecordedSet(SetType.WORKING, 70_000, 8, null), 88_667)
}
