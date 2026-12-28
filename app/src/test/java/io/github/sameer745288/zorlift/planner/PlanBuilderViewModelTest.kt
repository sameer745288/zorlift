package io.github.sameer745288.zorlift.planner

import androidx.lifecycle.SavedStateHandle
import io.github.sameer745288.zorlift.domain.planning.Plan
import io.github.sameer745288.zorlift.domain.planning.PlannedRoutine
import io.github.sameer745288.zorlift.domain.planning.ReadyPlan
import io.github.sameer745288.zorlift.domain.planning.Schedule
import io.github.sameer745288.zorlift.domain.settings.TrainingTime
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.MuscleGroup
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.RoutineExercise
import io.github.sameer745288.zorlift.domain.training.RoutineRepository
import io.github.sameer745288.zorlift.domain.training.RoutineSummary
import io.github.sameer745288.zorlift.domain.training.Targets
import io.github.sameer745288.zorlift.profile.FakeSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class PlanBuilderViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val monday = LocalDate.of(2026, 12, 21)
    private val saturday = monday.plusDays(5)
    private var today = saturday
    private val push = routine("push", MuscleGroup.CHEST)
    private val pull = routine("pull", MuscleGroup.BACK)
    private val stored = MutableStateFlow(listOf(push, pull))
    private val current =
        Plan(
            id = "now",
            name = "Push only",
            startDate = monday.minusWeeks(2),
            weeks = null,
            days = mapOf(DayOfWeek.MONDAY to PlannedRoutine("push", "push")),
        )
    private val plans = FakePlanRepository()
    private val saved = SavedStateHandle()
    private val settings = FakeSettingsRepository()
    private val ready =
        ReadyPlan(
            id = "ready",
            name = "Push and pull",
            remark = null,
            days = mapOf(DayOfWeek.TUESDAY to push, DayOfWeek.THURSDAY to pull, DayOfWeek.SATURDAY to push),
            requires = emptySet(),
        )
    private val routines =
        object : RoutineRepository {
            override val all =
                stored.map { all -> all.map { RoutineSummary(it.id, it.name, it.exercises.size, it.sets, null) } }

            override val withExercises = stored

            override suspend fun byId(id: String) = stored.value.find { it.id == id }

            override suspend fun save(routine: Routine): Boolean {
                if (!plans.isFull) stored.value = stored.value.filter { it.id != routine.id } + routine
                return !plans.isFull
            }

            override suspend fun remove(id: String) {
                stored.value = stored.value.filter { it.id != id }
            }

            override suspend fun reorder(ids: List<String>) = error("Not used here")
        }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a new plan starts next Monday, after the one of today`() =
        runTest(dispatcher) {
            plans.plan = current
            val viewModel = open()
            assertEquals("Today is open", DayOfWeek.SATURDAY, viewModel.now().day)
            assertFalse(viewModel.now().canSave)
            assertFalse(viewModel.now().isChanged)

            viewModel.choose("pull")
            viewModel.open(DayOfWeek.WEDNESDAY)
            viewModel.choose("push")
            runCurrent()
            assertEquals(2 to 6, viewModel.now().check.let { it.trainingDays to it.sets })
            assertEquals("Push only", viewModel.now().timing.ends)

            viewModel.save(nameWhenEmpty = "My plan")
            viewModel.save(nameWhenEmpty = "My plan")
            runCurrent()
            assertTrue(viewModel.now().isDone)
            assertEquals(1, plans.saves)
            val plan = checkNotNull(plans.plan)
            assertEquals("My plan" to monday.plusWeeks(1), plan.name to plan.startDate)
            assertEquals(setOf(DayOfWeek.WEDNESDAY, DayOfWeek.SATURDAY), plan.days.keys)
            assertNull(plan.weeks)
        }

    @Test
    fun `a plan can start on another day and end by itself`() =
        runTest(dispatcher) {
            val viewModel = open()
            viewModel.startOn(saturday)
            viewModel.keepGoing(viewModel.now().timing.offeredWeeks)
            runCurrent()
            assertEquals(saturday.plusWeeks(8).minusDays(1), viewModel.now().timing.lastDay)

            // The draft waited for two days.
            today = monday.plusWeeks(1)
            val later = open(SavedStateHandle(mapOf("draft" to saved["draft"])))
            assertEquals("Never in the past", today, later.now().timing.startsOn)
            assertNull("Today is Monday", later.now().timing.nextMonday)
        }

    @Test
    fun `a running plan keeps its start, and eight weeks count from now`() =
        runTest(dispatcher) {
            plans.plan = current
            val viewModel = open("now")
            assertFalse(viewModel.now().timing.canMoveStart)
            assertFalse(viewModel.now().isChanged)
            assertEquals(10 to 8, viewModel.now().timing.let { it.offeredWeeks to it.offeredFromNow })
            assertNull(viewModel.now().timing.ends)

            viewModel.rename(" New name ")
            viewModel.open(DayOfWeek.MONDAY)
            viewModel.choose(null)
            runCurrent()
            assertTrue("Without days it ends", viewModel.now().canSave)
            plans.isFull = true
            viewModel.save("My plan")
            runCurrent()
            assertTrue(viewModel.now().saveFailed)
            plans.isFull = false
            viewModel.save("My plan")
            runCurrent()
            assertEquals(current.copy(name = "New name", days = emptyMap()), plans.plan)
        }

    @Test
    fun `an untouched plan is not written`() =
        runTest(dispatcher) {
            plans.plan = current
            val viewModel = open("now")
            viewModel.save("My plan")
            runCurrent()
            assertTrue(viewModel.now().isDone)
            assertEquals(0, plans.saves)
        }

    @Test
    fun `a plan that waits can still move, and a newer one says that it takes its place`() =
        runTest(dispatcher) {
            val waiting = current.copy(id = "later", name = "Later", startDate = monday.plusWeeks(2))
            plans.schedule.value = Schedule(listOf(current, waiting))
            assertEquals("Later", open().now().timing.replaces)

            val viewModel = open("later", SavedStateHandle())
            assertTrue(viewModel.now().timing.canMoveStart)
            assertNull(viewModel.now().timing.replaces)
            assertEquals("Push only", viewModel.now().timing.ends)
        }

    @Test
    fun `a new routine goes to the day it was made for`() =
        runTest(dispatcher) {
            val viewModel = open()
            viewModel.open(DayOfWeek.FRIDAY)
            runCurrent()
            viewModel.waitForNewRoutine()
            stored.value += routine("legs", MuscleGroup.LEGS)
            runCurrent()
            assertEquals("legs", viewModel.now().days[DayOfWeek.FRIDAY]?.id)

            viewModel.waitForNewRoutine()
            viewModel.open(DayOfWeek.SUNDAY)
            stored.value += routine("arms", MuscleGroup.ARMS)
            runCurrent()
            assertNull("The user went on to another day", viewModel.now().days[DayOfWeek.SUNDAY])
        }

    @Test
    fun `a look at a ready plan leaves nothing behind`() =
        runTest(dispatcher) {
            val viewModel = open(readyPlanId = "ready")
            val state = viewModel.now()
            assertEquals("Push and pull", state.name)
            assertEquals("The user has routines with these names", listOf("push 2", "pull 2"), state.copies())
            assertEquals("The first one of the week is open", DayOfWeek.TUESDAY, state.day)
            assertEquals(3, state.check.trainingDays)
            assertFalse(state.isChanged)
            assertEquals(listOf(push, pull), stored.value)

            // The routine editor needs a saved one.
            assertTrue(viewModel.saveCopy(checkNotNull(state.days[DayOfWeek.TUESDAY]).id))
            assertFalse("The user only looked", viewModel.now().isChanged)
            assertEquals(state.copies(), viewModel.now().copies())
            assertEquals(3, stored.value.size)
            viewModel.discardCopies()
            runCurrent()
            assertEquals(listOf(push, pull), stored.value)
        }

    @Test
    fun `a ready plan is saved with the routines that it uses`() =
        runTest(dispatcher) {
            val viewModel = open(readyPlanId = "ready")
            val copy = checkNotNull(viewModel.now().days[DayOfWeek.TUESDAY])
            viewModel.saveCopy(copy.id)
            val changed = copy.copy(exercises = copy.exercises.map { it.copy(targets = it.targets.withSets(5)) })
            routines.save(changed)
            assertTrue(viewModel.now().isChanged)
            assertEquals("On both days", 5 + 3 + 5, viewModel.now().check.sets)

            viewModel.open(DayOfWeek.WEDNESDAY)
            viewModel.choose("pull")
            viewModel.now()
            plans.isFull = true
            viewModel.save("My plan")
            assertTrue(viewModel.now().saveFailed)
            plans.isFull = false
            viewModel.save("My plan")
            assertTrue(viewModel.now().isDone)
            assertEquals("The other one is saved already", listOf("pull 2"), plans.newRoutines.map { it.name })
            assertEquals("Push and pull", plans.plan?.name)
            assertEquals(
                listOf("push 2", "pull", "pull 2", "push 2"),
                plans.plan
                    ?.days
                    ?.toSortedMap()
                    ?.values
                    ?.map { it.name },
            )
        }

    @Test
    fun `a copy that no day uses is not saved, and one that cannot be saved does not open`() =
        runTest(dispatcher) {
            val viewModel = open(readyPlanId = "ready")
            val state = viewModel.now()
            plans.isFull = true
            assertFalse(viewModel.saveCopy(checkNotNull(state.days[DayOfWeek.TUESDAY]).id))
            assertTrue(viewModel.now().saveFailed)

            plans.isFull = false
            viewModel.open(DayOfWeek.THURSDAY)
            viewModel.choose(null)
            viewModel.now()
            viewModel.save("My plan")
            runCurrent()
            assertEquals(listOf("push 2"), plans.newRoutines.map { it.name })
        }

    @Test
    fun `a ready plan has fewer sets when there is less time, also after Android closed the app`() =
        runTest(dispatcher) {
            val long = push.copy(exercises = List(6) { push.exercises.single().copy(id = "$it") })
            settings.trainingTime.value = TrainingTime(minutes = 45)
            val plan = ready.copy(days = mapOf(DayOfWeek.MONDAY to long))
            assertEquals(12, open(readyPlanId = "ready", ready = plan).now().check.sets)
            val reopened = open(handle = SavedStateHandle(mapOf("draft" to saved["draft"])), readyPlanId = "ready")
            assertEquals("The copy from before", 12, reopened.now().check.sets)
        }

    @Test
    fun `workouts that take longer than the user has are pointed out`() =
        runTest(dispatcher) {
            stored.value += push.copy(id = "long", exercises = List(4) { push.exercises.single().copy(id = "$it") })
            settings.trainingTime.value = TrainingTime(minutes = 30)
            val viewModel = open()
            viewModel.choose("push")
            viewModel.open(DayOfWeek.SUNDAY)
            viewModel.choose("long")
            assertEquals(
                listOf("long"),
                viewModel
                    .now()
                    .check.tooLong
                    .map { it.id },
            )
            assertEquals(30, viewModel.now().minutes)
        }

    private fun PlanBuilderState.copies() = routines.filter { it.id !in setOf("push", "pull") }.map { it.name }

    private fun TestScope.open(handle: SavedStateHandle): PlanBuilderViewModel = open(null, handle)

    private fun TestScope.open(
        planId: String? = null,
        handle: SavedStateHandle = saved,
        readyPlanId: String? = null,
        ready: ReadyPlan = this@PlanBuilderViewModelTest.ready,
    ): PlanBuilderViewModel {
        val zone = ZoneId.systemDefault()
        val clock = Clock.fixed(today.atTime(12, 0).atZone(zone).toInstant(), zone)
        val copy = CopyReadyPlan(FakeReadyPlanRepository(ready), routines, settings)
        val viewModel = PlanBuilderViewModel(planId, readyPlanId, plans, routines, settings, copy, clock, handle)
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }

    private fun PlanBuilderViewModel.now(): PlanBuilderState {
        dispatcher.scheduler.runCurrent()
        return checkNotNull(state.value)
    }

    private fun routine(
        name: String,
        group: MuscleGroup,
    ) = Routine(
        id = name,
        name = name,
        exercises =
            listOf(RoutineExercise("$name-1", name, name, LogType.WEIGHT_REPS, false, true, group, Targets(sets = 3))),
    )
}
