package io.github.sameer745288.zorlift.planner

import io.github.sameer745288.zorlift.domain.planning.PlannedRoutine
import io.github.sameer745288.zorlift.domain.planning.ReadyPlan
import io.github.sameer745288.zorlift.domain.settings.TrainingTime
import io.github.sameer745288.zorlift.domain.training.Equipment
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.MuscleGroup
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.RoutineExercise
import io.github.sameer745288.zorlift.domain.training.RoutineRepository
import io.github.sameer745288.zorlift.domain.training.RoutineSummary
import io.github.sameer745288.zorlift.domain.training.Targets
import io.github.sameer745288.zorlift.equipment.FakeEquipmentRepository
import io.github.sameer745288.zorlift.profile.FakeSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class FirstPlanViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val tuesday = LocalDate.of(2026, 12, 29)
    private val plans = FakePlanRepository()
    private val settings = FakeSettingsRepository()
    private val equipment = FakeEquipmentRepository(emptySet())
    private val routines =
        object : RoutineRepository {
            override val all = flowOf(emptyList<RoutineSummary>())

            override val withExercises get() = error("Not used here")

            override suspend fun byId(id: String) = error("Not used here")

            override suspend fun save(routine: Routine) = error("Not used here")

            override suspend fun remove(id: String) = error("Not used here")

            override suspend fun reorder(ids: List<String>) = error("Not used here")
        }
    private val floor = plan("Floor", emptySet(), DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)
    private val gym =
        plan("Gym", setOf(Equipment.BARBELL), DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `offers the plan that fits and starts it today, with its routines`() =
        runTest(dispatcher) {
            settings.trainingTime.value = TrainingTime(daysAWeek = 5, minutes = 60)
            val viewModel = open()
            assertEquals("There is no barbell", "Floor", viewModel.fits.plan.name)

            plans.isFull = true
            viewModel.start()
            runCurrent()
            assertTrue(viewModel.fits.saveFailed)
            plans.isFull = false
            viewModel.start()
            viewModel.start()
            runCurrent()
            assertTrue(viewModel.fits.isDone)
            assertEquals(1, plans.saves)
            val plan = checkNotNull(plans.plan)
            assertEquals("Floor" to tuesday, plan.name to plan.startDate)
            val routine = plans.newRoutines.single()
            assertEquals(floor.days.mapValues { PlannedRoutine(routine.id, "Floor A") }, plan.days)
        }

    @Test
    fun `uses most of the days, with fewer sets when time is short`() =
        runTest(dispatcher) {
            equipment.owned.value = setOf(Equipment.BARBELL)
            settings.trainingTime.value = TrainingTime(daysAWeek = 5, minutes = 45)
            val viewModel = open()
            assertEquals("Gym" to 40, viewModel.fits.plan.let { it.name to it.minutes })
            viewModel.start()
            runCurrent()
            assertEquals("The user gets what they saw", listOf(12), plans.newRoutines.map { it.sets })
        }

    @Test
    fun `says so when no plan is short enough`() =
        runTest(dispatcher) {
            settings.trainingTime.value = TrainingTime(daysAWeek = 2, minutes = 60)
            val viewModel = open()
            val least = TrainingTime(daysAWeek = 3, minutes = 40)
            assertEquals(FirstPlanState.NoneFits(least), viewModel.state.value)
            viewModel.start()
            runCurrent()
            assertEquals(0, plans.saves)
        }

    private val FirstPlanViewModel.fits get() = state.value as FirstPlanState.Fits

    private fun TestScope.open(): FirstPlanViewModel {
        val zone = ZoneId.systemDefault()
        val clock = Clock.fixed(tuesday.atTime(12, 0).atZone(zone).toInstant(), zone)
        val ready = FakeReadyPlanRepository(floor, gym)
        val copy = CopyReadyPlan(ready, routines, settings)
        return FirstPlanViewModel(ready, settings, equipment, plans, copy, clock).also { runCurrent() }
    }

    /** The same workout of 16 sets on every day. */
    private fun plan(
        name: String,
        requires: Set<Equipment>,
        vararg days: DayOfWeek,
    ): ReadyPlan {
        val exercises =
            List(4) {
                val id = "$name $it"
                val targets = Targets(sets = 4)
                RoutineExercise(id, id, id, LogType.WEIGHT_REPS, false, true, MuscleGroup.LEGS, targets)
            }
        val routine = Routine("$name A", "$name A", exercises)
        return ReadyPlan(name, name, remark = null, days = days.associateWith { routine }, requires = requires)
    }
}
