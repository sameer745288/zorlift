package io.github.sameer745288.zorlift.recipe

import androidx.lifecycle.SavedStateHandle
import io.github.sameer745288.zorlift.budget.priceBook
import io.github.sameer745288.zorlift.domain.food.Cooking
import io.github.sameer745288.zorlift.domain.food.Eaten
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.RecipeStep
import io.github.sameer745288.zorlift.meals.FakeMealPlanRepository
import io.github.sameer745288.zorlift.nutrition.FakeFoodDiaryRepository
import io.github.sameer745288.zorlift.nutrition.FoodLog
import io.github.sameer745288.zorlift.recipe.TimerState.Phase
import io.github.sameer745288.zorlift.workout.DOUBLE_TAP_MS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class CookViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val evening = LocalDateTime.of(2026, 12, 30, 20, 0).atZone(ZoneId.systemDefault())
    private val clock =
        object : Clock() {
            override fun instant(): Instant = evening.toInstant().plusMillis(dispatcher.scheduler.currentTime)

            override fun getZone(): ZoneId = evening.zone

            override fun withZone(zone: ZoneId) = this
        }
    private val rajma =
        PlainRice.copy(
            id = "rajma",
            steps =
                listOf(
                    RecipeStep("Rinse the beans."),
                    RecipeStep("Cook the beans.", minutes = 30),
                    RecipeStep("Cook the rice.", minutes = 15),
                ),
        )
    private val stove = FakeCookingRepository()
    private val diary = FakeFoodDiaryRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a timer counts down, holds, and says once that the time is up`() =
        runTest(dispatcher) {
            val viewModel = open()
            var alarms = 0
            backgroundScope.launch { viewModel.alarms.collect { alarms++ } }
            assertNull(viewModel.now.timer)
            viewModel.goOn()
            assertEquals(TimerState(step = 1, secondsLeft = 1_800, Phase.READY), viewModel.now.timer)
            viewModel.useTimer()
            wait(seconds = 10)
            assertEquals(TimerState(1, 1_790, Phase.RUNNING), viewModel.now.timer)
            viewModel.useTimer()
            wait(seconds = 60)
            assertEquals(TimerState(1, 1_790, Phase.PAUSED), viewModel.now.timer)
            viewModel.useTimer()
            wait(seconds = 1_789)
            assertEquals(0 to 1, alarms to viewModel.now.timer?.secondsLeft)
            wait(seconds = 60)
            assertEquals(1 to TimerState(1, 0, Phase.OVER), alarms to viewModel.now.timer)
            viewModel.useTimer()
            runCurrent()
            assertEquals(TimerState(1, 1_800, Phase.READY), viewModel.now.timer)
        }

    @Test
    fun `the beans cook on during the next step, and after leaving`() =
        runTest(dispatcher) {
            val viewModel = open()
            viewModel.goOn()
            viewModel.useTimer()
            viewModel.goOn()
            wait(seconds = 60 - 1)
            assertEquals(
                1,
                viewModel.now.otherTimers
                    .single()
                    .step,
            )
            assertEquals(Phase.READY, viewModel.now.timer?.phase)

            wait(seconds = 600)
            val again = open(people = 4)
            assertEquals(listOf(2, 4), listOf(again.now.step, again.now.people))
            assertEquals(
                Phase.RUNNING,
                again.now.otherTimers
                    .single()
                    .phase,
            )
            assertTrue(
                again.now.otherTimers
                    .single()
                    .secondsLeft in 1_139..1_141,
            )
            again.open(step = 1)
            runCurrent()
            assertEquals(Phase.RUNNING, again.now.timer?.phase)
            assertEquals(emptyList<TimerState>(), again.now.otherTimers)
        }

    @Test
    fun `a double tap does not skip a step, and the first step leads back`() =
        runTest(dispatcher) {
            val viewModel = open()
            repeat(2) { viewModel.next() }
            runCurrent()
            assertEquals(1, viewModel.now.step)
            advanceTimeBy(DOUBLE_TAP_MS)
            viewModel.previous()
            runCurrent()
            assertEquals(0 to null, viewModel.now.step to viewModel.end.value)
            viewModel.previous()
            assertEquals(CookEnd.LEFT, viewModel.end.value)
        }

    @Test
    fun `the end adds one serving and clears the stove`() =
        runTest(dispatcher) {
            val viewModel = open(people = 4)
            repeat(3) { viewModel.goOn() }
            assertTrue(viewModel.now.isFinished)
            diary.canSave = false
            viewModel.addServing()
            runCurrent()
            assertEquals(true to null, viewModel.now.saveFailed to viewModel.end.value)
            diary.canSave = true
            repeat(2) { viewModel.addServing() }
            runCurrent()
            assertEquals(CookEnd.ADDED, viewModel.end.value)
            assertEquals(
                Eaten.OfRecipe("rajma", halfServings = 2),
                diary.entries.value
                    .single()
                    .eaten,
            )
            assertEquals(
                Meal.DINNER,
                diary.entries.value
                    .single()
                    .meal,
            )
            assertNull(stove.current.value)
        }

    @Test
    fun `another day starts at the first step, and a closed app does not`() =
        runTest(dispatcher) {
            val yesterday = Cooking("rajma", 2, step = 2, timers = emptyMap(), clock.instant().minusSeconds(86_400))
            stove.current.value = yesterday
            assertEquals(0, open().now.step)
            stove.current.value = yesterday.copy(step = 3)
            assertTrue(
                "Android closed it at the end",
                open(handle = SavedStateHandle(mapOf("is_open" to true))).now.isFinished,
            )
        }

    @Test
    fun `a recipe that is gone cannot be cooked`() =
        runTest(dispatcher) { assertEquals(CookEnd.LEFT, open(id = "gone").end.value) }

    private val CookViewModel.now get() = checkNotNull(state.value)

    private fun CookViewModel.goOn() {
        next()
        dispatcher.scheduler.advanceTimeBy(DOUBLE_TAP_MS)
        dispatcher.scheduler.runCurrent()
    }

    private fun TestScope.wait(seconds: Int) {
        advanceTimeBy(seconds * 1_000L)
        runCurrent()
    }

    private fun TestScope.open(
        id: String = rajma.id,
        people: Int = 2,
        handle: SavedStateHandle = SavedStateHandle(),
    ): CookViewModel {
        val recipes = FakeRecipeRepository(rajma)
        val viewModel =
            CookViewModel(
                id,
                people,
                null,
                recipes,
                stove,
                FoodLog(diary, FakeMealPlanRepository(diary), priceBook(diary, clock), clock),
                clock,
                handle,
            )
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }
}
