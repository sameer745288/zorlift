package io.github.sameer745288.zorlift.domain.training

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class RoutineTest {
    @Test
    fun `targets stay inside their limits`() {
        val targets = Targets(sets = 4, repsMin = 6, repsMax = 8, restSeconds = 150)
        assertEquals(1, targets.withSets(0).sets)
        assertEquals(10, targets.withSets(11).sets)
        assertEquals("Never above the most reps", 8, targets.withRepsMin(9).repsMin)
        assertEquals("Never below the fewest reps", 6, targets.withRepsMax(5).repsMax)
        assertEquals(1, targets.withRepsMin(0).repsMin)
        assertEquals(100, targets.withRepsMax(101).repsMax)
        assertEquals(5, targets.withSeconds(0).seconds)
        assertEquals(600, targets.withSeconds(605).seconds)
        assertEquals(0, targets.withRest(-15).restSeconds)
        assertEquals(600, targets.withRest(615).restSeconds)
        assertNull("No weight is unknown, not zero", targets.withStartWeight(0).startWeightGrams)
    }

    @Test
    fun `up next follows the order of the list`() {
        val never = listOf(routine("push"), routine("pull"), routine("legs"))
        assertEquals("push", never.upNext()?.id)
        assertEquals("legs", listOf(routine("push", 1), routine("pull", 2), routine("legs")).upNext()?.id)
        assertEquals("push", listOf(routine("push", 1), routine("pull", 2), routine("legs", 3)).upNext()?.id)
        assertEquals("push", listOf(routine("push", 5)).upNext()?.id)
        assertNull(emptyList<RoutineSummary>().upNext())
    }

    @Test
    fun `sixteen sets take about 55 minutes`() {
        assertEquals(55, estimatedMinutes(16))
        assertEquals(5, estimatedMinutes(1))
    }

    @Test
    fun `moves an item up and down`() {
        assertEquals(listOf("b", "c", "a"), listOf("a", "b", "c").moved(from = 0, to = 2))
        assertEquals(listOf("c", "a", "b"), listOf("a", "b", "c").moved(from = 2, to = 0))
    }

    private fun routine(
        id: String,
        day: Int? = null,
    ) = RoutineSummary(
        id = id,
        name = id,
        exercises = 1,
        sets = 3,
        lastDone = day?.let { LastDone(Instant.ofEpochSecond(it * 86_400L), LocalDate.of(2026, 12, it)) },
    )
}
