package io.github.sameer745288.zorlift.budget

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.FoodPrice
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.SaleUnit
import io.github.sameer745288.zorlift.domain.food.SoldBy
import io.github.sameer745288.zorlift.meals.FakeMealRepository
import io.github.sameer745288.zorlift.meals.Rajma
import io.github.sameer745288.zorlift.meals.RajmaMeal
import io.github.sameer745288.zorlift.meals.RiceTwice
import io.github.sameer745288.zorlift.meals.TwoRoti
import io.github.sameer745288.zorlift.nutrition.FakeFoodDiaryRepository
import io.github.sameer745288.zorlift.nutrition.FakeFoodRepository
import io.github.sameer745288.zorlift.nutrition.Rice
import io.github.sameer745288.zorlift.nutrition.Roti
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
import org.junit.runner.RunWith
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class PriceViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val zone = ZoneId.systemDefault()
    private val now = LocalDateTime.of(2026, 12, 31, 12, 0)
    private val today = now.toLocalDate()
    private val clock = Clock.fixed(now.atZone(zone).toInstant(), zone)
    private val rajma = RajmaMeal.copy(goodFor = listOf(Meal.LUNCH))
    private val foods = FakeFoodRepository(Rice, Roti, Rajma)
    private val meals = FakeMealRepository(TwoRoti, RiceTwice, rajma)
    private val prices = FakePriceRepository()
    private val book = priceBook(FakeFoodDiaryRepository(), clock, prices, foods)
    private val source = BudgetSource(foods, meals, book, FakeBudgetRepository(today), clock)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `nothing is filled in, and nothing is saved without both numbers`() =
        runTest(dispatcher) {
            val viewModel = open(Rice)
            assertEquals(PriceDraft(), viewModel.state.value?.draft)
            viewModel.changePaid(6_000)
            viewModel.save(goesOn = false)
            viewModel.choose(500)
            viewModel.changePaid(0)
            runCurrent()
            assertNull("Nothing is free", viewModel.state.value?.price)
            viewModel.save(goesOn = false)
            runCurrent()
            assertEquals(emptyList<FoodPrice>(), prices.all.value)
            assertNull(viewModel.saved.value)
        }

    @Test
    fun `works out what a kilo and a portion cost`() =
        runTest(dispatcher) {
            val viewModel = open(Rice)
            viewModel.changePaid(3_500)
            viewModel.choose(500)
            runCurrent()
            val state = checkNotNull(viewModel.state.value)
            assertEquals(7_000, state.price?.paisePerUnit)
            assertEquals("36 g of raw rice", "rice-cooked" to 249, state.example?.let { it.variant.id to it.paise })
        }

    @Test
    fun `goes on with the food that completes a day soonest`() =
        runTest(dispatcher) {
            val viewModel = open(Rice)
            viewModel.changePaid(3_500)
            viewModel.choose(500)
            runCurrent()
            assertEquals("Rice fills lunch, and roti the rest", Roti, viewModel.state.value?.next)
            prices.canSave = false
            viewModel.save(goesOn = true)
            runCurrent()
            assertEquals(true, viewModel.state.value?.saveFailed)
            assertNull(viewModel.saved.value)
            prices.canSave = true
            repeat(2) { viewModel.save(goesOn = true) }
            runCurrent()
            assertEquals(PriceSaved(nextFoodId = Roti.id), viewModel.saved.value)
            assertEquals(listOf(FoodPrice(Rice.id, today, 3_500, SaleUnit.WEIGHT, 500, 500)), prices.all.value)
        }

    @Test
    fun `a price that is there is changed on its own, and the old one is kept`() =
        runTest(dispatcher) {
            val old = Rice.price(60, since = today.minusDays(9), amount = 2_000)
            prices.save(listOf(old))
            val viewModel = open(Rice)
            val state = checkNotNull(viewModel.state.value)
            assertEquals(PriceDraft(paise = 6_000, amount = 2_000, isOther = true), state.draft)
            assertEquals(false, state.isChanged)
            assertNull("There is nothing to go on with", state.next)
            viewModel.choose(1_000)
            runCurrent()
            assertEquals(true, viewModel.state.value?.isChanged)
            viewModel.save(goesOn = false)
            runCurrent()
            assertEquals(PriceSaved(nextFoodId = null), viewModel.saved.value)
            assertEquals(listOf(old, Rice.price(60, since = today)), prices.all.value)
        }

    @Test
    fun `the same price again is no new one`() =
        runTest(dispatcher) {
            val old = Rice.price(60, since = today.minusDays(9))
            prices.save(listOf(old))
            val viewModel = open(Rice)
            viewModel.save(goesOn = false)
            runCurrent()
            assertEquals(PriceSaved(nextFoodId = null), viewModel.saved.value)
            assertEquals(listOf(old), prices.all.value)
        }

    @Test
    fun `a removed price can be taken back with its past`() =
        runTest(dispatcher) {
            val all = listOf(Rice.price(50, since = today.minusDays(30)), Rice.price(60, since = today.minusDays(9)))
            prices.save(all)
            val viewModel = open(Rice)
            viewModel.remove()
            runCurrent()
            assertEquals(emptyList<FoodPrice>(), prices.all.value)
            val removed = checkNotNull(viewModel.state.value)
            assertTrue(removed.isRemoved)
            assertEquals(PriceDraft(), removed.draft)
            viewModel.undo()
            runCurrent()
            assertEquals(all, prices.all.value)
            val back = checkNotNull(viewModel.state.value)
            assertEquals(false, back.isRemoved)
            assertEquals(6_000, back.draft.paise)
        }

    @Test
    fun `another amount is typed, in the unit of the food`() =
        runTest(dispatcher) {
            val eggs = Roti.copy(id = "egg", soldBy = SoldBy(SaleUnit.PORTION, 40))
            foods.all.value += eggs
            val viewModel = open(eggs)
            viewModel.changePaid(18_000)
            viewModel.typeAmount(24)
            viewModel.chooseOther()
            viewModel.typeAmount(24)
            viewModel.chooseOther()
            runCurrent()
            val state = checkNotNull(viewModel.state.value)
            assertEquals(FoodPrice("egg", today, 18_000, SaleUnit.PORTION, amount = 24, grams = 960), state.price)
            assertEquals(750, state.price?.paisePerUnit)
            assertNull("One of them says it all", state.example)
            viewModel.typeAmount(FoodPrice.MOST_AMOUNT + 1)
            runCurrent()
            assertNull(viewModel.state.value?.price)
        }

    private fun TestScope.open(food: Food): PriceViewModel {
        val viewModel = PriceViewModel(food.id, source, book, SavedStateHandle())
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }
}
