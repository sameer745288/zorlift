package io.github.sameer745288.zorlift.profile

import io.github.sameer745288.zorlift.body.FakeBodyRepository
import io.github.sameer745288.zorlift.budget.FakeBudgetRepository
import io.github.sameer745288.zorlift.domain.body.BodyEntry
import io.github.sameer745288.zorlift.domain.body.MeasurementKind
import io.github.sameer745288.zorlift.domain.planning.Plan
import io.github.sameer745288.zorlift.domain.planning.PlannedRoutine
import io.github.sameer745288.zorlift.domain.settings.Aim
import io.github.sameer745288.zorlift.domain.settings.Goal
import io.github.sameer745288.zorlift.domain.training.FinishedWorkout
import io.github.sameer745288.zorlift.domain.training.FullGym
import io.github.sameer745288.zorlift.equipment.FakeEquipmentRepository
import io.github.sameer745288.zorlift.history.FakeHistoryRepository
import io.github.sameer745288.zorlift.history.weekly
import io.github.sameer745288.zorlift.planner.FakePlanRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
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
class ProfileViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val today = LocalDate.of(2026, 12, 27)
    private val clock =
        Clock.fixed(today.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault())
    private val history = FakeHistoryRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `sums up the body, the weeks and the records`() =
        runTest(dispatcher) {
            val body = FakeBodyRepository()
            val settings = FakeSettingsRepository("Asha")
            val plans = FakePlanRepository()
            val budgets = FakeBudgetRepository(today)
            val viewModel =
                ProfileViewModel(
                    settings,
                    FakeBackupRepository(),
                    body,
                    history,
                    FakeEquipmentRepository(FullGym),
                    plans,
                    budgets,
                    clock,
                    dispatcher,
                )
            backgroundScope.launch { viewModel.state.collect {} }
            runCurrent()
            assertEquals(
                ProfileState(
                    "Asha",
                    lastBackup = null,
                    today,
                    weightGrams = null,
                    weeksInARow = 0,
                    records = 0,
                    FullGym,
                ),
                viewModel.state.value,
            )

            val push = PlannedRoutine("push", "Push A")
            plans.plan = Plan("plan", "Push", today.plusDays(1), weeks = null, days = mapOf(DayOfWeek.MONDAY to push))
            settings.aim.value = Aim(Goal.BUILD_MUSCLE)
            body.save(BodyEntry(MeasurementKind.WEIGHT, 71_400, today))
            history.exercises.value = listOf(weekly("Bench press", today, 60, 65, 70))
            history.workouts.value =
                listOf(today, today.minusWeeks(1)).map { FinishedWorkout("w", "Push A", it, minutes = 50, sets = 16) }
            runCurrent()
            assertEquals(
                ProfileState(
                    "Asha",
                    lastBackup = null,
                    today,
                    weightGrams = 71_400,
                    weeksInARow = 2,
                    records = 2,
                    FullGym,
                    trainingDays = null,
                    aim = Aim(Goal.BUILD_MUSCLE),
                ),
                viewModel.state.value,
            )

            plans.plan = Plan("plan", "Push", today, weeks = null, days = mapOf(DayOfWeek.MONDAY to push))
            runCurrent()
            assertEquals("Once it runs", 1, viewModel.state.value?.trainingDays)
        }
}
