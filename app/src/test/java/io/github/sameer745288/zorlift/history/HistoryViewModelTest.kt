package io.github.sameer745288.zorlift.history

import io.github.sameer745288.zorlift.domain.training.FinishedWorkout
import io.github.sameer745288.zorlift.domain.training.HistoryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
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
class HistoryViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val today = LocalDate.of(2026, 12, 27)
    private val clock =
        Clock.fixed(
            today.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant(),
            ZoneId.systemDefault(),
        )

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `counts only this month, and not the same month a year ago`() =
        runTest(dispatcher) {
            val state = state(today, today.minusDays(26), today.minusDays(27), today.minusYears(1))
            assertEquals(2, state.thisMonth)
            assertEquals(4, state.weeks.sumOf { it.workouts.size })
            assertEquals(today, state.today)
        }

    private suspend fun state(vararg dates: LocalDate): HistoryState {
        val workouts = dates.map { FinishedWorkout(it.toString(), "Push A", it, minutes = 50, sets = 16) }
        val repository =
            object : HistoryRepository {
                override val workouts = flowOf(workouts)
            }
        return HistoryViewModel(repository, clock).state.filterNotNull().first()
    }
}
