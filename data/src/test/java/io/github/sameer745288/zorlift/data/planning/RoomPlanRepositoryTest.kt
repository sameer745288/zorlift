package io.github.sameer745288.zorlift.data.planning

import android.content.Context
import androidx.room3.executeSQL
import androidx.room3.useWriterConnection
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.data.database.Now
import io.github.sameer745288.zorlift.data.database.PushA
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.planning.Plan
import io.github.sameer745288.zorlift.domain.planning.PlanChange
import io.github.sameer745288.zorlift.domain.planning.PlannedRoutine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class RoomPlanRepositoryTest {
    private val db = ZorliftDatabase.open(ApplicationProvider.getApplicationContext<Context>())
    private val repository = RoomPlanRepository(db, Clock.fixed(Now, ZoneOffset.UTC)) { ZoneId.of("Asia/Kolkata") }
    private val monday = LocalDate.of(2026, 12, 21)
    private val push = PlannedRoutine(PushA.id, PushA.name)

    /** Saved late on the 26th in India. */
    private val plan =
        Plan(
            id = "plan",
            name = "Push only",
            startDate = monday,
            weeks = 8,
            days = mapOf(DayOfWeek.MONDAY to push),
            changedOn = LocalDate.of(2026, 12, 26),
        )

    @After
    fun close() = db.close()

    @Test
    fun `a new plan ends the one before it`() =
        runTest {
            db.routines().insert(PushA)
            assertNull(repository.active.first())
            assertEquals(true, repository.save(plan))
            assertEquals(plan, repository.active.first())

            val next = plan.copy(id = "next", weeks = null)
            repository.save(next)
            assertEquals(next, repository.active.first())
            assertEquals("The old one is kept", 2, db.everyRow().plans().size)
        }

    @Test
    fun `a change belongs to one workout and survives editing the plan`() =
        runTest {
            db.routines().insert(PushA)
            repository.save(plan)
            repository.move(plan.id, monday, newDate = monday.plusDays(1))
            repository.move(plan.id, monday, newDate = monday.plusDays(2))
            val moved = listOf(PlanChange(monday, newDate = monday.plusDays(2)))
            assertEquals(moved, repository.active.first()?.changes)

            repository.save(plan.copy(days = mapOf(DayOfWeek.FRIDAY to push)))
            assertEquals(mapOf(DayOfWeek.FRIDAY to push), repository.active.first()?.days)
            assertEquals(moved, repository.active.first()?.changes)

            repository.letGo(plan.id, monday)
            assertEquals(listOf(PlanChange(monday, newDate = null)), repository.active.first()?.changes)
            repository.undoChange(plan.id, monday)
            assertEquals(emptyList<PlanChange>(), repository.active.first()?.changes)
        }

    @Test
    fun `a routine that was removed leaves a rest day`() =
        runTest {
            db.routines().insert(PushA)
            repository.save(plan)
            db.routines().archive(PushA.id, Now)
            assertEquals(emptyMap<DayOfWeek, PlannedRoutine>(), repository.active.first()?.days)
        }

    @Test
    fun `a plan that cannot be written leaves the old one in place`() =
        runTest {
            db.routines().insert(PushA)
            repository.save(plan)
            db.useWriterConnection {
                it.executeSQL(
                    "CREATE TRIGGER full_disk BEFORE INSERT ON plan_day BEGIN SELECT RAISE(ABORT, 'disk full'); END",
                )
            }
            assertEquals(false, repository.save(plan.copy(id = "next")))
            assertEquals(plan, repository.active.first())
        }
}
