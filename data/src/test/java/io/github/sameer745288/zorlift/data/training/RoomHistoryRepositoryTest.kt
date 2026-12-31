package io.github.sameer745288.zorlift.data.training

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.data.database.BenchPress
import io.github.sameer745288.zorlift.data.database.Now
import io.github.sameer745288.zorlift.data.database.PushA
import io.github.sameer745288.zorlift.data.database.PushABench
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.training.ExerciseHistory
import io.github.sameer745288.zorlift.domain.training.FinishedWorkout
import io.github.sameer745288.zorlift.domain.training.LiftRecord
import io.github.sameer745288.zorlift.domain.training.LoggedSet
import io.github.sameer745288.zorlift.domain.training.SetType
import io.github.sameer745288.zorlift.domain.training.records
import kotlinx.coroutines.flow.first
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
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class RoomHistoryRepositoryTest {
    private val db = ZorliftDatabase.open(ApplicationProvider.getApplicationContext<Context>())
    private var now = Now
    private val clock =
        object : Clock() {
            override fun instant(): Instant = now

            override fun getZone(): ZoneId = ZoneOffset.UTC

            override fun withZone(zone: ZoneId) = this
        }
    private val history = RoomHistoryRepository(db, clock)
    private val workouts = RoomWorkoutRepository(db, clock) { ZoneOffset.UTC }

    @After
    fun close() = db.close()

    @Test
    fun `lists finished workouts, the latest first`() =
        runTest {
            addPushA()
            assertEquals(emptyList<FinishedWorkout>(), history.workouts.first())

            train(minutes = 49, SetType.WARMUP, SetType.WORKING, SetType.WORKING, SetType.DROP)
            workouts.finish()
            now = now.plusSeconds(2 * 24 * 3600)
            train(minutes = 30, SetType.WORKING)
            assertEquals("The open one is not history yet", 1, history.workouts.first().size)
            workouts.finish()

            val (second, first) = history.workouts.first()
            val day = LocalDate.ofInstant(Now, ZoneOffset.UTC)
            assertEquals(FinishedWorkout(first.id, PushA.name, day, minutes = 49, sets = 2, PushA.id), first)
            assertEquals(
                FinishedWorkout(second.id, PushA.name, day.plusDays(2), minutes = 30, sets = 1, PushA.id),
                second,
            )
        }

    @Test
    fun `a corrected set keeps its place and the weigh-in of that day`() =
        runTest {
            trainOnce(SetType.WARMUP, SetType.WORKING, SetType.WORKING)
            val before = checkNotNull(db.workouts().set(past().sets[1].id))

            val corrected = LoggedSet(SetType.DROP, weightGrams = 70_000, reps = 7, repsLeft = 1)
            assertTrue(history.correct(before.id, corrected))

            assertEquals(listOf(null, null, 1), past().sets.map { it.number })
            assertEquals(corrected, past().sets[1].logged)
            val after = checkNotNull(db.workouts().set(before.id))
            assertEquals(before.position, after.position)
            assertEquals(before.confirmedAt, after.confirmedAt)
            assertEquals(
                1,
                history.workouts
                    .first()
                    .single()
                    .sets,
            )
            assertFalse("A set that is gone", history.correct("nothing", corrected))
        }

    @Test
    fun `a deleted set comes back exactly as it was`() =
        runTest {
            trainOnce(SetType.WORKING, SetType.WORKING, SetType.WORKING)
            val before = history.workout(id()).first()

            val deleted = checkNotNull(history.delete(past().sets[1].id))
            assertEquals(listOf(1, 2), past().sets.map { it.number })
            assertTrue(history.putBack(deleted))
            assertEquals(before, history.workout(id()).first())
        }

    @Test
    fun `a workout goes with its last set and comes back with it`() =
        runTest {
            trainOnce(SetType.WORKING)
            val id = id()
            val before = history.workout(id).first()

            val deleted = checkNotNull(history.delete(past().sets.single().id))
            assertNull(history.workout(id).first())
            assertEquals(emptyList<FinishedWorkout>(), history.workouts.first())

            assertTrue(history.putBack(deleted))
            assertEquals(before, history.workout(id).first())
        }

    @Test
    fun `the open workout is not a past one`() =
        runTest {
            addPushA()
            train(minutes = 5, SetType.WORKING)
            assertNull(history.workout(checkNotNull(workouts.live.first()).id).first())
        }

    @Test
    fun `records follow a correction, and leave out warm-ups and the open workout`() =
        runTest {
            addPushA()
            assertNull(history.exercise(BenchPress.id).first())
            repeat(2) {
                train(minutes = 30, SetType.WARMUP, SetType.WORKING, SetType.DROP)
                workouts.finish()
                now = now.plusSeconds(7 * 24 * 3600)
            }
            train(minutes = 30, SetType.WORKING)

            val bench = checkNotNull(history.exercise(BenchPress.id).first())
            assertEquals(listOf(bench), history.exercises.first())
            assertEquals(listOf(1, 1), bench.workouts.map { it.sets.size })
            assertEquals("A tie", emptyList<LiftRecord>(), bench.records())

            val latest =
                history.workouts
                    .first()
                    .first()
                    .id
            val set = checkNotNull(history.workout(latest).first()).exercises.single().sets[1]
            history.correct(set.id, set.logged.copy(weightGrams = 75_000))
            val record = checkNotNull(history.exercise(BenchPress.id).first()).records().single()
            assertEquals(75_000, record.best.set.weightGrams)
            assertEquals(LocalDate.ofInstant(Now, ZoneOffset.UTC).plusDays(7), record.best.date)
        }

    @Test
    fun `an exercise that is in a workout twice counts as one, in the order it was done`() =
        runTest {
            addPushA()
            db.exercises().insert(BenchPress.copy(id = "squat", name = "Squat"))
            db.routines().insert(PushABench.copy(id = "squat", exerciseId = "squat", position = 1))
            db.routines().insert(PushABench.copy(id = "bench-again", position = 2))
            workouts.start(PushA.id)
            val (first, squat, again) = checkNotNull(workouts.live.first()).exercises.map { it.id }
            now = now.plusSeconds(600)
            log(again, position = 0, reps = 5)
            log(first, position = 1, reps = 7)
            log(first, position = 0, reps = 8)
            log(squat, position = 0, reps = 6)
            assertEquals(emptyList<ExerciseHistory>(), history.exercises.first())
            val open = checkNotNull(history.exercise(BenchPress.id, withOpenWorkout = true).first())
            workouts.finish()

            val (bench, other) = history.exercises.first()
            assertEquals(open, bench)
            assertEquals(
                listOf(8, 7, 5),
                bench.workouts
                    .single()
                    .sets
                    .map { it.reps },
            )
            assertEquals(
                "Squat" to listOf(6),
                other.name to
                    other.workouts
                        .single()
                        .sets
                        .map { it.reps },
            )
        }

    private suspend fun log(
        exerciseId: String,
        position: Int,
        reps: Int,
    ) = workouts.log(exerciseId, position, LoggedSet(SetType.WORKING, 60_000, reps), restSeconds = null)

    private suspend fun trainOnce(vararg sets: SetType) {
        addPushA()
        train(minutes = 30, *sets)
        workouts.finish()
    }

    private suspend fun addPushA() {
        db.exercises().insert(BenchPress)
        db.routines().insert(PushA)
        db.routines().insert(PushABench)
    }

    private suspend fun id() =
        history.workouts
            .first()
            .single()
            .id

    private suspend fun past() = checkNotNull(history.workout(id()).first()).exercises.single()

    /** The last set ends the workout. */
    private suspend fun train(
        minutes: Long,
        vararg sets: SetType,
    ) {
        workouts.start(PushA.id)
        now = now.plusSeconds(minutes * 60)
        val bench = checkNotNull(workouts.live.first()).exercises.single()
        sets.forEachIndexed { position, type ->
            workouts.log(bench.id, position, LoggedSet(type, weightGrams = 72_500, reps = 8), restSeconds = null)
        }
    }
}
