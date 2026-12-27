package io.github.sameer745288.zorlift.progress

import io.github.sameer745288.zorlift.history.FakeHistoryRepository
import io.github.sameer745288.zorlift.history.weekly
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
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class RecordsViewModelTest {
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
    fun `counts every record, and lists the one that stands for each exercise`() =
        runTest(dispatcher) {
            history.exercises.value =
                listOf(
                    weekly("Squat", today.minusDays(4), 80, 90),
                    weekly("Bench press", today, 60, 65, 70),
                    weekly("Deadlift", today, 100),
                )
            val viewModel = RecordsViewModel(history, clock)
            backgroundScope.launch { viewModel.state.collect {} }
            runCurrent()
            val state = checkNotNull(viewModel.state.value)
            assertEquals(3, state.count)
            assertEquals(listOf("Bench press", "Squat"), state.best.map { it.name })
            assertEquals(listOf(70_000, 90_000), state.best.map { it.best.set.weightGrams })
        }
}
