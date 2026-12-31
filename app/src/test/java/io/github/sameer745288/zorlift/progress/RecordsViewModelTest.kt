package io.github.sameer745288.zorlift.progress

import io.github.sameer745288.zorlift.domain.settings.Units
import io.github.sameer745288.zorlift.domain.settings.WeightUnit
import io.github.sameer745288.zorlift.domain.training.FinishedWorkout
import io.github.sameer745288.zorlift.domain.training.Milestone
import io.github.sameer745288.zorlift.domain.training.MilestoneKind
import io.github.sameer745288.zorlift.history.FakeHistoryRepository
import io.github.sameer745288.zorlift.history.weekly
import io.github.sameer745288.zorlift.profile.FakeSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.StateFlow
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
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class RecordsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val today = LocalDate.of(2026, 12, 27)
    private val clock =
        Clock.fixed(today.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault())
    private val history = FakeHistoryRepository()
    private val settings = FakeSettingsRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `counts every record, and lists the one that stands for each exercise`() =
        runTest(dispatcher) {
            history.exercises.value =
                listOf(
                    weekly("Squat", today.minusDays(4), 80, 90),
                    weekly("Bench press", today, 60, 65, 70),
                    weekly("Deadlift", today, 100),
                )
            val state = checkNotNull(state().value)
            assertEquals(3, state.count)
            assertEquals(listOf("Bench press", "Squat"), state.best.map { it.name })
            assertEquals(listOf(70_000, 90_000), state.best.map { it.best.set.weightGrams })
        }

    @Test
    fun `milestones are round in the unit of the user`() =
        runTest(dispatcher) {
            history.workouts.value = List(10) { FinishedWorkout("$it", "Push A", today, minutes = 50, sets = 16) }
            history.exercises.value = listOf(weekly("Bench press", today, 50).copy(exerciseId = "bench-press"))
            val state = state()
            assertEquals(
                listOf(Milestone(MilestoneKind.WORKOUTS, 10), Milestone(MilestoneKind.BENCH_PRESS, 40_000)),
                state.value?.milestones?.reached,
            )

            settings.units.value = Units(weights = WeightUnit.POUNDS)
            runCurrent()
            assertEquals(
                Milestone(MilestoneKind.BENCH_PRESS, WeightUnit.POUNDS.grams(10_000)),
                state.value
                    ?.milestones
                    ?.reached
                    ?.last(),
            )
        }

    private fun TestScope.state(): StateFlow<RecordsState?> {
        val viewModel = RecordsViewModel(history, settings, clock, dispatcher)
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel.state
    }
}
