package io.github.sameer745288.zorlift.domain.training

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class WorkoutSummaryTest {
    private val bench = exercise("bench", set(8), set(8), set(8), set(8))

    @Test
    fun `compares the reps with the last time`() {
        val last = workout(exercise("bench", set(8), set(8), set(7), set(6)), exercise("row", set(10)))
        val summary = workout(bench, exercise("press", set(9))).summary(last)

        assertEquals(listOf(ExerciseTotal("bench", 32, 29), ExerciseTotal("press", 9, null)), summary.reps)
        assertEquals("41 today and 39 last time", 2, summary.moreReps)
        assertEquals(LocalDate.of(2026, 12, 26), summary.lastDate)
        assertEquals(5, summary.sets)
    }

    @Test
    fun `the first time and fewer reps have no comment`() {
        assertNull(workout(bench).summary(last = null).moreReps)
        assertNull(
            workout(bench)
                .summary(last = null)
                .reps
                .single()
                .last,
        )
        assertNull(workout(exercise("bench", set(5))).summary(last = workout(bench)).moreReps)
        assertNull(workout(bench).summary(last = workout(bench)).moreReps)
    }

    @Test
    fun `an exercise without a working set is not in the table`() {
        val summary = workout(bench, exercise("row"), exercise("curl", set(12, SetType.WARMUP))).summary(last = null)
        assertEquals(listOf("bench"), summary.reps.map { it.name })
        assertEquals(4, summary.sets)
    }

    @Test
    fun `warm-ups add nothing and drop sets add only volume`() {
        val sets = arrayOf(set(10, SetType.WARMUP), set(8), set(6, SetType.DROP))
        val summary = workout(exercise("bench", *sets)).summary(last = null)
        assertEquals(1, summary.sets)
        assertEquals(8, summary.reps.single().today)
        assertEquals(14 * 72_500L, summary.volumeGrams)
    }

    @Test
    fun `dumbbells count for both hands`() {
        val curl = exercise("curl", set(10, weight = 12_500)).copy(perHand = true)
        assertEquals(250_000L, curl.volumeGrams())
    }

    @Test
    fun `pull-ups use the body weight of that day, or say that it is missing`() {
        val pullUp = exercise("pull-up", set(5, weight = 10_000)).copy(loadType = LoadType.BODYWEIGHT_PLUS)
        val weighed = pullUp.copy(sets = pullUp.sets.map { it.copy(bodyweightGrams = 80_000) })
        assertEquals(450_000L, weighed.volumeGrams())
        assertEquals(350_000L, weighed.copy(loadType = LoadType.ASSISTED).volumeGrams())
        assertNull(pullUp.volumeGrams())

        val summary = workout(bench, pullUp).summary(last = null)
        assertEquals(32 * 72_500L, summary.volumeGrams)
        assertEquals(listOf("pull-up"), summary.withoutVolume)
        assertEquals("A push-up has no weight to miss", 0L, pullUp.copy(loadType = LoadType.NONE).volumeGrams())
    }

    @Test
    fun `timed exercises have a table of their own, and no volume`() {
        val held = RecordedSet(SetType.WORKING, weightGrams = 24_000, reps = null, bodyweightGrams = null, seconds = 40)
        val carry = exercise("carry", held, held).copy(logType = LogType.TIME)
        val last = workout(carry.copy(sets = listOf(held)), bench)
        val summary = workout(bench, carry).summary(last)

        assertEquals(listOf(ExerciseTotal("carry", 80, 40)), summary.times)
        assertEquals(listOf(ExerciseTotal("bench", 32, 32)), summary.reps)
        assertEquals("Only the bench press", 32 * 72_500L, summary.volumeGrams)
        assertEquals(emptyList<String>(), summary.withoutVolume)
        assertNull("Seconds are not reps", summary.moreReps)
        assertEquals(6, summary.sets)
    }

    @Test
    fun `lasts from the start to the last set`() {
        assertEquals(58, workout(bench).copy(lastSetAt = Instant.EPOCH.plusSeconds(58 * 60 + 20)).minutes())
        assertEquals(1, workout(bench).copy(lastSetAt = Instant.EPOCH.plusSeconds(5)).minutes())
    }

    private fun set(
        reps: Int,
        type: SetType = SetType.WORKING,
        weight: Int = 72_500,
    ) = RecordedSet(type, weight, reps, bodyweightGrams = null)

    private fun exercise(
        id: String,
        vararg sets: RecordedSet,
    ) = RecordedExercise(id, name = id, LogType.WEIGHT_REPS, LoadType.EXTERNAL, perHand = false, sets.toList())

    private fun workout(vararg exercises: RecordedExercise) =
        WorkoutRecord(Instant.EPOCH, LocalDate.of(2026, 12, 26), Instant.EPOCH, exercises.toList())
}
