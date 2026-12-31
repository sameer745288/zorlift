package io.github.sameer745288.zorlift.shopping

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.budget.priceBook
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.ShopSection
import io.github.sameer745288.zorlift.domain.food.runLow
import io.github.sameer745288.zorlift.meals.FakeMealPlanRepository
import io.github.sameer745288.zorlift.meals.Rajma
import io.github.sameer745288.zorlift.meals.TwoRoti
import io.github.sameer745288.zorlift.meals.plannedMeal
import io.github.sameer745288.zorlift.nutrition.FakeFoodDiaryRepository
import io.github.sameer745288.zorlift.nutrition.FakeFoodRepository
import io.github.sameer745288.zorlift.nutrition.Rice
import io.github.sameer745288.zorlift.nutrition.Roti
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
class KitchenViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val zone = ZoneId.systemDefault()
    private val now = LocalDateTime.of(2026, 12, 31, 12, 0)
    private val kitchen = FakeKitchenRepository()
    private val diary = FakeFoodDiaryRepository()
    private val foods =
        FakeFoodRepository(Rice, Rajma, Roti.copy(shopSection = ShopSection.VEGETABLES_AND_FRUIT, name = "Onion"))

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `shows what recipes and planned meals need`() =
        runTest(dispatcher) {
            assertEquals(listOf("Rice" to false, "Onion" to false), open().foods())
        }

    @Test
    fun `a tap changes what is at home, and nothing moves`() =
        runTest(dispatcher) {
            val viewModel = open()
            viewModel.change(Rice, isAtHome = true)
            viewModel.change(Roti, isAtHome = true)
            runCurrent()
            assertEquals(listOf("Rice" to true, "Onion" to true), viewModel.foods())
            viewModel.change(Rice, isAtHome = false)
            runCurrent()
            assertEquals(listOf("Rice" to false, "Onion" to true), viewModel.foods())
            viewModel.change(Rice, isAtHome = true)
            runCurrent()
            assertEquals(
                "Dry food stays, fresh food does not",
                listOf("Rice" to true, "Onion" to false),
                open(at = now.plusDays(7)).foods(),
            )
        }

    @Test
    fun `what runs low stands apart until it is there again`() =
        runTest(dispatcher) {
            kitchen.change { it.runLow(Rice.id, now.toLocalDate()) }
            val viewModel = open()
            assertEquals(
                listOf(Rice),
                viewModel.state.value
                    ?.runningLow,
            )
            assertEquals(listOf("Onion" to false), viewModel.foods())
            viewModel.change(Rice, isAtHome = true)
            runCurrent()
            assertEquals(listOf("Rice" to true, "Onion" to false), viewModel.foods())
        }

    @Test
    fun `a food that no recipe needs can be added`() =
        runTest(dispatcher) {
            val finder = FindFoodViewModel(FindFoodFor.KITCHEN, foods, diary, kitchen, clock(now), SavedStateHandle())
            backgroundScope.launch { finder.search.collect {} }
            finder.search("raj")
            runCurrent()
            val found =
                checkNotNull(finder.search.value)
                    .content.foods
                    .single()
                    .food
            assertEquals(Rajma, found)
            kitchen.canSave = false
            finder.pick(found)
            runCurrent()
            assertTrue(finder.saveFailed.value)
            assertFalse(finder.isDone.value)
            kitchen.canSave = true
            finder.pick(found)
            runCurrent()
            assertTrue(finder.isDone.value)
            assertEquals(listOf("Rice" to false, "Rajma" to true, "Onion" to false), open().foods())
        }

    @Test
    fun `says when nothing was saved`() =
        runTest(dispatcher) {
            val viewModel = open()
            kitchen.canSave = false
            viewModel.change(Rice, isAtHome = true)
            runCurrent()
            assertEquals(true, viewModel.state.value?.changeFailed)
        }

    private fun KitchenViewModel.foods() =
        state.value
            ?.foods
            ?.map { it.food.name to it.isAtHome }

    private fun clock(at: LocalDateTime) = Clock.fixed(at.atZone(zone).toInstant(), zone)

    private fun TestScope.open(at: LocalDateTime = now): KitchenViewModel {
        val source =
            ShoppingSource(
                kitchen = kitchen,
                foods = foods,
                recipes = FakeRecipeRepository(PlainRice),
                plan = FakeMealPlanRepository(diary, plannedMeal(now.toLocalDate(), Meal.DINNER, TwoRoti)),
                diary = diary,
                book = priceBook(diary, clock(at)),
                clock = clock(at),
            )
        val viewModel = KitchenViewModel(source, kitchen)
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }
}
