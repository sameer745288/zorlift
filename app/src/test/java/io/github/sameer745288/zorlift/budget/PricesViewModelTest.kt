package io.github.sameer745288.zorlift.budget

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.domain.food.Diet
import io.github.sameer745288.zorlift.domain.food.DietFilter
import io.github.sameer745288.zorlift.domain.food.FoodBudget
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.MealPart
import io.github.sameer745288.zorlift.meals.FakeMealRepository
import io.github.sameer745288.zorlift.meals.Rajma
import io.github.sameer745288.zorlift.meals.RajmaMeal
import io.github.sameer745288.zorlift.meals.RiceTwice
import io.github.sameer745288.zorlift.meals.TwoRoti
import io.github.sameer745288.zorlift.nutrition.FakeFoodDiaryRepository
import io.github.sameer745288.zorlift.nutrition.FakeFoodRepository
import io.github.sameer745288.zorlift.nutrition.Rice
import io.github.sameer745288.zorlift.nutrition.Roti
import io.github.sameer745288.zorlift.shopping.FakeKitchenRepository
import io.github.sameer745288.zorlift.shopping.FindFoodFor
import io.github.sameer745288.zorlift.shopping.FindFoodViewModel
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
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class PricesViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val zone = ZoneId.systemDefault()
    private val now = LocalDateTime.of(2026, 12, 31, 12, 0)
    private val clock = Clock.fixed(now.atZone(zone).toInstant(), zone)
    private val flour = Rice.copy(id = "flour", name = "Wheat flour")
    private val roti = Roti.copy(madeFromId = flour.id)
    private val chicken = Roti.copy(id = "chicken", name = "Chicken", diet = Diet.NON_VEG)
    private val chickenMeal =
        TwoRoti.copy(
            id = "chicken-meal",
            name = "Chicken",
            goodFor = listOf(Meal.DINNER),
            parts = listOf(MealPart.OfFood("chicken-1", chicken, chicken.variants.single(), grams = 100)),
        )
    private val rotiMeal =
        TwoRoti.copy(parts = listOf(MealPart.OfFood("2-roti-1", roti, roti.variants.single(), grams = 80)))
    private val foods = FakeFoodRepository(Rice, roti, flour, Rajma, chicken)
    private val meals = FakeMealRepository(rotiMeal, RiceTwice, RajmaMeal, chickenMeal)
    private val prices = FakePriceRepository()
    private val budgets = FakeBudgetRepository(now.toLocalDate())
    private val diary = FakeFoodDiaryRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `asks for what the meals that the user eats are made of`() =
        runTest(dispatcher) {
            val state = open()
            assertEquals(3, state.foodsOfMeals)
            assertEquals(3, state.mealsLeftOut)
            assertEquals(
                "Flour for the roti, and no chicken",
                mapOf("Wheat flour" to listOf("2 roti"), "Rice" to listOf("Rice twice"), "Rajma" to listOf("Rajma")),
                state.missing.associate { it.food.name to it.meals },
            )
            budgets.change(FoodBudget(diet = DietFilter.EVERYTHING))
            assertEquals(4, open().foodsOfMeals)
        }

    @Test
    fun `shows the prices by name, also of what no meal needs`() =
        runTest(dispatcher) {
            prices.save(listOf(Rice.price(60), flour.price(45), chicken.price(280)))
            val state = open()
            assertEquals(listOf("Chicken", "Rice", "Wheat flour"), state.prices.map { it.food.name })
            assertEquals(listOf("Rajma"), state.missing.map { it.food.name })
            assertEquals(1, state.mealsLeftOut)
        }

    @Test
    fun `roti has the price of its flour`() =
        runTest(dispatcher) {
            val finder =
                FindFoodViewModel(
                    FindFoodFor.PRICE,
                    foods,
                    diary,
                    FakeKitchenRepository(),
                    clock,
                    SavedStateHandle(),
                )
            finder.pick(roti)
            runCurrent()
            assertEquals(flour.id, finder.priceOf.value)
        }

    private fun TestScope.open(): PricesState {
        val book = priceBook(diary, clock, prices, foods)
        val viewModel = PricesViewModel(budgetSource(foods, meals, book, clock, budgets), dispatcher)
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return checkNotNull(viewModel.state.value)
    }
}
