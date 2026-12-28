package io.github.sameer745288.zorlift.data.training

import android.content.Context
import androidx.room3.executeSQL
import androidx.room3.useWriterConnection
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.data.database.BenchPress
import io.github.sameer745288.zorlift.data.database.Now
import io.github.sameer745288.zorlift.data.database.PushA
import io.github.sameer745288.zorlift.data.database.PushABench
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.settings.Units
import io.github.sameer745288.zorlift.domain.training.LoggedSet
import io.github.sameer745288.zorlift.domain.training.NextStep
import io.github.sameer745288.zorlift.domain.training.NextStep.Change
import io.github.sameer745288.zorlift.domain.training.Progression
import io.github.sameer745288.zorlift.domain.training.SetNumbers
import io.github.sameer745288.zorlift.domain.training.SetType
import io.github.sameer745288.zorlift.domain.training.StepAnswer
import io.github.sameer745288.zorlift.domain.training.nextNumbers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class RoomNextStepRepositoryTest {
    private val db = ZorliftDatabase.open(ApplicationProvider.getApplicationContext<Context>())
    private var now = Now
    private val clock =
        object : Clock() {
            override fun instant(): Instant = now

            override fun getZone(): ZoneId = ZoneOffset.UTC

            override fun withZone(zone: ZoneId) = this
        }
    private val workouts = RoomWorkoutRepository(db, clock)
    private val steps = RoomNextStepRepository(db, clock, flowOf(Units()))

    @After
    fun close() = db.close()

    @Test
    fun `a chosen weight is where the next workout starts`() =
        runTest {
            addPushA()
            assertNull("No workout is open", steps.afterOpenWorkout.first())
            assertEquals(72_500, steps.startWeight(PushA.id, BenchPress.id))
            train(72_500, 8, 8, 8, 8)
            val step = checkNotNull(steps.afterOpenWorkout.first()).single()
            assertEquals(Change.Weight(75_000), step.change)
            assertNull("Not finished yet", steps.after(BenchPress.id, withOpenWorkout = false).first())
            assertEquals(step, steps.after(BenchPress.id, withOpenWorkout = true).first())

            assertTrue(steps.answer(step, StepAnswer.USED))
            assertEquals(StepAnswer.USED, checkNotNull(steps.afterOpenWorkout.first()).single().answer)
            workouts.finish()
            assertEquals(step.copy(answer = StepAnswer.USED), after())
            assertEquals(75_000, steps.startWeight(PushA.id, BenchPress.id))

            workouts.start(PushA.id)
            assertEquals("Fewer reps at first", SetNumbers(75_000, 6), nextNumbers())
            log(75_000, 7)
            assertEquals(SetNumbers(75_000, 7), nextNumbers())
            workouts.finish()
            assertNull("The new workout has the last word", after())
            assertEquals(75_000, steps.startWeight(PushA.id, BenchPress.id))
        }

    @Test
    fun `staying keeps the weight, also after a change of mind`() =
        runTest {
            addPushA()
            train(80_000, 8, 8, 8, 8)
            workouts.finish()
            steps.answer(checkNotNull(after()), StepAnswer.USED)
            assertEquals(82_500, bench().startWeightGrams)
            steps.answer(checkNotNull(after()), StepAnswer.STAYED)
            assertEquals("What was lifted, not the old start", 80_000, bench().startWeightGrams)
            assertEquals(StepAnswer.STAYED, after()?.answer)
            steps.answer(checkNotNull(after()), StepAnswer.USED)
            assertEquals(82_500, bench().startWeightGrams)
        }

    @Test
    fun `one more set leaves the weight alone`() =
        runTest {
            addPushA(progression = Progression.ADD_SET)
            train(80_000, 8, 8, 8, 8)
            workouts.finish()
            val step = checkNotNull(after())
            assertEquals(Change.Sets(5), step.change)
            steps.answer(step, StepAnswer.USED)
            assertEquals(5, bench().sets)
            workouts.start(PushA.id)
            assertEquals(SetNumbers(80_000, 8), nextNumbers())
        }

    @Test
    fun `a weight that was changed by hand counts too, and an old one does not`() =
        runTest {
            addPushA()
            train(80_000, 8)
            workouts.finish()
            assertEquals("Last time was heavier than the start", 80_000, steps.startWeight(PushA.id, BenchPress.id))
            db.routines().save(listOf(bench().copy(startWeightGrams = 60_000)))
            assertEquals(60_000, steps.startWeight(PushA.id, BenchPress.id))
            workouts.start(PushA.id)
            assertEquals("Lighter, so the reps of last time", SetNumbers(60_000, 8), nextNumbers())
        }

    @Test
    fun `nothing is suggested without the routine`() =
        runTest {
            addPushA()
            train(72_500, 8, 8, 8, 8)
            workouts.finish()
            db.routines().archive(PushA.id, now)
            assertNull(after())

            now = now.plusSeconds(3_600)
            workouts.startWith(BenchPress.id, "Quick workout")
            log(72_500, 12)
            assertEquals(emptyList<NextStep>(), steps.afterOpenWorkout.first())
        }

    @Test
    fun `an answer that can not be written changes nothing`() =
        runTest {
            addPushA()
            train(72_500, 8, 8, 8, 8)
            val step = checkNotNull(steps.afterOpenWorkout.first()).single()
            db.useWriterConnection {
                it.executeSQL(
                    "CREATE TRIGGER full_disk BEFORE UPDATE ON routine_exercise BEGIN SELECT RAISE(ABORT, 'disk full'); END",
                )
            }
            assertFalse(steps.answer(step, StepAnswer.USED))
            assertEquals(listOf(step), steps.afterOpenWorkout.first())
        }

    private suspend fun addPushA(progression: Progression = Progression.ADD_WEIGHT) {
        db.exercises().insert(BenchPress)
        db.routines().insert(PushA)
        db.routines().insert(PushABench.copy(progression = progression))
    }

    /** Leaves the workout open. */
    private suspend fun train(
        grams: Int,
        vararg reps: Int,
    ) {
        workouts.start(PushA.id)
        reps.forEach { log(grams, it) }
    }

    private suspend fun log(
        grams: Int,
        reps: Int,
    ) {
        now = now.plusSeconds(180)
        val exercise = live()
        workouts.log(exercise.id, exercise.logged.size, LoggedSet(SetType.WORKING, grams, reps), restSeconds = null)
    }

    private suspend fun live() = checkNotNull(workouts.live.first()).exercises.single()

    private suspend fun nextNumbers() = live().nextNumbers()

    private suspend fun after() = steps.after(BenchPress.id, withOpenWorkout = false).first()

    private suspend fun bench() = db.routines().exercises(PushA.id).single()
}
