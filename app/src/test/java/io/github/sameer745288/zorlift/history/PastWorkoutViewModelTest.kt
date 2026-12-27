package io.github.sameer745288.zorlift.history

import androidx.lifecycle.SavedStateHandle
import io.github.sameer745288.zorlift.domain.training.FinishedWorkout
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.LoggedSet
import io.github.sameer745288.zorlift.domain.training.PastExercise
import io.github.sameer745288.zorlift.domain.training.PastSet
import io.github.sameer745288.zorlift.domain.training.PastWorkout
import io.github.sameer745288.zorlift.domain.training.SetType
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class PastWorkoutViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val clock = Clock.fixed(Instant.parse("2026-12-27T12:00:00Z"), ZoneOffset.UTC)
    private val bench = exercise("bench", LogType.WEIGHT_REPS, LoggedSet(SetType.WORKING, 72_500, 8, repsLeft = 1))
    private val pushUp = exercise("push-up", LogType.REPS, LoggedSet(SetType.WORKING, weightGrams = null, reps = 15))

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `saves only what the exercise is logged by`() =
        runTest(dispatcher) {
            val history = history(pushUp)
            val viewModel = open(history)
            viewModel.correct(pushUp.sets.single())
            viewModel.changeReps(12)
            viewModel.changeType(SetType.WARMUP)
            runCurrent()
            viewModel.save()
            runCurrent()

            assertNull(viewModel.shown().correcting)
            val expected = LoggedSet(SetType.WARMUP, weightGrams = null, reps = 12)
            assertEquals(expected, history.set())

            viewModel.correct(pushUp.sets.single())
            runCurrent()
            assertNull("A double tap must not open a set", viewModel.shown().correcting)
        }

    @Test
    fun `a set that needs a weight cannot lose it`() =
        runTest(dispatcher) {
            val history = history(bench)
            val viewModel = open(history)
            viewModel.correct(bench.sets.single())
            viewModel.changeWeight(-2_500)
            runCurrent()
            assertFalse(checkNotNull(viewModel.shown().correcting).canSave)
            viewModel.save()
            runCurrent()
            assertEquals(72_500, history.set()?.weightGrams)
        }

    @Test
    fun `the numbers stay on screen when they could not be saved`() =
        runTest(dispatcher) {
            val history = history(bench).apply { canSave = false }
            val viewModel = open(history)
            viewModel.correct(bench.sets.single())
            viewModel.changeReps(7)
            runCurrent()
            viewModel.save()
            runCurrent()
            assertTrue(viewModel.shown().saveFailed)
            assertEquals(
                7,
                viewModel
                    .shown()
                    .correcting
                    ?.correction
                    ?.reps,
            )

            viewModel.delete()
            runCurrent()
            assertNotNull(viewModel.shown().correcting)
            assertNull("Nothing to undo", viewModel.shown().deleted)
        }

    @Test
    fun `the page stays open after the last set, so that it can be undone`() =
        runTest(dispatcher) {
            val history = history(bench)
            val viewModel = open(history)
            viewModel.correct(bench.sets.single())
            runCurrent()
            viewModel.delete()
            runCurrent()
            assertEquals(
                0,
                viewModel
                    .shown()
                    .workout.summary.sets,
            )
            assertEquals("bench", viewModel.shown().deleted?.exerciseName)

            viewModel.undo()
            runCurrent()
            assertEquals(listOf(bench), viewModel.shown().workout.exercises)
            assertNull(viewModel.shown().deleted)
        }

    @Test
    fun `a workout that is not there closes the page`() =
        runTest(dispatcher) {
            assertEquals(PastWorkoutState.Gone, open(FakeHistoryRepository()).state.value)
        }

    private fun TestScope.open(history: FakeHistoryRepository): PastWorkoutViewModel {
        val viewModel = PastWorkoutViewModel("workout", history, clock, SavedStateHandle())
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }

    private fun PastWorkoutViewModel.shown() = state.value as PastWorkoutState.Open

    private fun FakeHistoryRepository.set() =
        past.value
            ?.exercises
            ?.single()
            ?.sets
            ?.single()
            ?.logged

    private fun history(exercise: PastExercise): FakeHistoryRepository {
        val summary = FinishedWorkout("workout", "Push A", LocalDate.of(2026, 12, 19), minutes = 31, sets = 1)
        return FakeHistoryRepository(past = PastWorkout(summary, listOf(exercise)))
    }

    private fun exercise(
        name: String,
        logType: LogType,
        set: LoggedSet,
    ) = PastExercise(
        id = name,
        name = name,
        logType = logType,
        usesWeight = logType == LogType.WEIGHT_REPS,
        needsWeight = logType == LogType.WEIGHT_REPS,
        sets = listOf(PastSet("$name-1", number = 1, logged = set)),
    )
}
