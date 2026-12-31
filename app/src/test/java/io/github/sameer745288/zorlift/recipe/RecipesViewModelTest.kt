package io.github.sameer745288.zorlift.recipe

import androidx.lifecycle.SavedStateHandle
import io.github.sameer745288.zorlift.budget.FakeBudgetRepository
import io.github.sameer745288.zorlift.budget.FakePriceRepository
import io.github.sameer745288.zorlift.budget.budgetSource
import io.github.sameer745288.zorlift.budget.price
import io.github.sameer745288.zorlift.budget.priceBook
import io.github.sameer745288.zorlift.domain.food.DailyTargets
import io.github.sameer745288.zorlift.domain.food.DietFilter
import io.github.sameer745288.zorlift.domain.food.FoodBudget
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.RecipeFilter
import io.github.sameer745288.zorlift.meals.FakeMealRepository
import io.github.sameer745288.zorlift.nutrition.FakeFoodDiaryRepository
import io.github.sameer745288.zorlift.nutrition.FakeFoodRepository
import io.github.sameer745288.zorlift.nutrition.FakeTargetRepository
import io.github.sameer745288.zorlift.nutrition.Rice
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class RecipesViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val evening = LocalDateTime.of(2026, 12, 30, 18, 0)
    private val lunch = eaten("lunch", evening.minusHours(5), Meal.LUNCH, Rice, grams = 1_100)
    private val recipes = FakeRecipeRepository(PlainRice, EggRoll)
    private val foods = FakeFoodRepository(Rice, Roti)
    private val prices = FakePriceRepository()
    private val budgets = FakeBudgetRepository(evening.toLocalDate())
    private val targets = FakeTargetRepository(evening.toLocalDate(), DailyTargets(kcal = 2_000))

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `filters and the search work together`() =
        runTest(dispatcher) {
            val viewModel = open()
            assertEquals(listOf(PlainRice, EggRoll), viewModel.ready.recipes)
            viewModel.choose(DietFilter.VEGETARIAN)
            runCurrent()
            assertEquals(listOf(PlainRice), viewModel.ready.recipes)
            viewModel.choose(RecipeFilter.SAVED)
            runCurrent()
            assertEquals(emptyList<Any>(), viewModel.ready.recipes)
            viewModel.choose(DietFilter.WITH_EGGS)
            runCurrent()
            assertEquals(listOf(EggRoll), viewModel.ready.recipes)
            viewModel.choose(RecipeFilter.ALL)
            viewModel.search("chaval")
            runCurrent()
            assertEquals("By what is in it", listOf(PlainRice), viewModel.ready.recipes)
        }

    @Test
    fun `there is a filter for own recipes once there are some`() =
        runTest(dispatcher) {
            val viewModel = open()
            assertFalse(RecipeFilter.OWN in viewModel.ready.filters)
            val own = PlainRice.copy(id = "own", isOwn = true)
            recipes.all.value += own
            runCurrent()
            assertEquals(RecipeFilter.entries - RecipeFilter.CHEAP, viewModel.ready.filters)
            viewModel.choose(RecipeFilter.OWN)
            runCurrent()
            assertEquals(listOf(own), viewModel.ready.recipes)
        }

    @Test
    fun `the evening suggests what fits, until dinner is logged`() =
        runTest(dispatcher) {
            val diary = FakeFoodDiaryRepository(lunch)
            val viewModel = open(diary = diary)
            assertEquals(
                "Vegetarian unless asked",
                Tonight(PlainRice, kcalLeft = 570, paise = null, paiseLeft = null),
                viewModel.ready.tonight,
            )
            viewModel.choose(DietFilter.WITH_EGGS)
            runCurrent()
            assertEquals(
                "More protein",
                Tonight(EggRoll, kcalLeft = 570, paise = null, paiseLeft = null),
                viewModel.ready.tonight,
            )
            viewModel.search("rice")
            runCurrent()
            assertNull("Out of the way of a search", viewModel.ready.tonight)

            viewModel.search("")
            diary.save(listOf(lunch.copy(id = "dinner", meal = Meal.DINNER, nutrition = lunch.nutrition.of(1))))
            runCurrent()
            assertNull(viewModel.ready.tonight)
        }

    @Test
    fun `nothing is suggested when Zorlift cannot know what is left`() =
        runTest(dispatcher) {
            assertNull("Too early", open(at = evening.withHour(12)).ready.tonight)
            val unknown = lunch.copy(nutrition = lunch.nutrition.copy(kcalTenths = null))
            assertNull("No calories", open(diary = FakeFoodDiaryRepository(unknown)).ready.tonight)
            targets.change(DailyTargets(proteinGrams = 120))
            assertNull("No target", open().ready.tonight)
        }

    @Test
    fun `prices say what a serving costs, and what fits the budget tonight`() =
        runTest(dispatcher) {
            val diary = FakeFoodDiaryRepository(lunch.copy(paise = 10_600))
            val viewModel = open(diary = diary)
            assertFalse(RecipeFilter.CHEAP in viewModel.ready.filters)
            budgets.change(FoodBudget(rupeesAMonth = 3_600))
            // 150 g of rice in a serving.
            prices.save(listOf(Rice.price(60)))
            runCurrent()
            assertTrue(RecipeFilter.CHEAP in viewModel.ready.filters)
            assertEquals(mapOf(PlainRice.id to 900), viewModel.ready.paise)
            assertEquals(Tonight(PlainRice, 570, paise = 900, paiseLeft = 1_400), viewModel.ready.tonight)

            viewModel.choose(RecipeFilter.CHEAP)
            runCurrent()
            assertEquals("Nobody knows what the egg roll costs", listOf(PlainRice), viewModel.ready.recipes)
            viewModel.choose(RecipeFilter.ALL)
            prices.save(listOf(Rice.price(100)))
            runCurrent()
            assertNull("Too much for tonight", viewModel.ready.tonight)

            val unknown = open(diary = FakeFoodDiaryRepository(lunch))
            assertEquals("Lunch had no price", Tonight(PlainRice, 570, 1_500, null), unknown.ready.tonight)
        }

    private val RecipesViewModel.ready get() = state.value.content as RecipesContent.Ready

    private fun TestScope.open(
        at: LocalDateTime = evening,
        diary: FakeFoodDiaryRepository = FakeFoodDiaryRepository(lunch),
    ): RecipesViewModel {
        val clock = Clock.fixed(at.atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault())
        val book = priceBook(diary, clock, prices, foods, recipes)
        val source = budgetSource(foods, FakeMealRepository(), book, clock, budgets, targets)
        val viewModel = RecipesViewModel(recipes, diary, source, clock, SavedStateHandle())
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }
}
