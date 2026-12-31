package io.github.sameer745288.zorlift.meals

import io.github.sameer745288.zorlift.budget.priceBook
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.PlannedMeal
import io.github.sameer745288.zorlift.nutrition.FakeFoodDiaryRepository
import io.github.sameer745288.zorlift.nutrition.FoodLog
import io.github.sameer745288.zorlift.recipe.FakeRecipeRepository
import io.github.sameer745288.zorlift.recipe.PlainRice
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class PlannedMealViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val zone = ZoneId.systemDefault()
    private val now = LocalDateTime.of(2026, 12, 30, 12, 0)
    private val today = now.toLocalDate()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val diary = FakeFoodDiaryRepository()
    private val lunch = plannedMeal(today, Meal.LUNCH, RiceTwice)
    private val rajma = plannedMeal(today.plusDays(1), Meal.LUNCH, RajmaMeal)
    private val plan = FakeMealPlanRepository(diary, lunch, rajma)

    @Test
    fun `shows what is planned until it is taken off`() =
        runTest(dispatcher) {
            val viewModel = open(lunch)
            assertEquals(lunch, viewModel.state.value?.planned)
            assertEquals(setOf(PlainRice.id), viewModel.state.value?.recipeIds)
            plan.canSave = false
            viewModel.leaveEmpty()
            runCurrent()
            assertTrue(viewModel.changeFailed.value)
            assertNotNull(viewModel.state.value?.planned)
            plan.canSave = true
            viewModel.leaveEmpty()
            runCurrent()
            assertNull(viewModel.state.value?.planned)
        }

    @Test
    fun `is gone once it is eaten`() =
        runTest(dispatcher) {
            val viewModel = open(lunch)
            viewModel.eat()
            runCurrent()
            assertNull(viewModel.state.value?.planned)
            assertEquals(listOf(lunch.id, lunch.id), diary.entries.value.map { it.plannedMealId })
            assertEquals(listOf(lunch, rajma), plan.planned.value)
        }

    @Test
    fun `says what to soak while there is still time`() =
        runTest(dispatcher) {
            assertEquals(
                today,
                open(rajma)
                    .state.value
                    ?.soak
                    ?.night,
            )
            assertNull(open(rajma, at = now.plusDays(1)).state.value?.soak)
            assertNull(open(lunch).state.value?.soak)
        }

    private fun TestScope.open(
        planned: PlannedMeal,
        at: LocalDateTime = now,
    ): PlannedMealViewModel {
        val clock = Clock.fixed(at.atZone(zone).toInstant(), zone)
        val viewModel =
            PlannedMealViewModel(
                place = PlanPlace(planned.date, planned.meal),
                diary = diary,
                recipes = FakeRecipeRepository(PlainRice),
                plan = plan,
                log = FoodLog(diary, plan, priceBook(diary, clock), clock),
                clock = clock,
            )
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }
}
