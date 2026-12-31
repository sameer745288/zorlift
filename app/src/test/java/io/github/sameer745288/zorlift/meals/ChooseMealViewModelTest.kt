package io.github.sameer745288.zorlift.meals

import io.github.sameer745288.zorlift.budget.FakeBudgetRepository
import io.github.sameer745288.zorlift.budget.FakePriceRepository
import io.github.sameer745288.zorlift.budget.budgetSource
import io.github.sameer745288.zorlift.budget.price
import io.github.sameer745288.zorlift.budget.priceBook
import io.github.sameer745288.zorlift.domain.food.DailyTargets
import io.github.sameer745288.zorlift.domain.food.FoodBudget
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.Nutrition
import io.github.sameer745288.zorlift.domain.food.PlannedMeal
import io.github.sameer745288.zorlift.domain.food.SetMeal
import io.github.sameer745288.zorlift.domain.food.SingleRecipe
import io.github.sameer745288.zorlift.nutrition.FakeFoodDiaryRepository
import io.github.sameer745288.zorlift.nutrition.FakeFoodRepository
import io.github.sameer745288.zorlift.nutrition.FakeTargetRepository
import io.github.sameer745288.zorlift.nutrition.Rice
import io.github.sameer745288.zorlift.nutrition.Roti
import io.github.sameer745288.zorlift.nutrition.eaten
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
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class ChooseMealViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val zone = ZoneId.systemDefault()
    private val now = LocalDateTime.of(2026, 12, 30, 12, 0)
    private val today = now.toLocalDate()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val ownMeal = TwoRoti.copy(id = "own", name = "Hostel dinner", isOwn = true)
    private val diary = FakeFoodDiaryRepository()
    private val plan = FakeMealPlanRepository(diary)
    private val targets = FakeTargetRepository(today, DailyTargets(kcal = 1_000))
    private val foods = FakeFoodRepository(Rice, Roti)
    private val prices = FakePriceRepository()
    private val budgets = FakeBudgetRepository(today)

    @Test
    fun `shows the meals that suit it, the own ones apart`() =
        runTest(dispatcher) {
            val dinner = open(today.plusDays(1), Meal.DINNER, ownMeal, TwoRoti, RiceTwice).state.value
            assertEquals(listOf(ownMeal), dinner?.own?.map { it.meal })
            assertEquals(listOf(TwoRoti, RiceTwice), dinner?.fromApp?.map { it.meal })
            val lunch = open(today.plusDays(1), Meal.LUNCH, ownMeal, TwoRoti, RiceTwice).state.value
            assertEquals(emptyList<MealChoice>(), lunch?.own)
            assertEquals(listOf(RiceTwice), lunch?.fromApp?.map { it.meal })
        }

    @Test
    fun `plans a meal, and takes it off again`() =
        runTest(dispatcher) {
            val tomorrow = today.plusDays(1)
            val viewModel = open(tomorrow, Meal.DINNER, TwoRoti, RiceTwice)
            plan.canSave = false
            viewModel.choose(TwoRoti)
            runCurrent()
            assertTrue(viewModel.saveFailed.value)
            assertFalse(viewModel.isDone.value)
            plan.canSave = true
            viewModel.choose(TwoRoti)
            viewModel.choose(RiceTwice)
            runCurrent()
            assertFalse(viewModel.saveFailed.value)
            assertTrue(viewModel.isDone.value)
            assertEquals("Not twice", listOf(plannedMeal(tomorrow, Meal.DINNER, TwoRoti)), plan.planned.value)

            val again = open(tomorrow, Meal.DINNER, TwoRoti, RiceTwice)
            assertEquals(
                listOf(true, false),
                again.state.value
                    ?.fromApp
                    ?.map { it.isPlanned },
            )
            again.leaveEmpty()
            runCurrent()
            assertTrue(again.isDone.value)
            assertEquals(emptyList<PlannedMeal>(), plan.planned.value)
        }

    @Test
    fun `counts what is left without the meal itself`() =
        runTest(dispatcher) {
            diary.save(listOf(eaten("1", now, Meal.BREAKFAST, Roti, grams = 40)))
            plan.planned.value =
                listOf(
                    plannedMeal(today, Meal.LUNCH, SingleRecipe(PlainRice)),
                    plannedMeal(today, Meal.DINNER, TwoRoti),
                )
            assertEquals(1_000 - 668, open(today, Meal.DINNER).state.value?.kcalLeft)
            assertEquals("Nothing was eaten then", 1_000, open(today.plusDays(1), Meal.LUNCH).state.value?.kcalLeft)

            diary.save(listOf(eaten("2", now, Meal.SNACK, Roti, grams = 40).copy(nutrition = Nutrition())))
            assertNull("A food without calories", open(today, Meal.DINNER).state.value?.kcalLeft)
            targets.all.value = emptyList()
            assertNull(open(today.plusDays(1), Meal.LUNCH).state.value?.kcalLeft)
        }

    @Test
    fun `says what is left of the budget, and which meal is too much for it`() =
        runTest(dispatcher) {
            budgets.change(FoodBudget(rupeesAMonth = 450))
            plan.planned.value = listOf(plannedMeal(today, Meal.LUNCH, TwoRoti))
            val withoutPrices = open(today, Meal.DINNER, TwoRoti).state.value
            assertNull(withoutPrices?.paiseLeft)
            assertNull(withoutPrices?.fromApp?.single()?.paise)

            prices.save(listOf(Roti.price(100)))
            val dinner = open(today, Meal.DINNER, TwoRoti, RiceTwice).state.value
            assertEquals("Two roti for 8 of 15 rupees", 700, dinner?.paiseLeft)
            assertEquals(listOf(800, null), dinner?.fromApp?.map { it.paise })
            assertEquals(listOf(1, null), dinner?.fromApp?.map { it.rupeesOver })
            assertNull(
                open(today.plusDays(1), Meal.DINNER, TwoRoti)
                    .state.value
                    ?.fromApp
                    ?.single()
                    ?.rupeesOver,
            )

            plan.planned.value += plannedMeal(today, Meal.SNACK, RiceTwice)
            val unsure = open(today, Meal.DINNER, TwoRoti).state.value
            assertNull("Nobody knows what the rice costs", unsure?.paiseLeft)
            assertNull(unsure?.fromApp?.single()?.rupeesOver)
        }

    @Test
    fun `says what to know about soaking and soya`() =
        runTest(dispatcher) {
            val soya = TwoRoti.copy(id = "soya", parts = listOf(SoyaPart))
            val tomorrow = today.plusDays(1)
            assertEquals(MealNote.SOAKED_LAST_NIGHT, open(today, Meal.DINNER, RajmaMeal).note())
            assertEquals(MealNote.SOAKS_THE_NIGHT_BEFORE, open(tomorrow, Meal.DINNER, RajmaMeal).note())
            assertNull(open(tomorrow, Meal.DINNER, soya).note())
            plan.planned.value = listOf(plannedMeal(tomorrow, Meal.DINNER, soya))
            assertNull("It is this one", open(tomorrow, Meal.DINNER, soya).note())
            assertEquals(MealNote.SOYA_TWICE, open(tomorrow, Meal.BREAKFAST, soya).note())
        }

    private fun ChooseMealViewModel.note() =
        state.value
            ?.fromApp
            ?.single()
            ?.note

    private fun TestScope.open(
        date: LocalDate,
        meal: Meal,
        vararg meals: SetMeal,
    ): ChooseMealViewModel {
        val clock = Clock.fixed(now.atZone(zone).toInstant(), zone)
        val book = priceBook(diary, clock, prices, foods)
        val source = budgetSource(foods, FakeMealRepository(*meals), book, clock, budgets, targets)
        val viewModel = ChooseMealViewModel(PlanPlace(date, meal), source, diary, plan, clock)
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }
}
