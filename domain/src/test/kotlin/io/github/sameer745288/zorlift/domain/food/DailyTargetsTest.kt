package io.github.sameer745288.zorlift.domain.food

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DailyTargetsTest {
    @Test
    fun `carbs are what protein and fat leave`() {
        val targets = DailyTargets(kcal = 2_000, proteinGrams = 100, fatGrams = 60)
        assertEquals("1,060 kcal are 265 g", 265, targets.carbsGrams)
        assertNull("Unknown is not zero", targets.copy(fatGrams = null).carbsGrams)
        assertNull(targets.copy(kcal = null).carbsGrams)
    }

    @Test
    fun `more protein and fat than calories is pointed out`() {
        val full = DailyTargets(kcal = 1_300, proteinGrams = 100, fatGrams = 100)
        assertFalse(full.isOverfull)
        assertEquals(0, full.carbsGrams)
        assertTrue(full.copy(proteinGrams = 105).isOverfull)
        assertEquals(0, full.copy(proteinGrams = 105).carbsGrams)
        assertFalse("Nothing to compare with", full.copy(kcal = null).isOverfull)
    }

    @Test
    fun `a day keeps the targets it had`() {
        val first = DailyTargets(kcal = 2_750)
        val second = DailyTargets(kcal = 2_600)
        val all =
            listOf(DatedTargets(day(10), first), DatedTargets(day(20), second), DatedTargets(day(25), DailyTargets()))
        assertNull(all.on(day(9)))
        assertEquals(first, all.on(day(10)))
        assertEquals(first, all.on(day(19)))
        assertEquals(second, all.on(day(24)))
        assertNull("Taken away again", all.on(day(25)))
    }

    private fun day(day: Int) = LocalDate.of(2026, 12, day)
}
