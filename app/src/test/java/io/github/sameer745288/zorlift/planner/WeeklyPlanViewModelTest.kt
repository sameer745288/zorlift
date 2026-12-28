package io.github.sameer745288.zorlift.planner

import androidx.lifecycle.SavedStateHandle
import io.github.sameer745288.zorlift.domain.planning.PlannedRoutine
import io.github.sameer745288.zorlift.domain.planning.ReadyPlan
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.RoutineRepository
import io.github.sameer745288.zorlift.domain.training.RoutineSummary
import io.github.sameer745288.zorlift.profile.FakeSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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
class WeeklyPlanViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val monday = LocalDate.of(2026, 12, 21)
    private val saturday = monday.plusDays(5)
    private val clock =
        Clock.fixed(saturday.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault())
    private val push = RoutineSummary("push", "Push A", exercises = 5, sets = 16, lastDone = null)
    private val pull = push.copy(id = "pull", name = "Pull A")
    private val plans = FakePlanRepository()
    private val saved = SavedStateHandle()
    private val routines =
        object : RoutineRepository {
            override val all = MutableStateFlow(listOf(push))

            override val withExercises get() = error("Not used here")

            override suspend fun byId(id: String) = error("Not used here")

            override suspend fun save(routine: Routine) = error("Not used here")

            override suspend fun remove(id: String) = error("Not used here")

            override suspend fun reorder(ids: List<String>) = error("Not used here")
        }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a new plan starts today and needs a workout`() =
        runTest(dispatcher) {
            val viewModel = open()
            assertFalse(viewModel.now().canSave)
            viewModel.give(DayOfWeek.MONDAY, "push")
            assertEquals(push, viewModel.now().days[DayOfWeek.MONDAY])
            assertNull(viewModel.now().choosing)

            plans.isFull = true
            viewModel.save("Weekly plan")
            runCurrent()
            assertTrue(viewModel.now().saveFailed)
            plans.isFull = false
            viewModel.save("Weekly plan")
            viewModel.save("Weekly plan")
            runCurrent()
            assertTrue(viewModel.now().isDone)
            assertEquals(1, plans.saves)
            val plan = checkNotNull(plans.plan)
            assertEquals(mapOf(DayOfWeek.MONDAY to PlannedRoutine("push", "Push A")), plan.days)
            assertEquals("Weekly plan" to saturday, plan.name to plan.startDate)
        }

    @Test
    fun `a new routine goes to the day it was made for, and nothing is lost when Android closes the app`() =
        runTest(dispatcher) {
            val viewModel = open()
            viewModel.give(DayOfWeek.MONDAY, "push")
            viewModel.ask(DayOfWeek.FRIDAY)
            runCurrent()
            viewModel.waitForNewRoutine()

            val reopened = open(SavedStateHandle(mapOf("draft" to saved["draft"])))
            routines.all.value = listOf(push, pull)
            runCurrent()
            assertEquals(push, reopened.now().days[DayOfWeek.MONDAY])
            assertEquals(pull, reopened.now().days[DayOfWeek.FRIDAY])
        }

    @Test
    fun `a ready plan is saved with the routines that are still in the week`() =
        runTest(dispatcher) {
            val viewModel = open(readyPlanId = "ready")
            assertEquals(listOf("Full body A", "Full body B", "Push A"), viewModel.now().routines.map { it.name })
            assertFalse("Nothing to ask about yet", viewModel.now().isChanged)

            viewModel.give(DayOfWeek.WEDNESDAY, "push")
            assertTrue(viewModel.now().isChanged)
            viewModel.save("Weekly plan")
            runCurrent()
            val plan = checkNotNull(plans.plan)
            assertEquals("Full body", plan.name)
            assertEquals(
                listOf("Full body A", "Push A"),
                plan.days
                    .toSortedMap()
                    .values
                    .map { it.name },
            )
            assertEquals(listOf("Full body A"), plans.newRoutines.map { it.name })
            assertEquals(plans.newRoutines.single().id, plan.days[DayOfWeek.MONDAY]?.id)
        }

    private fun TestScope.open(
        handle: SavedStateHandle = saved,
        readyPlanId: String? = null,
    ): WeeklyPlanViewModel {
        val a = Routine("a", "Full body A", emptyList())
        val days = mapOf(DayOfWeek.MONDAY to a, DayOfWeek.WEDNESDAY to a.copy(id = "b", name = "Full body B"))
        val ready = ReadyPlan("ready", "Full body", remark = null, days = days, requires = emptySet())
        val copy = CopyReadyPlan(FakeReadyPlanRepository(ready), routines, FakeSettingsRepository())
        val viewModel = WeeklyPlanViewModel(readyPlanId, plans, routines, copy, clock, handle)
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }

    private fun WeeklyPlanViewModel.give(
        day: DayOfWeek,
        routineId: String?,
    ) {
        ask(day)
        choose(routineId)
        dispatcher.scheduler.runCurrent()
    }

    private fun WeeklyPlanViewModel.now() = checkNotNull(state.value)
}
