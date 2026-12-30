package io.github.sameer745288.zorlift.nutrition

import io.github.sameer745288.zorlift.domain.food.DailyTargets
import io.github.sameer745288.zorlift.domain.food.Drink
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class WaterViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val now = LocalDateTime.of(2026, 12, 30, 16, 20)
    private val clock = Clock.fixed(now.atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault())
    private val yesterday = drunk("yesterday", hoursAgo = 24, millilitres = 1_000)
    private val first = drunk("first", hoursAgo = 8, millilitres = 250)
    private val second = drunk("second", hoursAgo = 3, millilitres = 500)
    private val water = FakeWaterRepository().apply { drinks.value = listOf(yesterday, first, second) }
    private val targets = FakeTargetRepository(now.toLocalDate(), DailyTargets(waterMillilitres = 2_000))

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `shows the water of today, the latest first`() =
        runTest(dispatcher) {
            val viewModel = open()
            assertEquals(listOf(second, first), viewModel.now().drinks)
            assertEquals(750 to 2_000, viewModel.now().run { totalMillilitres to targetMillilitres })

            viewModel.add(500)
            runCurrent()
            assertEquals(listOf(500, 500, 250), viewModel.now().drinks.map { it.millilitres })
            assertEquals(
                clock.instant(),
                viewModel
                    .now()
                    .drinks
                    .first()
                    .drunkAt,
            )
        }

    @Test
    fun `what was removed in one moment comes back together`() =
        runTest(dispatcher) {
            val viewModel = open()
            repeat(2) { viewModel.remove(second) }
            viewModel.remove(first)
            runCurrent()
            assertEquals(emptyList<Drink>(), viewModel.now().drinks)
            assertEquals("A double tap counts once", 750, viewModel.now().removedMillilitres)
            assertFalse(viewModel.now().changeFailed)

            viewModel.undo()
            runCurrent()
            assertEquals(listOf(second, first), viewModel.now().drinks)
            assertEquals(0, viewModel.now().removedMillilitres)

            viewModel.remove(first)
            runCurrent()
            viewModel.forgetRemoved()
            viewModel.undo()
            runCurrent()
            assertEquals(listOf(second), viewModel.now().drinks)
            assertTrue("Other days stay as they are", yesterday in water.drinks.value)
        }

    @Test
    fun `a full phone changes nothing and says so`() =
        runTest(dispatcher) {
            val viewModel = open()
            viewModel.remove(first)
            runCurrent()
            water.canSave = false
            listOf({ viewModel.add(250) }, { viewModel.remove(second) }, viewModel::undo).forEach { change ->
                change()
                runCurrent()
                assertEquals(listOf(second), viewModel.now().drinks)
                assertTrue(viewModel.now().changeFailed)
                assertEquals("Can still be brought back", 250, viewModel.now().removedMillilitres)
            }
            water.canSave = true
            viewModel.undo()
            runCurrent()
            assertEquals(listOf(second, first), viewModel.now().drinks)
            assertFalse(viewModel.now().changeFailed)
        }

    private fun TestScope.open(): WaterViewModel {
        val viewModel = WaterViewModel(water, targets, clock)
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }

    private fun WaterViewModel.now() = checkNotNull(state.value)

    private fun drunk(
        id: String,
        hoursAgo: Long,
        millilitres: Int,
    ) = now.minusHours(hoursAgo).let {
        Drink(id, it.toLocalDate(), it.atZone(ZoneId.systemDefault()).toInstant(), millilitres)
    }
}
