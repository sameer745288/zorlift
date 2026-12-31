package io.github.sameer745288.zorlift.budget

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.domain.food.DailyTargets
import io.github.sameer745288.zorlift.domain.food.DayAnswer
import io.github.sameer745288.zorlift.domain.food.Diet
import io.github.sameer745288.zorlift.domain.food.DietFilter
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.FoodBudget
import io.github.sameer745288.zorlift.domain.food.FoodForm
import io.github.sameer745288.zorlift.domain.food.FoodVariant
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.MealPart
import io.github.sameer745288.zorlift.domain.food.Nutrition
import io.github.sameer745288.zorlift.domain.food.SetMeal
import io.github.sameer745288.zorlift.domain.food.Way
import io.github.sameer745288.zorlift.meals.FakeMealPlanRepository
import io.github.sameer745288.zorlift.meals.FakeMealRepository
import io.github.sameer745288.zorlift.nutrition.FakeFoodDiaryRepository
import io.github.sameer745288.zorlift.nutrition.FakeFoodRepository
import io.github.sameer745288.zorlift.nutrition.FakeTargetRepository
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

/** Each meal is 100 g of one food. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class DayViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val zone = ZoneId.systemDefault()
    private val now = LocalDateTime.of(2026, 12, 31, 12, 0)
    private val today = now.toLocalDate()
    private val clock = Clock.fixed(now.atZone(zone).toInstant(), zone)
    private val porridge = food("porridge", kcal = 500, protein = 20)
    private val rice = food("rice", kcal = 700, protein = 20)
    private val nuts = food("nuts", kcal = 300, protein = 10)
    private val dal = food("dal", kcal = 600, protein = 25)
    private val paneer = food("paneer", kcal = 600, protein = 30)
    private val chicken = food("chicken", kcal = 600, protein = 55, Diet.NON_VEG)
    private val all = listOf(porridge, rice, nuts, dal, paneer, chicken)
    private val foods = FakeFoodRepository(*all.toTypedArray())
    private val meals =
        FakeMealRepository(
            meal(porridge, Meal.BREAKFAST),
            meal(rice, Meal.LUNCH),
            meal(nuts, Meal.SNACK),
            meal(dal, Meal.DINNER),
            meal(paneer, Meal.DINNER),
            meal(chicken, Meal.DINNER),
        )
    private val prices =
        FakePriceRepository(
            porridge.price(200),
            rice.price(300),
            nuts.price(100),
            dal.price(150),
            paneer.price(400),
            chicken.price(500),
        )
    private val budgets = FakeBudgetRepository(today, FoodBudget(rupeesAMonth = 3_300))
    private val targets = FakeTargetRepository(today, DailyTargets(kcal = 2_100, proteinGrams = 78))

    private val diary = FakeFoodDiaryRepository()
    private val plan = FakeMealPlanRepository(diary)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `shows a day within the limit, and a swap that can be taken back`() =
        runTest(dispatcher) {
            val viewModel = open()
            val state = viewModel.now()
            assertEquals(110, state.wishes.rupees)
            assertEquals("Paneer has more protein", 10_000, state.day?.paise)
            assertEquals(mapOf(Meal.BREAKFAST to 2_000, Meal.DINNER to 4_000), state.costs - Meal.LUNCH - Meal.SNACK)
            assertEquals("dal" to 2_500, state.saving?.let { it.dish.id to it.paise })
            viewModel.swap()
            runCurrent()
            assertEquals(7_500, viewModel.now().day?.paise)
            assertNull(viewModel.now().saving)
            viewModel.undo()
            runCurrent()
            assertEquals(state, viewModel.now())
        }

    @Test
    fun `without a target there is nothing to aim for`() =
        runTest(dispatcher) {
            targets.all.value = emptyList()
            val viewModel = open()
            assertNull(viewModel.now().answer)
            assertNull(viewModel.now().day)
        }

    @Test
    fun `says which meals are left out because of a price`() =
        runTest(dispatcher) {
            prices.remove(dal.id)
            val state = open().now()
            assertEquals(1, state.mealsLeftOut)
            assertEquals(listOf(dal), state.foodsWithoutPrice)
            assertNull("Nothing is known about it", state.saving)
        }

    @Test
    fun `more money is offered when it helps, and can be taken back`() =
        runTest(dispatcher) {
            targets.change(DailyTargets(kcal = 2_100, proteinGrams = 84))
            budgets.change(FoodBudget(rupeesAMonth = 2_700))
            val viewModel = open()
            val answer = viewModel.now().answer as DayAnswer.TooLittleProtein
            assertTrue(answer.wouldMoneyHelp)
            assertNull("The page says why first", viewModel.now().day)
            val more = answer.ways.filterIsInstance<Way.Spend>().single()
            assertEquals(100, more.rupeesADay)
            budgets.canSave = false
            viewModel.choose(more)
            runCurrent()
            assertTrue(viewModel.now().changeFailed)
            budgets.canSave = true
            viewModel.choose(more)
            runCurrent()
            assertEquals(
                3_000,
                budgets.all.value
                    .single()
                    .budget.rupeesAMonth,
            )
            assertEquals(10_000, viewModel.now().day?.paise)
            viewModel.undo()
            runCurrent()
            assertEquals(
                2_700,
                budgets.all.value
                    .single()
                    .budget.rupeesAMonth,
            )
            assertEquals(answer, viewModel.now().answer)
        }

    @Test
    fun `the best day can be seen although it is short, and back leads to why`() =
        runTest(dispatcher) {
            targets.change(DailyTargets(kcal = 2_100, proteinGrams = 95))
            val viewModel = open()
            val answer = viewModel.now().answer as DayAnswer.TooLittleProtein
            assertFalse(answer.wouldMoneyHelp)
            viewModel.showAnyway()
            runCurrent()
            assertEquals(80_000, viewModel.now().day?.proteinMilligrams)
            assertTrue(viewModel.goBack())
            runCurrent()
            assertNull(viewModel.now().day)
            assertFalse("The next one leaves the page", viewModel.goBack())
        }

    @Test
    fun `another diet or a lower aim is one tap, and can be taken back`() =
        runTest(dispatcher) {
            targets.change(DailyTargets(kcal = 2_100, proteinGrams = 95))
            val viewModel = open()
            val ways = (viewModel.now().answer as DayAnswer.TooLittleProtein).ways
            viewModel.choose(ways.filterIsInstance<Way.EatMoreKinds>().single())
            runCurrent()
            assertEquals(DietFilter.EVERYTHING, viewModel.now().diet)
            assertEquals(105_000, viewModel.now().day?.proteinMilligrams)
            viewModel.undo()
            runCurrent()
            assertEquals(DietFilter.VEGETARIAN, viewModel.now().diet)

            viewModel.choose(ways.filterIsInstance<Way.AimLower>().single())
            runCurrent()
            assertEquals(80, viewModel.now().wishes.proteinGrams)
            assertEquals(80_000, viewModel.now().day?.proteinMilligrams)
            viewModel.undo()
            runCurrent()
            assertEquals(
                DailyTargets(kcal = 2_100, proteinGrams = 95),
                targets.all.value
                    .single()
                    .targets,
            )
        }

    @Test
    fun `says what the cheapest day costs when none fits`() =
        runTest(dispatcher) {
            budgets.change(FoodBudget(rupeesAMonth = 1_500))
            val viewModel = open()
            val answer = viewModel.now().answer as DayAnswer.NothingFits
            assertEquals(7_500, answer.cheapest.paise)
            assertNull(viewModel.now().day)
            viewModel.choose(answer.ways.filterIsInstance<Way.Spend>().single())
            runCurrent()
            assertEquals(80, viewModel.now().wishes.rupees)
            assertEquals(7_500, viewModel.now().day?.paise)
        }

    @Test
    fun `the day goes on the plan, with the swap that the user made`() =
        runTest(dispatcher) {
            val viewModel = open()
            viewModel.swap()
            runCurrent()
            plan.canSave = false
            viewModel.useForThisWeek()
            runCurrent()
            assertTrue(viewModel.now().changeFailed)
            assertFalse(viewModel.isUsed.value)
            plan.canSave = true
            repeat(2) { viewModel.useForThisWeek() }
            runCurrent()
            assertTrue(viewModel.isUsed.value)
            assertEquals("Breakfast is over", 27, plan.planned.value.size)
            val tomorrow = plan.planned.value.filter { it.date == today.plusDays(1) }
            assertEquals(listOf("porridge", "rice", "nuts", "dal"), tomorrow.map { it.dish.name })
        }

    private fun food(
        name: String,
        kcal: Int,
        protein: Int,
        diet: Diet = Diet.VEG,
    ) = Food(
        id = name,
        name = name,
        otherNames = emptyList(),
        detail = null,
        diet = diet,
        variants =
            listOf(FoodVariant("$name-1", FoodForm.AS_SOLD, Nutrition(kcal * 10, protein * 1_000), emptyList())),
        isOwn = false,
    )

    private fun meal(
        food: Food,
        goodFor: Meal,
    ) = SetMeal(
        id = food.id,
        name = food.name,
        goodFor = listOf(goodFor),
        parts = listOf(MealPart.OfFood(food.id, food, food.variants.single(), grams = 100)),
        isOwn = false,
    )

    private fun DayViewModel.now(): DayState = checkNotNull(state.value)

    private fun TestScope.open(): DayViewModel {
        val book = priceBook(diary, clock, prices, foods)
        val source = budgetSource(foods, meals, book, clock, budgets, targets)
        val filler = WeekFiller(source, plan, diary, clock, dispatcher)
        val viewModel = DayViewModel(source, budgets, targets, filler, dispatcher)
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }
}
