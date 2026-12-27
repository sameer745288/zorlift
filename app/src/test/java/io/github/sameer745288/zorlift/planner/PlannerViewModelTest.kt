package io.github.sameer745288.zorlift.planner

import androidx.lifecycle.SavedStateHandle
import io.github.sameer745288.zorlift.domain.planning.Plan
import io.github.sameer745288.zorlift.domain.planning.PlannedRoutine
import io.github.sameer745288.zorlift.domain.planning.Schedule
import io.github.sameer745288.zorlift.domain.reminders.ReminderChoices
import io.github.sameer745288.zorlift.domain.reminders.ReminderKind
import io.github.sameer745288.zorlift.domain.training.FinishedWorkout
import io.github.sameer745288.zorlift.history.FakeHistoryRepository
import io.github.sameer745288.zorlift.planner.PlannerRow.Kind
import io.github.sameer745288.zorlift.reminders.FakeReminderRepository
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

    private val reminders = FakeReminderRepository()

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
            plans.plan = plan.copy(startDate = saturday, changedOn = saturday)
            val kinds = open().week().rows.map { it.kind }
            assertEquals(
                listOf(Kind.DONE, Kind.DONE) + List(3) { Kind.BEFORE_PLAN } + listOf(Kind.TODAY, Kind.REST),
                kinds,
            )
        }

    @Test
    fun `the month shows trained and planned days, and leaves a missed one unmarked`() =
        runTest(dispatcher) {
            history.workouts.value +=
                listOf(
                    FinishedWorkout("3", "Quick workout", monday, minutes = 10, sets = 2),
                    FinishedWorkout("4", "Pull A", monday.minusWeeks(4), minutes = 50, sets = 16, routineId = "pull"),
                )
            val viewModel = open()
            viewModel.showMonth(true)
            runCurrent()
            val month = viewModel.state.value as PlannerState.Month
            assertEquals("Two on one day, and none from November", 3, month.done)
            assertEquals(31, month.days.size)
            val days = month.days.groupBy({ it.kind }, { it.date.dayOfMonth })
            assertEquals(listOf(21, 22), days[MonthDay.Kind.TRAINED])
            assertEquals(listOf(26, 28, 31), days[MonthDay.Kind.PLANNED])
            assertEquals(
                listOf("Pull A" to 28, "Push B" to 31, "Legs A" to 2),
                month.comingUp.map { it.name to it.date.dayOfMonth },
            )

            viewModel.showMonth(false)
            runCurrent()
            assertEquals("Push B", viewModel.week().missed?.name)
        }

    @Test
    fun `a plan that starts later is announced`() =
        runTest(dispatcher) {
            plans.plan = plan.copy(startDate = monday.plusWeeks(1))
            val week = open().week()
            assertEquals(monday.plusWeeks(1), week.startsOn)
            assertEquals(5, week.rows.count { it.kind == Kind.BEFORE_PLAN })
            assertNull(week.missed)
            assertNull(week.next)

            val later = plan.copy(id = "later", name = "Later", startDate = monday.plusWeeks(1))
            plans.schedule.value = Schedule(listOf(plan, later))
            runCurrent()
            assertEquals(ComingPlan("Later", monday.plusWeeks(1)), open().week().next)
        }

    @Test
    fun `days after the last week are not called rest days`() =
        runTest(dispatcher) {
            plans.plan = plan.copy(startDate = saturday.minusWeeks(1), weeks = 1)
            assertEquals(PlannerState.NoPlan, open().state.value)
            plans.plan = plan.copy(startDate = saturday.minusDays(6), weeks = 1)
            runCurrent()
            assertEquals(
                Kind.AFTER_PLAN,
                open()
                    .week()
                    .rows
                    .last()
                    .kind,
            )
        }

    @Test
    fun `a plan without a workout is no plan`() =
        runTest(dispatcher) {
            plans.plan = plan.copy(days = emptyMap())
            assertEquals(PlannerState.NoPlan, open().state.value)
            plans.plan = null
            runCurrent()
            assertEquals(PlannerState.NoPlan, open().state.value)
        }

    @Test
    fun `the first plan brings the question about reminders, once`() =
        runTest(dispatcher) {
            fun asks(): Boolean {
                val viewModel = open()
                backgroundScope.launch { viewModel.asksAboutReminders.collect {} }
                runCurrent()
                return viewModel.asksAboutReminders.value
            }
            assertTrue(asks())
            plans.plan = null
            assertFalse(asks())
            plans.plan = plan.copy(startDate = monday.plusWeeks(1))
            assertTrue(asks())
            reminders.change(ReminderChoices(on = setOf(ReminderKind.WEIGH_IN)))
            assertFalse("They are known already", asks())
            reminders.change(ReminderChoices())
            reminders.asked()
            assertFalse(asks())
        }

    private fun TestScope.open(): PlannerViewModel {
        val viewModel = PlannerViewModel(plans, history, reminders, clock, SavedStateHandle())
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }

    private fun PlannerViewModel.week() = state.value as PlannerState.Week
}
