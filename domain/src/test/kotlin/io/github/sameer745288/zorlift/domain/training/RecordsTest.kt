package io.github.sameer745288.zorlift.domain.training

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class RecordsTest {
    private val start = LocalDate.of(2026, 11, 7)

    @Test
    fun `72_5 kg for 8 reps is about 92 kg for one`() {
        assertEquals(91_833, estimatedOneRepMax(72_500, 8))
    }

    @Test
    fun `one rep gives the weight itself, and more than 12 give no estimate`() {
        assertEquals(100_000, estimatedOneRepMax(100_000, 1))
        assertEquals(70_000, estimatedOneRepMax(50_000, 12))
        assertNull(estimatedOneRepMax(50_000, 13))
        assertNull(estimatedOneRepMax(50_000, 0))
        assertNull(estimatedOneRepMax(0, 8))
    }

    @Test
    fun `a workout counts by its best set`() {
        val bench = bench(listOf(lift(70, 8), lift(72.5, 8), lift(72.5, 6)))
        assertEquals(listOf(BestSet(start, lift(72.5, 8), 91_833)), bench.bestSets())
    }

    @Test
    fun `the first workout is a start and not a record`() {
        assertEquals(emptyList<LiftRecord>(), bench(listOf(lift(70, 8), lift(75, 8))).records())
    }

    @Test
    fun `a record beats everything before it, and a tie does not`() {
        val bench = bench(listOf(lift(70, 8)), listOf(lift(72.5, 8)), listOf(lift(72.5, 8)), listOf(lift(60, 8)))
        assertEquals(listOf(start.plusDays(7)), bench.records().map { it.best.date })
    }

    @Test
    fun `fewer reps with more weight can be a record`() {
        assertEquals(1, bench(listOf(lift(70, 8)), listOf(lift(80, 5))).records().size)
        assertEquals(0, bench(listOf(lift(70, 8)), listOf(lift(75, 4))).records().size)
    }

    @Test
    fun `without the best set the one before it is the record again`() {
        val all = bench(listOf(lift(70, 8)), listOf(lift(72.5, 8)), listOf(lift(90, 8)))
        assertEquals(
            lift(90, 8),
            all
                .records()
                .last()
                .best.set,
        )
        val corrected = all.copy(workouts = all.workouts.dropLast(1))
        assertEquals(
            lift(72.5, 8),
            corrected
                .records()
                .last()
                .best.set,
        )
    }

    @Test
    fun `a weight that is only lifted for many reps has no record`() {
        val raises = bench(listOf(lift(8, 20)), listOf(lift(10, 20)))
        assertNull(raises.measure)
        assertEquals(emptyList<LiftRecord>(), raises.records())
    }

    @Test
    fun `a pull-up counts the body, once its weight is known`() {
        val unknown = pullUps(listOf(pullUp(8, body = null)), listOf(pullUp(10, body = null)))
        assertEquals(Measure.REPS, unknown.measure)
        assertEquals(
            10,
            unknown
                .records()
                .single()
                .best.value,
        )

        val known = pullUps(listOf(pullUp(10, body = null)), listOf(pullUp(6, 70)), listOf(pullUp(6, 70, added = 5)))
        assertEquals(Measure.ONE_REP_MAX, known.measure)
        assertEquals(listOf(84_000, 90_000), known.bestSets().map { it.value })
    }

    @Test
    fun `help from a machine makes a pull-up lighter`() {
        val assisted =
            pullUps(listOf(pullUp(6, 70, added = 30)), listOf(pullUp(6, 70, added = 20)))
                .copy(loadType = LoadType.ASSISTED)
        assertEquals(listOf(48_000, 60_000), assisted.bestSets().map { it.value })
    }

    @Test
    fun `a hold is compared by time, and a push-up by reps`() {
        val plank = history(LogType.TIME, LoadType.NONE, listOf(hold(40), hold(60)), listOf(hold(75)))
        assertEquals(
            75,
            plank
                .records()
                .single()
                .best.value,
        )
        val pushUps = history(LogType.REPS, LoadType.NONE, listOf(reps(20)), listOf(reps(25)))
        assertEquals(
            25,
            pushUps
                .records()
                .single()
                .best.value,
        )
    }

    @Test
    fun `weeks in a row wait for this week to end`() {
        val today = LocalDate.of(2026, 12, 30)
        val thisWeek = workout(today)
        val lastWeek = workout(today.minusWeeks(1))
        val before = workout(today.minusWeeks(2))
        assertEquals(0, emptyList<FinishedWorkout>().weeksInARow(today))
        assertEquals(3, listOf(thisWeek, lastWeek, lastWeek, before).weeksInARow(today))
        assertEquals(2, listOf(lastWeek, before).weeksInARow(today))
        assertEquals(1, listOf(thisWeek, before).weeksInARow(today))
        assertEquals(0, listOf(before).weeksInARow(today))
    }

    private fun bench(vararg workouts: List<RecordedSet>) = history(LogType.WEIGHT_REPS, LoadType.EXTERNAL, *workouts)

    private fun pullUps(vararg workouts: List<RecordedSet>) =
        history(LogType.WEIGHT_REPS, LoadType.BODYWEIGHT_PLUS, *workouts)

    /** One workout a week. */
    private fun history(
        logType: LogType,
        loadType: LoadType,
        vararg workouts: List<RecordedSet>,
    ) = ExerciseHistory(
        exerciseId = "e",
        name = "Exercise",
        logType = logType,
        loadType = loadType,
        workouts = workouts.mapIndexed { week, sets -> ExerciseWorkout("w$week", start.plusDays(7L * week), sets) },
    )

    private fun lift(
        kilograms: Number,
        reps: Int,
    ) = RecordedSet(SetType.WORKING, (kilograms.toDouble() * 1_000).toInt(), reps, bodyweightGrams = 70_000)

    private fun pullUp(
        reps: Int,
        body: Int?,
        added: Int = 0,
    ) = RecordedSet(SetType.WORKING, added * 1_000, reps, body?.times(1_000))

    private fun hold(seconds: Int) = RecordedSet(SetType.WORKING, null, null, null, seconds)

    private fun reps(count: Int) = RecordedSet(SetType.WORKING, null, count, null)

    private fun workout(date: LocalDate) = FinishedWorkout("w", "Push A", date, minutes = 50, sets = 16)
}
