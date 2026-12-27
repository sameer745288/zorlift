package io.github.sameer745288.zorlift.domain.training

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class HistoryTest {
    @Test
    fun `a week runs from Monday to Sunday`() {
        val weeks = listOf(on("2026-12-21"), on("2026-12-20"), on("2026-12-14"), on("2026-12-13")).byWeek()

        assertEquals(listOf("2026-12-21", "2026-12-14", "2026-12-07"), weeks.map { it.monday.toString() })
        assertEquals(listOf("2026-12-20", "2026-12-14"), weeks[1].workouts.map { it.date.toString() })
        assertEquals("2026-12-20", weeks[1].sunday.toString())
    }

    @Test
    fun `a week can cross the new year`() {
        val week = listOf(on("2027-01-02"), on("2026-12-29")).byWeek().single()
        assertEquals("2026-12-28", week.monday.toString())
    }

    @Test
    fun `a week off is left out`() {
        assertEquals(2, listOf(on("2026-12-21"), on("2026-11-02")).byWeek().size)
    }

    private fun on(date: String) = FinishedWorkout(date, "Push A", LocalDate.parse(date), minutes = 50, sets = 16)
}
