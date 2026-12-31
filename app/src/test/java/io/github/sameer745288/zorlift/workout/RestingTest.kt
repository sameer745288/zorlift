package io.github.sameer745288.zorlift.workout

import io.github.sameer745288.zorlift.domain.training.LoggedSet
import io.github.sameer745288.zorlift.domain.training.SetType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class RestingTest {
    @Test
    fun `a goal that was passed is a step back`() {
        assertTrue(resting(last = reps(22)).isPastAim)
        assertFalse(resting(last = reps(20)).isPastAim)
        assertFalse(resting(last = null).isPastAim)
    }

    @Test
    fun `with more weight the goal counts again`() {
        val last = reps(22).copy(weightGrams = 70_000)
        assertTrue(resting(last, nextWeightGrams = 70_000).isPastAim)
        assertFalse(resting(last, nextWeightGrams = 72_500).isPastAim)
    }

    @Test
    fun `a time can pass its goal too`() {
        val last = LoggedSet(SetType.WORKING, weightGrams = null, reps = null, seconds = 50)
        assertTrue(resting(last).copy(aimReps = null, aimSeconds = 45).isPastAim)
        assertFalse(resting(last).copy(aimReps = null, aimSeconds = 60).isPastAim)
    }

    private fun reps(reps: Int) = LoggedSet(SetType.WORKING, weightGrams = null, reps = reps)

    private fun resting(
        last: LoggedSet?,
        nextWeightGrams: Int? = null,
    ) = LiveWorkoutState.Resting(
        endsAt = Instant.EPOCH,
        secondsLeft = 60,
        totalSeconds = 60,
        nextExercise = "Squat",
        nextWeightGrams = nextWeightGrams,
        nextSet = 2,
        plannedSets = 3,
        last = last,
        aimReps = 20,
        aimSeconds = null,
    )
}
