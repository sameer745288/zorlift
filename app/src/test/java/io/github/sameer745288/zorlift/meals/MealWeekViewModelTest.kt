package io.github.sameer745288.zorlift.meals

import androidx.lifecycle.SavedStateHandle
import io.github.sameer745288.zorlift.domain.food.DailyTargets
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.MealSlot
import io.github.sameer745288.zorlift.domain.food.PlannedMeal
import io.github.sameer745288.zorlift.domain.food.Soak
import io.github.sameer745288.zorlift.nutrition.FakeFoodDiaryRepository
import io.github.sameer745288.zorlift.nutrition.FakeTargetRepository
import io.github.sameer745288.zorlift.nutrition.FoodLog
import io.github.sameer745288.zorlift.nutrition.Roti
import io.github.sameer745288.zorlift.nutrition.eaten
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class MealWeekViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val zone = ZoneId.systemDefault()
    private val now = LocalDateTime.of(2026, 12, 30, 12, 0)
    private val today = now.toLocalDate()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `starts with today and keeps the day that was chosen`() =
        runTest(dispatcher) {
            val handle = SavedStateHandle()
            val viewModel = open(handle = handle)
            assertEquals(
                today,
                viewModel.state.value
                    ?.selected
                    ?.date,
            )
            assertEquals(
                List(7) { today.plusDays(it.toLong()) },
                viewModel.state.value
                    ?.days
                    ?.map { it.date },
            )
            viewModel.select(today.plusDays(1))
            runCurrent()
            assertEquals(
                today.plusDays(1),
                viewModel.state.value
                    ?.selected
                    ?.date,
            )
            assertEquals(
                "Android closed the app",
                today.plusDays(1),
                open(handle)
                    .state.value
                    ?.selected
                    ?.date,
            )
            val later = open(handle, at = now.plusDays(2))
            assertEquals(
                "The day is over",
                today.plusDays(2),
                later.state.value
                    ?.selected
                    ?.date,
            )
        }

    @Test
    fun `what was eaten counts today, next to what is still planned`() =
        runTest(dispatcher) {
            val viewModel =
                open(
                    planned =
                        arrayOf(
                            plannedMeal(today, Meal.LUNCH, RiceTwice),
                            plannedMeal(today.plusDays(8), Meal.LUNCH, RiceTwice),
                        ),
                    diary = FakeFoodDiaryRepository(eaten("1", now.minusHours(4), Meal.BREAKFAST, Roti, grams = 40)),
                )
            val state = checkNotNull(viewModel.state.value)
            assertEquals("Only those of the week", 1, state.planned)
            val (breakfast, lunch, snack) = state.selected.slots
            assertTrue(breakfast is MealSlot.Eaten)
            assertTrue(lunch is MealSlot.Planned)
            assertTrue(snack is MealSlot.Empty)
            assertEquals(1_200 + 6_775, state.selected.total.nutrition.kcalTenths)
            assertEquals(DailyTargets(kcal = 2_400), state.targets)
        }

    @Test
    fun `says what has to soak for the day, or for the one after it`() =
        runTest(dispatcher) {
            val planned = plannedMeal(today.plusDays(1), Meal.LUNCH, RajmaMeal)
            val viewModel = open(planned = arrayOf(planned))
            assertEquals(
                listOf(Soak(Rajma, grams = 60)),
                viewModel.state.value
                    ?.soak
                    ?.soaks,
            )
            assertEquals(
                today,
                viewModel.state.value
                    ?.soak
                    ?.night,
            )
            viewModel.select(today.plusDays(1))
            runCurrent()
            assertEquals(
                listOf(planned),
                viewModel.state.value
                    ?.soak
                    ?.meals,
            )
            viewModel.select(today.plusDays(2))
            runCurrent()
            assertNull(viewModel.state.value?.soak)
            val tooLate = open(planned = arrayOf(plannedMeal(today, Meal.DINNER, RajmaMeal)))
            assertNull(tooLate.state.value?.soak)
        }

    private fun TestScope.open(
        handle: SavedStateHandle = SavedStateHandle(),
        at: LocalDateTime = now,
        planned: Array<PlannedMeal> = emptyArray(),
        diary: FakeFoodDiaryRepository = FakeFoodDiaryRepository(),
    ): MealWeekViewModel {
        val clock = Clock.fixed(at.atZone(zone).toInstant(), zone)
        val plan = FakeMealPlanRepository(diary, *planned)
        val viewModel =
            MealWeekViewModel(
                plan = plan,
                diary = diary,
                targets = FakeTargetRepository(today, DailyTargets(kcal = 2_400)),
                log = FoodLog(diary, plan, clock),
                saved = handle,
                clock = clock,
            )
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }
}
