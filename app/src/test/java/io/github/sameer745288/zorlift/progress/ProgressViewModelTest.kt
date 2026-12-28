package io.github.sameer745288.zorlift.progress

import io.github.sameer745288.zorlift.domain.training.Measure
import io.github.sameer745288.zorlift.domain.training.NextStep
import io.github.sameer745288.zorlift.domain.training.StepAnswer
import io.github.sameer745288.zorlift.history.FakeHistoryRepository
import io.github.sameer745288.zorlift.history.weekly
import io.github.sameer745288.zorlift.workout.FakeNextStepRepository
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
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class ProgressViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val today = LocalDate.of(2026, 12, 27)
    private val clock =
        Clock.fixed(today.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault())
    private val history = FakeHistoryRepository()
    private val nextSteps = FakeNextStepRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the chart shows the latest twelve workouts`() =
        runTest(dispatcher) {
            history.exercises.value = listOf(weekly("Bench press", today, *IntArray(15) { 60 + it }))
            val state = checkNotNull(open().state.value)
            assertEquals(Measure.ONE_REP_MAX, state.measure)
            assertEquals(12, state.best.size)
            assertEquals(15, state.history.workouts.size)
            assertEquals(state.best.last().value - state.best.first().value, state.gain)
        }

    @Test
    fun `lower numbers get no comment`() =
        runTest(dispatcher) {
            history.exercises.value = listOf(weekly("Bench press", today, 80, 70))
            assertNull(checkNotNull(open().state.value).gain)
        }

    @Test
    fun `there is nothing once the last set is gone`() =
        runTest(dispatcher) {
            history.exercises.value = listOf(weekly("Bench press", today, 80))
            val viewModel = open()
            history.exercises.value = emptyList()
            runCurrent()
            assertNull(viewModel.state.value)
        }

    @Test
    fun `an answer to a suggestion is kept, and a full phone is reported`() =
        runTest(dispatcher) {
            history.exercises.value = listOf(weekly("Bench press", today, 70, 72))
            val step = NextStep("1", "Bench press", "Bench press", 4, 6, 8, 72_500, NextStep.Change.Weight(75_000))
            nextSteps.afterOpenWorkout.value = listOf(step)
            nextSteps.canSave = false
            val viewModel = open()
            viewModel.answer(StepAnswer.USED)
            runCurrent()
            assertEquals(step to true, viewModel.state.value?.run { this.step to saveFailed })

            nextSteps.canSave = true
            viewModel.answer(StepAnswer.STAYED)
            runCurrent()
            assertEquals(StepAnswer.STAYED to false, viewModel.state.value?.run { this.step?.answer to saveFailed })
        }

    private fun TestScope.open(): ProgressViewModel {
        val viewModel = ProgressViewModel("Bench press", withOpenWorkout = false, history, nextSteps, clock)
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }
}
