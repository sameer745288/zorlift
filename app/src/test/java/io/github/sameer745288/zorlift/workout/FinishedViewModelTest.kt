package io.github.sameer745288.zorlift.workout

import io.github.sameer745288.zorlift.domain.training.LiveWorkout
import io.github.sameer745288.zorlift.domain.training.LogResult
import io.github.sameer745288.zorlift.domain.training.LoggedSet
import io.github.sameer745288.zorlift.domain.training.NextStep
import io.github.sameer745288.zorlift.domain.training.StepAnswer
import io.github.sameer745288.zorlift.domain.training.WorkoutRepository
import io.github.sameer745288.zorlift.domain.training.WorkoutSummary
import io.github.sameer745288.zorlift.profile.FakeSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class FinishedViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private var now = Instant.EPOCH
    private val clock =
        object : Clock() {
            override fun instant() = now

            override fun getZone(): ZoneId = ZoneOffset.UTC

            override fun withZone(zone: ZoneId) = this
        }
    private var summary: WorkoutSummary? =
        WorkoutSummary(LocalDate.EPOCH, 58, 16, 6_390_000, emptyList(), emptyList(), emptyList(), null, null)
    private val nextSteps = FakeNextStepRepository()
    private var isFull = false
    private var saves = 0

    private val repository =
        object : WorkoutRepository {
            override val live = flowOf<LiveWorkout?>(null)

            override suspend fun startWith(
                exerciseId: String,
                name: String,
            ) = error("Not used here")

            override suspend fun add(exerciseId: String) = error("Not used here")

            override suspend fun stop(id: String) = error("Not used here")

            override suspend fun goOn(id: String) = error("Not used here")

            override suspend fun start(routineId: String) = true

            override suspend fun log(
                exerciseId: String,
                position: Int,
                set: LoggedSet,
                restSeconds: Int?,
            ) = LogResult.Logged

            override suspend fun swap(
                exerciseId: String,
                newExerciseId: String,
                inRoutine: Boolean,
            ) = error("Not used here")

            override suspend fun lastTime(exerciseId: String) = error("Not used here")

            override suspend fun changeRestEnd(end: Instant?) = Unit

            override suspend fun summary() = summary

            override suspend fun finish(): Boolean {
                if (!isFull) saves++
                return !isFull
            }
        }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a double tap on the button before does not save`() =
        runTest(dispatcher) {
            val viewModel = FinishedViewModel(repository, FakeSettingsRepository("Asha"), nextSteps, clock)
            runCurrent()
            viewModel.save()
            runCurrent()
            assertEquals(0, saves)

            now = now.plusMillis(DOUBLE_TAP_MS)
            viewModel.save()
            viewModel.save()
            runCurrent()
            assertEquals(1, saves)
            assertTrue(viewModel.state.value.isDone)
        }

    @Test
    fun `a full phone keeps the summary and can try again`() =
        runTest(dispatcher) {
            val viewModel = FinishedViewModel(repository, FakeSettingsRepository("Asha"), nextSteps, clock)
            runCurrent()
            now = now.plusMillis(DOUBLE_TAP_MS)
            isFull = true
            viewModel.save()
            runCurrent()
            assertEquals(
                FinishedState(summary, name = "Asha", saveFailed = true, isDone = false),
                viewModel.state.value,
            )

            isFull = false
            viewModel.save()
            runCurrent()
            assertTrue(viewModel.state.value.isDone)
            assertFalse(viewModel.state.value.saveFailed)
        }

    @Test
    fun `an answer shows at once, and saving does not take the cards away`() =
        runTest(dispatcher) {
            val step = NextStep("1", "bench", "Bench press", 4, 6, 8, 72_500, NextStep.Change.Weight(75_000))
            nextSteps.afterOpenWorkout.value = listOf(step)
            val viewModel = FinishedViewModel(repository, FakeSettingsRepository("Asha"), nextSteps, clock)
            runCurrent()
            assertEquals(listOf(step), viewModel.state.value.steps)
            nextSteps.answer(step, StepAnswer.USED)
            runCurrent()
            assertEquals(
                StepAnswer.USED,
                viewModel.state.value.steps
                    .single()
                    .answer,
            )
            nextSteps.afterOpenWorkout.value = null
            runCurrent()
            assertEquals(1, viewModel.state.value.steps.size)
        }

    @Test
    fun `closes when no workout is open`() =
        runTest(dispatcher) {
            summary = null
            val viewModel = FinishedViewModel(repository, FakeSettingsRepository("Asha"), nextSteps, clock)
            runCurrent()
            assertTrue(viewModel.state.value.isDone)
        }
}
