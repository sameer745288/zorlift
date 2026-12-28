package io.github.sameer745288.zorlift.domain.training

import io.github.sameer745288.zorlift.domain.settings.WeightUnit
import io.github.sameer745288.zorlift.domain.training.NextStep.Change
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NextStepTest {
    private val now =
        Targets(
            sets = 4,
            repsMin = 6,
            repsMax = 8,
            startWeightGrams = 72_500,
            progression = Progression.ADD_WEIGHT,
        )
    private val moreSets = now.copy(progression = Progression.ADD_SET)

    @Test
    fun `every set at the top of the range gets one step more`() {
        val step = checkNotNull(bench(8, 8, 8, 8).next())
        assertEquals(Change.Weight(75_000), step.change)
        assertEquals(listOf(4, 6, 8, 72_500), listOf(step.sets, step.repsMin, step.repsMax, step.weightGrams))
        assertEquals("More than planned is fine too", step.change, bench(9, 8, 8, 8, 8).next()?.change)
    }

    @Test
    fun `a set that fell short or was skipped changes nothing`() {
        assertNull(bench(8, 8, 7, 6).next())
        assertNull(bench(8, 8, 8).next())
        assertNull(bench().next())
        val lighter = bench(8, 8, 8, 8).let { it.copy(done = it.done.dropLast(1) + set(70_000, 8)) }
        assertNull("Not the same weight on every set", lighter.next())
    }

    @Test
    fun `without a wish there is no suggestion`() {
        assertNull(bench(8, 8, 8, 8).next(now.copy(progression = Progression.MANUAL)))
    }

    @Test
    fun `a set can be added instead, up to ten`() {
        assertEquals(Change.Sets(5), bench(8, 8, 8, 8).next(moreSets)?.change)
        val ten = bench(*IntArray(10) { 8 }).copy(sets = 10)
        assertNull(ten.next(moreSets.copy(sets = 10)))
    }

    @Test
    fun `body weight and time never get a weight`() {
        val pushUp = bench(8, 8, 8, 8).copy(logType = LogType.REPS, needsWeight = false)
        assertNull(pushUp.next())
        val without = pushUp.copy(done = List(4) { set(null, 8) }, startWeightGrams = null)
        val step = without.next(moreSets.copy(startWeightGrams = null))
        assertEquals(Change.Sets(5) to null, step?.change to step?.weightGrams)
        assertEquals(listOf(Progression.MANUAL), progressionsFor(LogType.TIME, needsWeight = true))
    }

    @Test
    fun `the step can be larger, and is round in pounds`() {
        assertEquals(Change.Weight(77_500), bench(8, 8, 8, 8).next(now.copy(weightStepGrams = 5_000))?.change)
        val pounds = WeightUnit.POUNDS
        val done = bench(8, 8, 8, 8).copy(done = List(4) { set(pounds.grams(160_00), 8) })
        assertEquals(Change.Weight(pounds.grams(165_00)), done.nextStep(now, pounds)?.change)
    }

    @Test
    fun `a routine that was edited since then has the last word`() {
        val done = bench(8, 8, 8, 8)
        assertNull(done.next(now.copy(repsMax = 10)))
        assertNull(done.next(now.copy(sets = 5)))
        assertNull(done.next(now.copy(startWeightGrams = 80_000)))
    }

    @Test
    fun `an answer stays visible until the routine says something else`() {
        val used = bench(8, 8, 8, 8).copy(answer = StepAnswer.USED)
        assertEquals(Change.Weight(75_000), used.next(now.copy(startWeightGrams = 75_000))?.change)
        assertEquals("Changed by hand", Change.Weight(80_000), used.next(now.copy(startWeightGrams = 80_000))?.change)
        assertNull(used.next(now.copy(startWeightGrams = 60_000)))
        assertEquals(StepAnswer.USED, used.next(moreSets.copy(sets = 5))?.answer)

        val stayed = bench(8, 8, 8, 8).copy(answer = StepAnswer.STAYED)
        assertEquals(StepAnswer.STAYED, stayed.next()?.answer)
        assertNull(stayed.next(now.copy(startWeightGrams = 75_000)))
    }

    @Test
    fun `an answer changes the weight or the sets, never both`() {
        val weight = checkNotNull(bench(8, 8, 8, 8).next())
        assertEquals(75_000 to 4, weight.weightAfter(StepAnswer.USED) to weight.setsAfter(StepAnswer.USED))
        assertEquals(72_500 to 4, weight.weightAfter(StepAnswer.STAYED) to weight.setsAfter(StepAnswer.STAYED))
        val sets = checkNotNull(bench(8, 8, 8, 8).next(moreSets))
        assertEquals(72_500 to 5, sets.weightAfter(StepAnswer.USED) to sets.setsAfter(StepAnswer.USED))
        assertEquals(72_500 to 4, sets.weightAfter(StepAnswer.STAYED) to sets.setsAfter(StepAnswer.STAYED))
    }

    @Test
    fun `the size of a step goes up and down in useful numbers`() {
        val kilograms = WeightUnit.KILOGRAMS
        assertEquals(3_000, kilograms.otherStep(null, isLarger = true))
        assertEquals(2_000, kilograms.otherStep(2_500, isLarger = false))
        assertEquals("Not below the smallest", 500, kilograms.otherStep(500, isLarger = false))
        val pounds = WeightUnit.POUNDS
        assertEquals("From kilograms", pounds.grams(7_50), pounds.otherStep(2_500, isLarger = true))
    }

    private fun DoneExercise.next(targets: Targets = now) = nextStep(targets, WeightUnit.KILOGRAMS)

    private fun bench(vararg reps: Int) =
        DoneExercise(
            id = "workout-bench",
            exerciseId = "bench-press",
            name = "Bench press",
            logType = LogType.WEIGHT_REPS,
            needsWeight = true,
            sets = 4,
            repsMin = 6,
            repsMax = 8,
            startWeightGrams = 72_500,
            done = reps.map { set(72_500, it) },
            answer = null,
        )

    private fun set(
        grams: Int?,
        reps: Int,
    ) = LoggedSet(SetType.WORKING, grams, reps)
}
