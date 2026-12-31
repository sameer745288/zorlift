package io.github.sameer745288.zorlift.recipe

import androidx.lifecycle.SavedStateHandle
import io.github.sameer745288.zorlift.budget.FakePriceRepository
import io.github.sameer745288.zorlift.budget.price
import io.github.sameer745288.zorlift.budget.priceBook
import io.github.sameer745288.zorlift.domain.food.Cooking
import io.github.sameer745288.zorlift.domain.food.CostTotal
import io.github.sameer745288.zorlift.domain.food.Eaten
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.SingleRecipe
import io.github.sameer745288.zorlift.domain.food.putAway
import io.github.sameer745288.zorlift.meals.FakeMealPlanRepository
import io.github.sameer745288.zorlift.meals.PlanPlace
import io.github.sameer745288.zorlift.nutrition.FakeFoodDiaryRepository
import io.github.sameer745288.zorlift.nutrition.FakeFoodRepository
import io.github.sameer745288.zorlift.nutrition.FoodLog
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class RecipeViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.of(2026, 12, 30)
    private val recipes = FakeRecipeRepository(PlainRice, EggRoll)
    private val diary = FakeFoodDiaryRepository()
    private val plan = FakeMealPlanRepository(diary)
    private val stove = FakeCookingRepository()
    private val kitchen = FakeKitchenRepository()
    private val prices = FakePriceRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `starts with the servings of the recipe and stays between 1 and 8`() =
        runTest(dispatcher) {
            val handle = SavedStateHandle()
            val viewModel = open(handle = handle)
            assertEquals(
                RecipeState(PlainRice, people = 2, meal = Meal.DINNER, changeFailed = false),
                viewModel.state.value,
            )
            viewModel.cookFor(9)
            runCurrent()
            assertEquals(8, viewModel.state.value?.people)
            assertEquals("Android closed the app", 8, open(handle = handle).state.value?.people)
            viewModel.cookFor(0)
            runCurrent()
            assertEquals(1, viewModel.state.value?.people)
        }

    @Test
    fun `knows which ingredients are at home`() =
        runTest(dispatcher) {
            val viewModel = open()
            assertEquals(emptySet<String>(), viewModel.state.value?.atHome)
            kitchen.change { it.putAway(setOf(Rice.id, Roti.id), today) }
            runCurrent()
            assertEquals("Only its own", setOf(Rice.id), viewModel.state.value?.atHome)
        }

    @Test
    fun `says what a serving costs, and what is still to buy for everybody`() =
        runTest(dispatcher) {
            val roti = EggRoll.ingredients.single()
            recipes.all.value = listOf(PlainRice.copy(ingredients = PlainRice.ingredients + roti))
            val viewModel = open()
            assertNull(viewModel.state.value?.toBuy)
            prices.save(listOf(Rice.price(60)))
            runCurrent()
            assertNull("Nobody knows what the roti cost", viewModel.state.value?.paise)
            assertEquals(CostTotal(paise = 1_800, withoutPrice = 1), viewModel.state.value?.toBuy)

            prices.save(listOf(Roti.price(100)))
            viewModel.cookFor(4)
            runCurrent()
            assertEquals("150 g of rice and 80 g of roti", 1_700, viewModel.state.value?.paise)
            assertEquals(CostTotal(paise = 6_800, withoutPrice = 0), viewModel.state.value?.toBuy)
            kitchen.change { it.putAway(setOf(Rice.id), today) }
            runCurrent()
            assertEquals(CostTotal(paise = 3_200, withoutPrice = 0), viewModel.state.value?.toBuy)
            assertEquals("Cooking still uses it", 1_700, viewModel.state.value?.paise)
        }

    @Test
    fun `the heart says when it could not be saved`() =
        runTest(dispatcher) {
            val viewModel = open()
            recipes.canSave = false
            viewModel.changeSaved(true)
            runCurrent()
            assertEquals(
                RecipeState(PlainRice, people = 2, meal = Meal.DINNER, changeFailed = true),
                viewModel.state.value,
            )
            recipes.canSave = true
            viewModel.changeSaved(true)
            runCurrent()
            val saved = PlainRice.copy(isSaved = true)
            assertEquals(
                RecipeState(saved, people = 2, meal = Meal.DINNER, changeFailed = false),
                viewModel.state.value,
            )
        }

    @Test
    fun `one serving goes to the meal of the hour, if the recipe suits it`() =
        runTest(dispatcher) {
            assertEquals(Meal.LUNCH, open(hour = 13).state.value?.meal)
            assertEquals("Its usual meal", Meal.LUNCH, open(hour = 8).state.value?.meal)
            assertEquals("The user came from there", Meal.SNACK, open(meal = Meal.SNACK).state.value?.meal)

            val viewModel = open()
            viewModel.cookFor(4)
            diary.canSave = false
            viewModel.addServing()
            runCurrent()
            assertEquals(true, viewModel.state.value?.changeFailed)
            assertFalse(viewModel.isDone.value)
            diary.canSave = true
            repeat(2) { viewModel.addServing() }
            runCurrent()
            assertTrue(viewModel.isDone.value)
            val entry = diary.entries.value.single()
            assertEquals(Eaten.OfRecipe(PlainRice.id, halfServings = 2), entry.eaten)
            assertEquals("Not of all four", PlainRice.serving, entry.nutrition)
            assertEquals(listOf(Meal.DINNER, today), listOf(entry.meal, entry.date))
        }

    @Test
    fun `the page knows that the user left in the middle of cooking`() =
        runTest(dispatcher) {
            val evening = today.atTime(20, 0).atZone(zone).toInstant()
            val cooking = Cooking(PlainRice.id, people = 2, step = 1, timers = emptyMap(), changedAt = evening)
            stove.current.value = cooking
            val viewModel = open()
            assertEquals(true, viewModel.state.value?.isCooking)
            assertEquals("Another recipe", false, open(id = EggRoll.id).state.value?.isCooking)
            stove.current.value = cooking.copy(changedAt = evening.minusSeconds(86_400))
            runCurrent()
            assertEquals("Forgotten", false, viewModel.state.value?.isCooking)
        }

    @Test
    fun `one serving goes on the plan and not into the diary`() =
        runTest(dispatcher) {
            val place = PlanPlace(today.plusDays(1), Meal.SNACK)
            val viewModel = open(planFor = place)
            repeat(2) { viewModel.planServing() }
            runCurrent()
            assertTrue(viewModel.isDone.value)
            val planned = plan.planned.value.single()
            assertEquals(place, PlanPlace(planned.date, planned.meal))
            assertEquals(SingleRecipe(PlainRice), planned.dish)
            assertTrue(diary.entries.value.isEmpty())
            assertFalse(viewModel.isPlannedForToday)
        }

    @Test
    fun `a recipe that is gone has no page`() =
        runTest(dispatcher) { assertNull(checkNotNull(open(id = "gone").state.value).recipe) }

    private fun TestScope.open(
        id: String = PlainRice.id,
        meal: Meal? = null,
        hour: Int = 20,
        handle: SavedStateHandle = SavedStateHandle(),
        planFor: PlanPlace? = null,
    ): RecipeViewModel {
        val clock = Clock.fixed(today.atTime(hour, 0).atZone(zone).toInstant(), zone)
        val book = priceBook(diary, clock, prices, FakeFoodRepository(Rice, Roti), recipes)
        val viewModel =
            RecipeViewModel(
                id,
                meal,
                planFor,
                recipes,
                plan,
                stove,
                kitchen,
                book,
                FoodLog(diary, plan, book, clock),
                clock,
                handle,
            )
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }
}
