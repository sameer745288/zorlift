package io.github.sameer745288.zorlift.planner

import io.github.sameer745288.zorlift.domain.planning.Plan
import io.github.sameer745288.zorlift.domain.planning.PlannedRoutine
import io.github.sameer745288.zorlift.domain.planning.ReadyPlan
import io.github.sameer745288.zorlift.domain.planning.Schedule
import io.github.sameer745288.zorlift.domain.training.Equipment
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.RoutineRepository
import io.github.sameer745288.zorlift.domain.training.RoutineSummary
import io.github.sameer745288.zorlift.equipment.FakeEquipmentRepository
import io.github.sameer745288.zorlift.profile.FakeSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class PlansViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val monday = LocalDate.of(2026, 12, 21)
    private val saturday = monday.plusDays(5)
    private val push = PlannedRoutine("push", "Push A")
    private val plan =
        Plan(
            id = "now",
            name = "Push",
            startDate = saturday.minusWeeks(7),
            weeks = 12,
            days = mapOf(DayOfWeek.MONDAY to push, DayOfWeek.THURSDAY to push),
        )
    private val routines =
        object : RoutineRepository {
            override val all = flowOf(listOf(RoutineSummary("push", "Push A", exercises = 5, sets = 16, null)))

            override val withExercises get() = error("Not used here")

            override suspend fun byId(id: String) = error("Not used here")

            override suspend fun save(routine: Routine) = error("Not used here")

            override suspend fun remove(id: String) = error("Not used here")

            override suspend fun reorder(ids: List<String>) = error("Not used here")
        }

    private val equipment = FakeEquipmentRepository()
    private val gym =
        ReadyPlan(
            id = "gym",
            name = "Gym",
            remark = null,
            days = mapOf(DayOfWeek.MONDAY to Routine("a", "A", emptyList())),
            requires = setOf(Equipment.BENCH, Equipment.DUMBBELLS, Equipment.BARBELL),
        )
    private val floor = gym.copy(id = "floor", name = "Floor", requires = emptySet())

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `shows the plan of today with its week, and the one after it`() =
        runTest(dispatcher) {
            val next = plan.copy(id = "next", startDate = monday.plusWeeks(1), weeks = null)
            val plans = FakePlanRepository()
            plans.schedule.value = Schedule(listOf(plan, next))
            val state = open(plans)
            assertEquals(
                PlanSummary("now", "Push", plan.startDate, week = 8, weeks = 12, trainingDays = 2, sets = 32),
                state.now,
            )
            assertEquals("next" to next.startDate, state.next?.let { it.id to it.startsOn })
        }

    @Test
    fun `ready plans say what the user would still need`() =
        runTest(dispatcher) {
            assertEquals(listOf("Gym" to emptyList(), "Floor" to emptyList<Equipment>()), open().ready())

            equipment.owned.value = setOf(Equipment.DUMBBELLS)
            assertEquals(
                "What is possible comes first",
                listOf("Floor" to emptyList(), "Gym" to listOf(Equipment.BARBELL, Equipment.BENCH)),
                open().ready(),
            )
        }

    private fun PlansState.ready() = ready.map { it.name to it.missing }

    private fun TestScope.open(plans: FakePlanRepository = FakePlanRepository()): PlansState {
        val zone = ZoneId.systemDefault()
        val clock = Clock.fixed(saturday.atTime(12, 0).atZone(zone).toInstant(), zone)
        val ready = FakeReadyPlanRepository(gym, floor)
        val viewModel = PlansViewModel(plans, routines, ready, FakeSettingsRepository(), equipment, clock)
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return checkNotNull(viewModel.state.value)
    }
}
