package io.github.sameer745288.zorlift.planner

import androidx.lifecycle.SavedStateHandle
import io.github.sameer745288.zorlift.domain.planning.Plan
import io.github.sameer745288.zorlift.domain.planning.PlannedRoutine
import io.github.sameer745288.zorlift.domain.training.FinishedWorkout
import io.github.sameer745288.zorlift.history.FakeHistoryRepository
import io.github.sameer745288.zorlift.planner.PlannerRow.Kind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
class PlannerViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val monday = LocalDate.of(2026, 12, 21)
    private val saturday = monday.plusDays(5)
    private val clock =
        Clock.fixed(saturday.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault())
    private val plan =
        Plan(
            id = "plan",
            name = "Weekly plan",
            startDate = monday.minusWeeks(3),
            weeks = null,
            days =
                mapOf(
                    DayOfWeek.MONDAY to PlannedRoutine("pull", "Pull A"),
                    DayOfWeek.THURSDAY to PlannedRoutine("push", "Push B"),
                    DayOfWeek.SATURDAY to PlannedRoutine("legs", "Legs A"),
                ),
        )
    private val plans = FakePlanRepository(plan)
    private val history =
        FakeHistoryRepository(
            listOf(
                FinishedWorkout("1", "Pull A", monday, minutes = 52, sets = 16, routineId = "pull"),
                FinishedWorkout("2", "Quick workout", monday.plusDays(1), minutes = 20, sets = 6),
            ),
        )

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the week shows every day, also with a workout that was not planned`() =
        runTest(dispatcher) {
            val week = open().week()
            assertEquals(
                listOf(
                    PlannerRow(monday, Kind.DONE, "Pull A", minutes = 52),
                    PlannerRow(monday.plusDays(1), Kind.DONE, "Quick workout", minutes = 20),
                    PlannerRow(monday.plusDays(2), Kind.REST),
                    PlannerRow(monday.plusDays(3), Kind.NOT_DONE, "Push B"),
                    PlannerRow(monday.plusDays(4), Kind.REST),
                    PlannerRow(saturday, Kind.TODAY, "Legs A"),
                    PlannerRow(monday.plusDays(6), Kind.REST),
                ),
                week.rows,
            )
            assertEquals(1 to 3, week.done to week.total)
        }

    @Test
    fun `letting a workout go can be taken back`() =
        runTest(dispatcher) {
            val viewModel = open()
            assertEquals("Push B", viewModel.week().missed?.name)
            viewModel.letGo()
            viewModel.letGo()
            runCurrent()
            assertNull(viewModel.week().missed)
            assertEquals(1 to 2, viewModel.week().done to viewModel.week().total)
            assertEquals(LastChange("Push B", monday.plusDays(3), newDate = null), viewModel.week().lastChange)

            viewModel.undo()
            runCurrent()
            assertEquals("Push B", viewModel.week().missed?.name)
            assertNull(viewModel.week().lastChange)
        }

    @Test
    fun `a workout moves to the first free day, and says when that was not saved`() =
        runTest(dispatcher) {
            val viewModel = open()
            assertEquals(monday.plusDays(6), viewModel.week().missed?.freeDay)
            plans.isFull = true
            viewModel.move()
            runCurrent()
            assertTrue(viewModel.week().saveFailed)
            assertNull(viewModel.week().lastChange)

            plans.isFull = false
            viewModel.move()
            runCurrent()
            assertFalse(viewModel.week().saveFailed)
            assertEquals(PlannerRow(monday.plusDays(6), Kind.COMING, "Push B"), viewModel.week().rows.last())
        }

    @Test
    fun `days before a new plan are not called rest days`() =
        runTest(dispatcher) {
            plans.active.value = plan.copy(startDate = saturday, changedOn = saturday)
            val kinds = open().week().rows.map { it.kind }
            assertEquals(
                listOf(Kind.DONE, Kind.DONE) + List(3) { Kind.BEFORE_PLAN } + listOf(Kind.TODAY, Kind.REST),
                kinds,
            )
        }

    @Test
    fun `a plan without a workout is no plan`() =
        runTest(dispatcher) {
            plans.active.value = plan.copy(days = emptyMap())
            assertEquals(PlannerState.NoPlan, open().state.value)
            plans.active.value = null
            runCurrent()
            assertEquals(PlannerState.NoPlan, open().state.value)
        }

    private fun TestScope.open(): PlannerViewModel {
        val viewModel = PlannerViewModel(plans, history, clock, SavedStateHandle())
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }

    private fun PlannerViewModel.week() = state.value as PlannerState.Week
}
