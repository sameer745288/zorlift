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
import io.github.sameer745288.zorlift.domain.training.ExerciseTotal
import io.github.sameer745288.zorlift.domain.training.LiveExercise
import io.github.sameer745288.zorlift.domain.training.LoadType
import io.github.sameer745288.zorlift.domain.training.LogResult
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.LoggedSet
import io.github.sameer745288.zorlift.domain.training.SetType
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Duration
import java.time.ZoneId
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class RoomWorkoutRepositoryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var db = ZorliftDatabase.open(context)
    private val clock = Clock.fixed(Now, ZoneOffset.UTC)
    private var repository = repository()
    private val set = LoggedSet(SetType.WORKING, weightGrams = 72_500, reps = 8, repsLeft = 2)

    @After
    fun close() = db.close()

    @Test
    fun `starting copies the targets of the routine`() =
        runTest {
            startPushA()
            db.useWriterConnection { it.executeSQL("UPDATE routine_exercise SET sets = 1, reps_max = 1") }

            val bench = bench()
            assertEquals("Bench press", bench.name)
            assertEquals(4, bench.plannedSets)
            assertEquals(8, bench.repsMax)
            assertEquals(true, bench.usesBarbell)
        }

    @Test
    fun `a set and its rest are saved together and survive the app closing`() =
        runTest {
            startPushA()
            assertEquals(LogResult.Logged, repository.log(bench().id, position = 0, set, restSeconds = 150))

            db.close()
            db = ZorliftDatabase.open(context)
            repository = repository()

            assertEquals(listOf(set), bench().logged)
            assertEquals(Now.plusSeconds(150), repository.live.first()?.restEndsAt)
            assertEquals(150, repository.live.first()?.plannedRest)
        }

    @Test
    fun `two taps at the same moment log one set`() =
        runTest {
            startPushA()
            val id = bench().id
            val results = List(2) { async { repository.log(id, position = 0, set, restSeconds = 150) } }.awaitAll()

            assertEquals(setOf(LogResult.Logged, LogResult.AlreadyLogged), results.toSet())
            assertEquals(listOf(set), bench().logged)
        }

    @Test
    fun `a set that cannot be written is reported and starts no rest`() =
        runTest {
            startPushA()
            db.useWriterConnection {
                it.executeSQL(
                    "CREATE TRIGGER full_disk BEFORE INSERT ON set_entry BEGIN SELECT RAISE(ABORT, 'disk full'); END",
                )
            }
            assertEquals(LogResult.NotSaved, repository.log(bench().id, position = 0, set, restSeconds = 150))
            assertNull(repository.live.first()?.restEndsAt)
        }

    @Test
    fun `a timed set keeps its seconds and has no reps`() =
        runTest {
            db.exercises().insert(BenchPress.copy(logType = LogType.TIME, loadType = LoadType.NONE))
            db.routines().insert(PushA)
            db.routines().insert(PushABench.copy(repsMin = null, repsMax = null, secondsTarget = 60))
            repository.start(PushA.id)
            assertEquals(60, bench().secondsTarget)
            assertEquals(false, bench().usesWeight)

            val held = LoggedSet(SetType.WORKING, weightGrams = null, reps = null, seconds = 64)
            repository.log(bench().id, position = 0, held, restSeconds = null)
            assertEquals(listOf(held), bench().logged)
        }

    @Test
    fun `last time is the latest finished workout, without warm-ups`() =
        runTest {
            startPushA()
            assertEquals(emptyList<LoggedSet>(), bench().lastTime)
            repository.log(bench().id, position = 0, set.copy(type = SetType.WARMUP), restSeconds = null)
            repository.log(bench().id, position = 1, set, restSeconds = null)
            repository.finish()
            assertNull(repository.live.firstOrNull())

            repository.start(PushA.id)
            assertEquals(listOf(set), bench().lastTime)
            assertEquals(emptyList<LoggedSet>(), bench().logged)
        }

    @Test
    fun `a workout without a set leaves nothing behind`() =
        runTest {
            startPushA()
            val id = checkNotNull(repository.live.first()).id
            repository.finish()
            assertNull(db.workouts().session(id))
        }

    @Test
    fun `a forgotten workout ends with its last set`() =
        runTest {
            startPushA()
            val id = checkNotNull(repository.live.first()).id
            repository.log(bench().id, position = 0, set, restSeconds = 150)
            repository = RoomWorkoutRepository(db, Clock.offset(clock, Duration.ofHours(14)))
            repository.finish()
            assertEquals(Now, db.workouts().session(id)?.endedAt)
        }

    @Test
    fun `the summary compares with the same routine and changes nothing`() =
        runTest {
            assertNull(repository.summary())
            startPushA()
            repository.log(bench().id, position = 0, set, restSeconds = null)
            assertNull("The first time", repository.summary()?.lastDate)
            repository.finish()

            repository.start(PushA.id)
            repository.log(bench().id, position = 0, set.copy(reps = 10), restSeconds = null)
            val open = repository.live.first()
            val summary = checkNotNull(repository.summary())
            assertEquals(listOf(ExerciseTotal("Bench press", today = 10, last = 8)), summary.reps)
            assertEquals(2, summary.moreReps)
            assertEquals(725_000L, summary.volumeGrams)
            assertEquals(open, repository.live.first())
        }

    @Test
    fun `a workout that cannot be closed stays open`() =
        runTest {
            startPushA()
            repository.log(bench().id, position = 0, set, restSeconds = null)
            db.useWriterConnection {
                it.executeSQL(
                    "CREATE TRIGGER full_disk BEFORE UPDATE ON workout_session BEGIN SELECT RAISE(ABORT, 'disk full'); END",
                )
            }
            assertEquals(false, repository.finish())
            assertEquals(listOf(set), bench().logged)
        }

    @Test
    fun `starting again keeps the open workout`() =
        runTest {
            startPushA()
            val open = repository.live.first()
            repository.start(PushA.id)
            assertEquals(open, repository.live.first())
        }

    @Test
    fun `a late workout belongs to the date the user sees`() =
        runTest {
            startPushA()
            val id = checkNotNull(repository.live.first()).id
            // 18:00 UTC is 23:30 in India, and already the next day in Tokyo.
            assertEquals(
                "2026-12-26",
                db
                    .workouts()
                    .session(id)
                    ?.localDate
                    .toString(),
            )
            repository.finish()
            repository = repository(ZoneId.of("Asia/Tokyo"))
            repository.start(PushA.id)
            val second = checkNotNull(repository.live.first()).id
            assertEquals(
                "2026-12-27",
                db
                    .workouts()
                    .session(second)
                    ?.localDate
                    .toString(),
            )
        }

    private fun repository(zone: ZoneId = ZoneId.of("Asia/Kolkata")) = RoomWorkoutRepository(db, clock) { zone }

    private suspend fun startPushA() {
        db.exercises().insert(BenchPress)
        db.routines().insert(PushA)
        db.routines().insert(PushABench)
        repository.start(PushA.id)
    }

    private suspend fun bench(): LiveExercise = checkNotNull(repository.live.first()).exercises.single()
}
