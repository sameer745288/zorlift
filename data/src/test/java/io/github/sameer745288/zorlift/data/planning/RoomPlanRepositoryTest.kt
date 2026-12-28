package io.github.sameer745288.zorlift.data.planning

import android.content.Context
import androidx.room3.executeSQL
import androidx.room3.useWriterConnection
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.data.database.BenchPress
import io.github.sameer745288.zorlift.data.database.ExerciseEntity
import io.github.sameer745288.zorlift.data.database.Now
import io.github.sameer745288.zorlift.data.database.PlanDayEntity
import io.github.sameer745288.zorlift.data.database.PlanEntity
import io.github.sameer745288.zorlift.data.database.PushA
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.data.training.RoomRoutineRepository
import io.github.sameer745288.zorlift.domain.planning.Plan
import io.github.sameer745288.zorlift.domain.planning.PlanChange
import io.github.sameer745288.zorlift.domain.planning.PlannedRoutine
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.RoutineExercise
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.DayOfWeek
import java.time.Duration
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
            assertEquals(emptyList<Plan>(), plans())
            assertEquals(true, repository.start(plan))
            assertEquals(listOf(plan), plans())

            val next = plan.copy(id = "next", weeks = null)
            repository.start(next)
            assertEquals(listOf(next), plans())
            assertEquals("The old one is kept", 2, db.everyRow().plans().size)
        }

    @Test
    fun `a plan that starts later leaves the one of today until then`() =
        runTest {
            db.routines().insert(PushA)
            repository.start(plan)
            val later = plan.copy(id = "later", startDate = monday.plusWeeks(1))
            repository.start(later)
            assertEquals(listOf(plan, later), plans())

            val other = later.copy(id = "other", startDate = monday.plusWeeks(2))
            repository.start(other)
            assertEquals("Only one can wait", listOf(plan, other), plans())

            val now = plan.copy(id = "now", startDate = monday.plusDays(5))
            repository.start(now)
            assertEquals(listOf(now), plans())
        }

    @Test
    fun `a plan without days ends, and the one before it does not come back`() =
        runTest {
            db.routines().insert(PushA)
            db.plans().save(entity("old", startDate = monday.minusWeeks(1)))
            repository.start(plan.copy(startDate = monday.plusWeeks(1)))
            db.plans().save(entity(plan.id, startDate = monday))
            assertEquals(listOf("old", "plan"), plans().map { it.id })

            repository.save(plan.copy(days = emptyMap()))
            assertEquals(emptyList<Plan>(), plans())
        }

    @Test
    fun `only different days count as an edit`() =
        runTest {
            db.routines().insert(PushA)
            db.plans().save(entity(plan.id, startDate = monday))
            db.plans().insert(listOf(PlanDayEntity(plan.id, DayOfWeek.MONDAY, PushA.id)))
            val before = plans().single().changedOn
            repository.save(plan.copy(name = "New name", weeks = null))
            assertEquals("New name" to before, plans().single().let { it.name to it.changedOn })
            repository.save(plan.copy(days = mapOf(DayOfWeek.FRIDAY to push)))
            assertEquals(plan.changedOn, plans().single().changedOn)
        }

    @Test
    fun `a plan brings its new routines along, or nothing at all`() =
        runTest {
            db.exercises().insert(BenchPress)
            val routines = RoomRoutineRepository(db, Clock.fixed(Now, ZoneOffset.UTC))
            val new = Routine("new", "Full body A", listOf(BenchPress.inRoutine("new-bench")))
            val mine = plan.copy(days = mapOf(DayOfWeek.MONDAY to PlannedRoutine(new.id, new.name)))

            val missing = plan.copy(days = mine.days + (DayOfWeek.FRIDAY to PlannedRoutine("gone", "Gone")))
            assertEquals(false, repository.start(missing, listOf(new)))
            assertEquals(emptyList<Routine>(), routines.withExercises.first())

            assertEquals(true, repository.start(mine, listOf(new)))
            assertEquals(listOf(new), routines.withExercises.first())
            assertEquals(listOf(mine), plans())
        }

    private fun ExerciseEntity.inRoutine(id: String) =
        RoutineExercise(
            id = id,
            exerciseId = this.id,
            name = name,
            logType = logType,
            usesBarbell = true,
            usesWeight = true,
            muscleGroup = muscleGroup,
        )

    private suspend fun plans() = repository.schedule.first().plans

    private fun entity(
        id: String,
        startDate: LocalDate,
    ) = PlanEntity(
        id = id,
        name = id,
        startDate = startDate,
        weeks = null,
        isActive = true,
        archivedAt = null,
        createdAt = Now.minus(Duration.ofDays(9)),
        updatedAt = Now.minus(Duration.ofDays(9)),
    )

    @Test
    fun `a change belongs to one workout and survives editing the plan`() =
        runTest {
            db.routines().insert(PushA)
            repository.start(plan)
            repository.move(plan.id, monday, newDate = monday.plusDays(1))
            repository.move(plan.id, monday, newDate = monday.plusDays(2))
            val moved = listOf(PlanChange(monday, newDate = monday.plusDays(2)))
            assertEquals(moved, plans().single().changes)

            repository.save(plan.copy(days = mapOf(DayOfWeek.FRIDAY to push)))
            assertEquals(mapOf(DayOfWeek.FRIDAY to push), plans().single().days)
            assertEquals(moved, plans().single().changes)

            repository.letGo(plan.id, monday)
            assertEquals(listOf(PlanChange(monday, newDate = null)), plans().single().changes)
            repository.undoChange(plan.id, monday)
            assertEquals(emptyList<PlanChange>(), plans().single().changes)
        }

    @Test
    fun `a routine that was removed leaves a rest day`() =
        runTest {
            db.routines().insert(PushA)
            repository.start(plan)
            db.routines().archive(PushA.id, Now)
            assertEquals(emptyMap<DayOfWeek, PlannedRoutine>(), plans().single().days)
        }

    @Test
    fun `a plan that cannot be written leaves the old one in place`() =
        runTest {
            db.routines().insert(PushA)
            repository.start(plan)
            db.useWriterConnection {
                it.executeSQL(
                    "CREATE TRIGGER full_disk BEFORE INSERT ON plan_day BEGIN SELECT RAISE(ABORT, 'disk full'); END",
                )
            }
            assertEquals(false, repository.start(plan.copy(id = "next")))
            assertEquals(listOf(plan), plans())
        }
}
