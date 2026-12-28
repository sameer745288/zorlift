package io.github.sameer745288.zorlift.domain.training

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Duration
import java.time.Instant

class LiveWorkoutTest {
    private val bench =
        LiveExercise(
            id = "bench",
            exerciseId = "bench-press",
            name = "Bench press",
            logType = LogType.WEIGHT_REPS,
            usesBarbell = true,
            usesWeight = true,
            perHand = false,
            needsWeight = true,
            plannedSets = 4,
            repsMax = 8,
            secondsTarget = null,
            restSeconds = 150,
            startWeightGrams = null,
            supersetGroup = null,
            logged = emptyList(),
            lastTime = emptyList(),
        )

    @Test
    fun `a new start counts more than last time, but only for the first set`() {
        val heavier =
            bench.copy(
                startWeightGrams = 75_000,
                hasNewStart = true,
                repsMin = 6,
                lastTime = listOf(working(72_500, 8)),
            )
        assertEquals(SetNumbers(75_000, 6), heavier.nextNumbers())
        assertEquals(SetNumbers(60_000, 8), heavier.copy(startWeightGrams = 60_000).nextNumbers())
        assertEquals(SetNumbers(72_500, 8), heavier.copy(hasNewStart = false).nextNumbers())
        assertEquals(SetNumbers(70_000, 7), heavier.copy(logged = listOf(working(70_000, 7))).nextNumbers())
    }

    @Test
    fun `the next set repeats the one before it`() {
        val exercise = bench.copy(logged = listOf(working(72_500, 7)), lastTime = listOf(working(70_000, 8)))
        assertEquals(SetNumbers(72_500, 7), exercise.nextNumbers())
    }

    @Test
    fun `the first set starts with last time`() {
        assertEquals(SetNumbers(70_000, 8), bench.copy(lastTime = listOf(working(70_000, 8))).nextNumbers())
    }

    @Test
    fun `a first time starts with the routine, then with the empty bar`() {
        assertEquals(SetNumbers(40_000, 8), bench.copy(startWeightGrams = 40_000).nextNumbers())
        assertEquals(SetNumbers(20_000, 8), bench.nextNumbers())
        assertEquals(SetNumbers(20_412, 8), bench.nextNumbers(barGrams = 20_412))
        assertEquals(SetNumbers(0, 8), bench.copy(usesBarbell = false).nextNumbers())
    }

    @Test
    fun `a timed set starts with the goal and not with the time before`() {
        val held = LoggedSet(SetType.WORKING, weightGrams = null, reps = null, seconds = 43)
        val plank = bench.copy(logType = LogType.TIME, usesWeight = false, repsMax = null, logged = listOf(held))
        assertEquals(60, plank.copy(secondsTarget = 60).nextNumbers().seconds)
        assertEquals(43, plank.nextNumbers().seconds)
    }

    @Test
    fun `warm-ups and drop sets do not use up a planned set`() {
        val exercise =
            bench.copy(
                plannedSets = 2,
                logged =
                    listOf(
                        LoggedSet(SetType.WARMUP, 40_000, 10),
                        working(72_500, 8),
                        LoggedSet(SetType.DROP, 50_000, 10),
                    ),
            )
        assertEquals(1, exercise.workingSets)
        assertEquals(false, exercise.isDone)
    }

    @Test
    fun `the last set of an exercise leads to the next one`() {
        val done = bench.copy(plannedSets = 1, logged = listOf(working(72_500, 8)))
        val press = bench.copy(id = "press")
        assertEquals("press", workout(done, press).current?.id)
        assertNull(workout(done).current)
    }

    @Test
    fun `there is no rest after the very last set`() {
        val lastSetLeft = bench.copy(plannedSets = 2, logged = listOf(working(72_500, 8)))
        assertNull(workout(lastSetLeft).restAfter(lastSetLeft, SetType.WORKING))
        assertEquals(150, workout(lastSetLeft).restAfter(lastSetLeft, SetType.WARMUP))
        assertEquals(150, workout(lastSetLeft, bench).restAfter(lastSetLeft, SetType.WORKING))
    }

    @Test
    fun `the rest is as long as the exercise before it asks for`() {
        val press = bench.copy(id = "press", restSeconds = 90)
        assertEquals(150, workout(bench, press).copy(lastLoggedId = "bench").plannedRest)
        assertNull(workout(bench, press).plannedRest)
    }

    @Test
    fun `a workout is forgotten after twelve hours without a change`() {
        val workout = workout(bench)
        assertEquals(false, workout.isForgotten(Instant.EPOCH.plus(Duration.ofHours(12))))
        assertEquals(true, workout.isForgotten(Instant.EPOCH.plus(Duration.ofHours(13))))
    }

    @Test
    fun `an exercise without a planned number of sets goes on, with a rest each time`() {
        val open = bench.copy(plannedSets = null, logged = List(9) { working(60_000, 8) })
        assertEquals(open, workout(open).current)
        assertEquals(150, workout(open).restAfter(open, SetType.WORKING))
    }

    @Test
    fun `the best set is the heaviest, and nothing is said where more weight can mean less work`() {
        val sets = listOf(working(60_000, 8), working(62_500, 6), working(62_500, 7), working(50_000, 12))
        val warmup = working(80_000, 1).copy(type = SetType.WARMUP)
        assertEquals(working(62_500, 7), bench.copy(logged = sets + warmup).best())
        assertNull(bench.copy(logged = sets, needsWeight = false).best())
        assertNull(bench.copy(logged = listOf(warmup)).best())
    }

    private fun working(
        grams: Int,
        reps: Int,
    ) = LoggedSet(SetType.WORKING, grams, reps)

    private fun workout(vararg exercises: LiveExercise) =
        LiveWorkout(
            "w",
            "push-a",
            "Push A",
            Instant.EPOCH,
            Instant.EPOCH,
            null,
            lastLoggedId = null,
            exercises.toList(),
        )
}
