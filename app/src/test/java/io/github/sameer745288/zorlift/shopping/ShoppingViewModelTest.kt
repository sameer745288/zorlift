package io.github.sameer745288.zorlift.shopping

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.budget.FakePriceRepository
import io.github.sameer745288.zorlift.budget.price
import io.github.sameer745288.zorlift.budget.priceBook
import io.github.sameer745288.zorlift.domain.food.CostTotal
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.Recipe
import io.github.sameer745288.zorlift.domain.food.putAway
import io.github.sameer745288.zorlift.domain.food.putOnList
import io.github.sameer745288.zorlift.meals.FakeMealPlanRepository
import io.github.sameer745288.zorlift.meals.Rajma
import io.github.sameer745288.zorlift.meals.RiceTwice
import io.github.sameer745288.zorlift.meals.TwoRoti
import io.github.sameer745288.zorlift.meals.plannedMeal
import io.github.sameer745288.zorlift.nutrition.FakeFoodDiaryRepository
import io.github.sameer745288.zorlift.nutrition.FakeFoodRepository
import io.github.sameer745288.zorlift.nutrition.Rice
import io.github.sameer745288.zorlift.nutrition.Roti
import io.github.sameer745288.zorlift.recipe.EggRoll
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
class ShoppingViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val zone = ZoneId.systemDefault()
    private val now = LocalDateTime.of(2026, 12, 31, 12, 0)
    private val today = now.toLocalDate()
    private val kitchen = FakeKitchenRepository()
    private val diary = FakeFoodDiaryRepository()
    private val prices = FakePriceRepository()
    private val foods = FakeFoodRepository(Rice, Roti, Rajma)
    private val plan =
        FakeMealPlanRepository(
            diary,
            plannedMeal(today, Meal.DINNER, TwoRoti),
            plannedMeal(today.plusDays(1), Meal.LUNCH, RiceTwice),
        )

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `starts with what the plan needs and makes a list of it`() =
        runTest(dispatcher) {
            val handle = SavedStateHandle()
            val viewModel = open(handle)
            val start = viewModel.picking()
            assertEquals(2, start.plannedMeals)
            assertEquals(listOf(PlainRice to 2), start.fromPlan.map { it.recipe to it.halfServings })
            assertEquals(listOf(EggRoll to 0), start.others.map { it.recipe to it.halfServings })
            assertEquals(listOf(Roti to 80, Rice to 100), start.nextToThem.map { it.food to it.grams })
            assertFalse("There is no list to go back to", start.hasList)

            viewModel.more(start.fromPlan.single())
            viewModel.more(start.others.single())
            viewModel.want(start.nextToThem.first(), isWanted = false)
            runCurrent()
            assertEquals("Android closed the app", 6, open(handle).picking().halfServings)
            assertNull("Not saved yet", kitchen.kitchen.value.list)

            viewModel.makeList()
            runCurrent()
            val list = viewModel.listing()
            assertEquals(2 to 6, list.recipes to list.halfServings)
            // Two servings with 150 g each and 100 g of cooked rice, and the roti of one roll.
            assertEquals(
                mapOf("Rice" to 336, "Roti" to 160),
                list.items.toBuy.associate { it.food.name to it.grams },
            )
            assertFalse(list.isOutdated)
        }

    @Test
    fun `says what is left to pay, and what has no price`() =
        runTest(dispatcher) {
            val viewModel = open()
            assertNull("There are no prices", viewModel.picking().cost)
            prices.save(listOf(Rice.price(60)))
            runCurrent()
            assertEquals(CostTotal(paise = 1_116, withoutPrice = 1), viewModel.picking().cost)
            viewModel.makeList()
            runCurrent()
            // One serving with 150 g, and 36 g for 100 g of cooked rice.
            val cost = checkNotNull(viewModel.listing().cost)
            assertEquals(CostTotal(paise = 1_116, withoutPrice = 1), cost.left)
            assertEquals(listOf(Roti), cost.withoutPrice)
            assertEquals(mapOf(Rice.id to 1_116), cost.ofFoods)

            viewModel.tick(
                viewModel
                    .listing()
                    .items.toBuy
                    .first { it.food == Rice },
                isTicked = true,
            )
            runCurrent()
            val left = checkNotNull(viewModel.listing().cost)
            assertTrue("Nobody knows", left.left.isUnknown)
            assertEquals("It still says what it was", mapOf(Rice.id to 1_116), left.ofFoods)
        }

    @Test
    fun `what was added by hand has no amount to pay for`() =
        runTest(dispatcher) {
            plan.planned.value = emptyList()
            prices.save(listOf(Rice.price(60)))
            val viewModel = openList()
            kitchen.change { it.putOnList(Rajma.id) }
            runCurrent()
            assertEquals(
                listOf(Rajma),
                viewModel
                    .listing()
                    .items.toBuy
                    .map { it.food },
            )
            assertEquals(ListCost(CostTotal(0, 0), emptyList(), emptyMap()), viewModel.listing().cost)
        }

    @Test
    fun `without a plan nothing is picked`() =
        runTest(dispatcher) {
            plan.planned.value = emptyList()
            val viewModel = open()
            val start = viewModel.picking()
            assertTrue(start.isNothingPicked)
            assertEquals(listOf(PlainRice, EggRoll), start.others.map { it.recipe })
            viewModel.fewer(start.others.first())
            runCurrent()
            assertTrue("Not less than nothing", viewModel.picking().isNothingPicked)
            viewModel.makeList()
            runCurrent()
            assertEquals(0, viewModel.listing().recipes)
        }

    @Test
    fun `half a serving becomes a whole one`() =
        runTest(dispatcher) {
            val viewModel = open()
            val recipe = viewModel.picking().others.single()
            viewModel.more(recipe.copy(halfServings = 3))
            runCurrent()
            assertEquals(
                4,
                viewModel
                    .picking()
                    .others
                    .single()
                    .halfServings,
            )
            viewModel.fewer(recipe.copy(halfServings = 3))
            runCurrent()
            assertEquals(
                2,
                viewModel
                    .picking()
                    .others
                    .single()
                    .halfServings,
            )
            viewModel.more(recipe.copy(halfServings = 56))
            runCurrent()
            assertEquals(
                "28 servings",
                56,
                viewModel
                    .picking()
                    .others
                    .single()
                    .halfServings,
            )
        }

    @Test
    fun `what is in the bag goes into the kitchen, and comes back`() =
        runTest(dispatcher) {
            val viewModel = openList()
            val (rice, roti) = viewModel.listing().items.toBuy
            viewModel.tick(rice, isTicked = true)
            viewModel.tick(roti, isTicked = true)
            runCurrent()
            assertEquals("Both count", 2, viewModel.listing().inTheBag)
            viewModel.tick(roti, isTicked = false)
            runCurrent()

            viewModel.putInKitchen()
            viewModel.putInKitchen()
            runCurrent()
            assertEquals(ListChange.PutAway(foods = 1), viewModel.listing().undoable)
            assertEquals(
                listOf("Roti"),
                viewModel
                    .listing()
                    .items.toBuy
                    .map { it.food.name },
            )
            assertEquals(
                listOf("Rice"),
                viewModel
                    .listing()
                    .items.atHome
                    .map { it.food.name },
            )

            viewModel.undo()
            runCurrent()
            assertNull(viewModel.listing().undoable)
            assertEquals(
                listOf(true, false),
                viewModel
                    .listing()
                    .items.toBuy
                    .map { it.isTicked },
            )
        }

    @Test
    fun `what runs low is on the list again`() =
        runTest(dispatcher) {
            kitchen.kitchen.value = kitchen.kitchen.value.putAway(setOf(Rice.id), today)
            val viewModel = openList()
            viewModel.runsLow(
                viewModel
                    .listing()
                    .items.atHome
                    .single(),
            )
            runCurrent()
            assertEquals(
                listOf("Rice", "Roti"),
                viewModel
                    .listing()
                    .items.toBuy
                    .map { it.food.name },
            )
        }

    @Test
    fun `undo does not take back that something runs low`() =
        runTest(dispatcher) {
            val viewModel = openList()
            viewModel.tick(
                viewModel
                    .listing()
                    .items.toBuy
                    .first(),
                isTicked = true,
            )
            runCurrent()
            viewModel.putInKitchen()
            runCurrent()
            viewModel.runsLow(
                viewModel
                    .listing()
                    .items.atHome
                    .single(),
            )
            runCurrent()
            assertNull(viewModel.listing().undoable)
            assertTrue(
                viewModel
                    .listing()
                    .items.toBuy
                    .first()
                    .isRunningLow,
            )
        }

    @Test
    fun `a food can be added by hand and taken off again`() =
        runTest(dispatcher) {
            val viewModel = openList()
            val clock = Clock.fixed(now.atZone(zone).toInstant(), zone)
            FindFoodViewModel(FindFoodFor.SHOPPING_LIST, foods, diary, kitchen, clock, SavedStateHandle()).pick(Rajma)
            runCurrent()
            val rajma =
                viewModel
                    .listing()
                    .items.toBuy
                    .single { it.food == Rajma }
            assertTrue(rajma.isAdded)
            assertNull("No meal needs it", rajma.grams)
            viewModel.takeOff(rajma)
            runCurrent()
            assertEquals(
                listOf("Rice", "Roti"),
                viewModel
                    .listing()
                    .items.toBuy
                    .map { it.food.name },
            )
        }

    @Test
    fun `a recipe goes on the list, and off it again`() =
        runTest(dispatcher) {
            openList()
            val handle = SavedStateHandle()
            val viewModel = open(handle, recipe = PlainRice)
            assertEquals(ListChange.Added("Plain rice"), viewModel.listing().undoable)
            assertEquals("One is planned", 6, viewModel.listing().halfServings)
            assertEquals("Not twice", 6, open(handle, recipe = PlainRice).listing().halfServings)
            viewModel.undo()
            runCurrent()
            assertEquals(2, viewModel.listing().halfServings)
            assertNull(viewModel.listing().undoable)
        }

    @Test
    fun `without a list a recipe is picked next to what is planned`() =
        runTest(dispatcher) {
            assertEquals(6, open(recipe = PlainRice).picking().halfServings)
            val viewModel = open(recipe = EggRoll)
            assertEquals(6, viewModel.picking().halfServings)
            assertNull(kitchen.kitchen.value.list)
            openList()
            assertEquals("The list is over", 4, open(at = now.plusDays(8), recipe = EggRoll).picking().halfServings)
        }

    @Test
    fun `another plan changes the list only when the user wants it`() =
        runTest(dispatcher) {
            val viewModel = openList()
            val (rice, roti) = viewModel.listing().items.toBuy
            viewModel.tick(rice, isTicked = true)
            viewModel.tick(roti, isTicked = true)
            runCurrent()
            plan.plan(today.plusDays(2), Meal.LUNCH, TwoRoti)
            runCurrent()
            assertTrue(viewModel.listing().isOutdated)
            assertEquals(
                "As it was",
                80,
                viewModel
                    .listing()
                    .items.toBuy
                    .last()
                    .grams,
            )

            viewModel.updateList()
            runCurrent()
            assertFalse(viewModel.listing().isOutdated)
            assertEquals(
                160,
                viewModel
                    .listing()
                    .items.toBuy
                    .last()
                    .grams,
            )
            assertEquals(
                "More roti than in the bag",
                listOf(true, false),
                viewModel
                    .listing()
                    .items.toBuy
                    .map { it.isTicked },
            )
        }

    @Test
    fun `picking something else can be left without a change`() =
        runTest(dispatcher) {
            val viewModel = openList()
            val before = kitchen.kitchen.value
            viewModel.changeRecipes()
            runCurrent()
            assertTrue(viewModel.picking().hasList)
            viewModel.more(viewModel.picking().others.single())
            runCurrent()
            viewModel.backToList()
            runCurrent()
            assertEquals(1, viewModel.listing().recipes)
            assertEquals(before, kitchen.kitchen.value)
            viewModel.changeRecipes()
            runCurrent()
            assertEquals(
                "Starts again",
                0,
                viewModel
                    .picking()
                    .others
                    .single()
                    .halfServings,
            )
        }

    @Test
    fun `an old list stays until everything on it is bought`() =
        runTest(dispatcher) {
            openList()
            assertTrue(open(at = now.plusDays(8)).state.value is ShoppingState.Listing)
            val viewModel = open()
            viewModel
                .listing()
                .items.toBuy
                .forEach { viewModel.tick(it, isTicked = true) }
            runCurrent()
            viewModel.putInKitchen()
            runCurrent()
            assertTrue(open(at = now.plusDays(2)).state.value is ShoppingState.Listing)
            assertTrue(open(at = now.plusDays(8)).state.value is ShoppingState.Picking)
        }

    @Test
    fun `says when nothing was saved`() =
        runTest(dispatcher) {
            val viewModel = open()
            kitchen.canSave = false
            viewModel.makeList()
            runCurrent()
            assertTrue(viewModel.picking().changeFailed)
            kitchen.canSave = true
            viewModel.makeList()
            runCurrent()
            assertFalse(viewModel.listing().changeFailed)
        }

    private fun ShoppingViewModel.picking() = state.value as ShoppingState.Picking

    private fun ShoppingViewModel.listing() = state.value as ShoppingState.Listing

    private fun TestScope.openList(): ShoppingViewModel =
        open().also {
            it.makeList()
            runCurrent()
        }

    private fun TestScope.open(
        handle: SavedStateHandle = SavedStateHandle(),
        at: LocalDateTime = now,
        recipe: Recipe? = null,
    ): ShoppingViewModel {
        val clock = Clock.fixed(at.atZone(zone).toInstant(), zone)
        val source =
            ShoppingSource(
                kitchen = kitchen,
                foods = foods,
                recipes = FakeRecipeRepository(PlainRice, EggRoll),
                plan = plan,
                diary = diary,
                book = priceBook(diary, clock, prices, foods),
                clock = clock,
            )
        val viewModel = ShoppingViewModel(recipe?.id, servings = 2, source, kitchen, clock, handle)
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }
}
