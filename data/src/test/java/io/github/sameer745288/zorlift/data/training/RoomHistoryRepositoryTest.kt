package io.github.sameer745288.zorlift.data.training

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.data.database.BenchPress
import io.github.sameer745288.zorlift.data.database.Now
import io.github.sameer745288.zorlift.data.database.PushA
import io.github.sameer745288.zorlift.data.database.PushABench
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.training.FinishedWorkout
import io.github.sameer745288.zorlift.domain.training.LoggedSet
import io.github.sameer745288.zorlift.domain.training.SetType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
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
    private val history = RoomHistoryRepository(db)
    private var now = Now
    private val clock =
        object : Clock() {
            override fun instant(): Instant = now

            override fun getZone(): ZoneId = ZoneOffset.UTC

            override fun withZone(zone: ZoneId) = this
        }
    private val workouts = RoomWorkoutRepository(db, clock) { ZoneOffset.UTC }

    @After
    fun close() = db.close()

    @Test
    fun `lists finished workouts, the latest first`() =
        runTest {
            db.exercises().insert(BenchPress)
            db.routines().insert(PushA)
            db.routines().insert(PushABench)
            assertEquals(emptyList<FinishedWorkout>(), history.workouts.first())

            train(minutes = 49, SetType.WARMUP, SetType.WORKING, SetType.WORKING, SetType.DROP)
            workouts.finish()
            now = now.plusSeconds(2 * 24 * 3600)
            train(minutes = 30, SetType.WORKING)
            assertEquals("The open one is not history yet", 1, history.workouts.first().size)
            workouts.finish()

            val (second, first) = history.workouts.first()
            val day = LocalDate.ofInstant(Now, ZoneOffset.UTC)
            assertEquals(FinishedWorkout(first.id, PushA.name, day, minutes = 49, sets = 2), first)
            assertEquals(FinishedWorkout(second.id, PushA.name, day.plusDays(2), minutes = 30, sets = 1), second)
        }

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
