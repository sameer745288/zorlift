package io.github.sameer745288.zorlift.budget

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.domain.food.DietFilter
import io.github.sameer745288.zorlift.domain.food.FoodBudget
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.ShopSection
import io.github.sameer745288.zorlift.domain.food.putAway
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
import org.junit.runner.RunWith
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class BudgetViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val zone = ZoneId.systemDefault()
    private val now = LocalDateTime.of(2026, 12, 31, 12, 0)
    private val today = now.toLocalDate()
    private val clock = Clock.fixed(now.atZone(zone).toInstant(), zone)
    private val almonds = Roti.copy(id = "almonds", name = "Almonds")
    private val onion = Roti.copy(id = "onion", name = "Onion", shopSection = ShopSection.VEGETABLES_AND_FRUIT)
    private val foods = FakeFoodRepository(Rice, Roti, Rajma, almonds, onion)
    private val allDay = Meal.entries
    private val meals = FakeMealRepository(TwoRoti.copy(goodFor = allDay), RiceTwice.copy(goodFor = allDay), RajmaMeal)
    private val prices = FakePriceRepository()
    private val budgets = FakeBudgetRepository(today)
    private val kitchen = FakeKitchenRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the first amount is typed, and only a real one is saved`() =
        runTest(dispatcher) {
            val viewModel = open()
            assertTrue(viewModel.now().isFirst)
            assertEquals(null, viewModel.now().budget.rupeesAMonth)
            viewModel.type(36)
            runCurrent()
            assertTrue(viewModel.now().isTooLittle)
            assertEquals(FoodBudget(), viewModel.now().budget)
            viewModel.type(3_600)
            runCurrent()
            assertFalse(viewModel.now().isTooLittle)
            assertEquals(120, viewModel.now().budget.rupeesADay)
            assertTrue("The field stays while the user types", viewModel.now().isFirst)
            assertFalse("The next time it is only changed", open().now().isFirst)
            viewModel.type(null)
            runCurrent()
            assertEquals(null, viewModel.now().budget.rupeesAMonth)
        }

    @Test
    fun `goes up and down in ten rupees a day`() =
        runTest(dispatcher) {
            budgets.change(FoodBudget(rupeesAMonth = 3_500))
            val viewModel = open()
            viewModel.step(isUp = true)
            runCurrent()
            assertEquals(3_600, viewModel.now().budget.rupeesAMonth)
            repeat(2) { viewModel.step(isUp = false) }
            runCurrent()
            assertEquals(3_000, viewModel.now().budget.rupeesAMonth)
            repeat(9) { viewModel.step(isUp = false) }
            runCurrent()
            assertEquals(1_500, viewModel.now().budget.rupeesAMonth)
            viewModel.type(FoodBudget.MOST_RUPEES)
            viewModel.step(isUp = true)
            runCurrent()
            assertEquals(FoodBudget.MOST_RUPEES, viewModel.now().budget.rupeesAMonth)
        }

    @Test
    fun `what the user eats is kept next to the amount`() =
        runTest(dispatcher) {
            budgets.change(FoodBudget(rupeesAMonth = 3_600))
            val viewModel = open()
            viewModel.choose(DietFilter.WITH_EGGS)
            runCurrent()
            assertEquals(
                FoodBudget(3_600, DietFilter.WITH_EGGS),
                budgets.all.value
                    .single()
                    .budget,
            )
            budgets.canSave = false
            viewModel.choose(DietFilter.EVERYTHING)
            runCurrent()
            assertTrue(viewModel.now().changeFailed)
            assertEquals(DietFilter.WITH_EGGS, viewModel.now().budget.diet)
        }

    @Test
    fun `offers what most meals need for the kitchen, and nothing moves`() =
        runTest(dispatcher) {
            kitchen.change { it.putAway(setOf(Rajma.id), today) }
            val viewModel = open()
            val before = viewModel.kitchen()
            assertEquals("Rajma" to true, before.first())
            assertEquals(setOf("Rice" to false, "Roti" to false), before.drop(1).toSet())
            viewModel.change(Rice, isAtHome = true)
            viewModel.change(Rajma, isAtHome = false)
            kitchen.change { it.putAway(setOf(almonds.id), today) }
            runCurrent()
            val after = viewModel.kitchen()
            assertEquals("Almonds come last", before.map { it.first } + "Almonds", after.map { it.first })
            assertEquals(setOf("Rice", "Almonds"), after.filter { it.second }.map { it.first }.toSet())
            assertEquals("No meal needs them", 1, open().now().moreAtHome)
        }

    @Test
    fun `asks for prices until a full day is possible`() =
        runTest(dispatcher) {
            val viewModel = open()
            assertEquals(3, viewModel.now().foodsOfMeals)
            assertEquals(1, viewModel.now().missingForADay)
            assertTrue(viewModel.now().needsPrices)
            val first = viewModel.now().missing.first()
            prices.save(listOf(first.price(60)))
            runCurrent()
            assertEquals(0, viewModel.now().missingForADay)
            assertFalse(viewModel.now().needsPrices)
            assertEquals("The others can come later", 2, viewModel.now().missing.size)
            assertEquals(listOf(first), viewModel.now().prices.map { it.food })
        }

    private fun BudgetViewModel.now(): BudgetState = checkNotNull(state.value)

    private fun BudgetViewModel.kitchen() = now().kitchen.map { it.food.name to it.isAtHome }

    private fun TestScope.open(): BudgetViewModel {
        val book = priceBook(FakeFoodDiaryRepository(), clock, prices, foods)
        val source = budgetSource(foods, meals, book, clock, budgets, kitchen = kitchen)
        val viewModel = BudgetViewModel(source, budgets, kitchen, SavedStateHandle(), dispatcher)
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }
}
