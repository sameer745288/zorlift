package io.github.sameer745288.zorlift.meals

import android.app.NotificationManager
import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.budget.FakeBudgetRepository
import io.github.sameer745288.zorlift.budget.FakePriceRepository
import io.github.sameer745288.zorlift.budget.WeekFiller
import io.github.sameer745288.zorlift.budget.budgetSource
import io.github.sameer745288.zorlift.budget.price
import io.github.sameer745288.zorlift.budget.priceBook
import io.github.sameer745288.zorlift.domain.food.CostTotal
import io.github.sameer745288.zorlift.domain.food.DailyTargets
import io.github.sameer745288.zorlift.domain.food.DietFilter
import io.github.sameer745288.zorlift.domain.food.FoodBudget
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.MealSlot
import io.github.sameer745288.zorlift.domain.food.PlannedMeal
import io.github.sameer745288.zorlift.domain.food.Soak
import io.github.sameer745288.zorlift.domain.reminders.ReminderChoices
import io.github.sameer745288.zorlift.domain.reminders.ReminderKind
import io.github.sameer745288.zorlift.nutrition.FakeFoodDiaryRepository
import io.github.sameer745288.zorlift.nutrition.FakeFoodRepository
import io.github.sameer745288.zorlift.nutrition.FakeTargetRepository
import io.github.sameer745288.zorlift.nutrition.FoodLog
import io.github.sameer745288.zorlift.nutrition.Rice
import io.github.sameer745288.zorlift.nutrition.Roti
import io.github.sameer745288.zorlift.nutrition.eaten
import io.github.sameer745288.zorlift.reminders.FakeReminderRepository
import io.github.sameer745288.zorlift.reminders.notificationsWithoutRoutines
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
import org.robolectric.Shadows.shadowOf
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class MealWeekViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val zone = ZoneId.systemDefault()
    private val now = LocalDateTime.of(2026, 12, 30, 12, 0)
    private val today = now.toLocalDate()
    private val foods = FakeFoodRepository(Rice, Roti)
    private val allDay = TwoRoti.copy(id = "all-day", goodFor = Meal.entries)
    private val meals = FakeMealRepository(allDay, RiceTwice)
    private val prices = FakePriceRepository()
    private val budgets = FakeBudgetRepository(today)
    private val targets = FakeTargetRepository(today, DailyTargets(kcal = 2_400))
    private lateinit var plan: FakeMealPlanRepository

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `starts with today and keeps the day that was chosen`() =
        runTest(dispatcher) {
            val handle = SavedStateHandle()
            val viewModel = open(handle = handle)
            assertEquals(
                today,
                viewModel.state.value
                    ?.selected
                    ?.date,
            )
            assertEquals(
                List(7) { today.plusDays(it.toLong()) },
                viewModel.state.value
                    ?.days
                    ?.map { it.date },
            )
            viewModel.select(today.plusDays(1))
            runCurrent()
            assertEquals(
                today.plusDays(1),
                viewModel.state.value
                    ?.selected
                    ?.date,
            )
            assertEquals(
                "Android closed the app",
                today.plusDays(1),
                open(handle)
                    .state.value
                    ?.selected
                    ?.date,
            )
            val later = open(handle, at = now.plusDays(2))
            assertEquals(
                "The day is over",
                today.plusDays(2),
                later.state.value
                    ?.selected
                    ?.date,
            )
        }

    @Test
    fun `what was eaten counts today, next to what is still planned`() =
        runTest(dispatcher) {
            val viewModel =
                open(
                    planned =
                        arrayOf(
                            plannedMeal(today, Meal.LUNCH, RiceTwice),
                            plannedMeal(today.plusDays(8), Meal.LUNCH, RiceTwice),
                        ),
                    diary = FakeFoodDiaryRepository(eaten("1", now.minusHours(4), Meal.BREAKFAST, Roti, grams = 40)),
                )
            val state = checkNotNull(viewModel.state.value)
            assertEquals("Only those of the week", 1, state.planned)
            val (breakfast, lunch, snack) = state.selected.slots
            assertTrue(breakfast is MealSlot.Eaten)
            assertTrue(lunch is MealSlot.Planned)
            assertTrue(snack is MealSlot.Empty)
            assertEquals(1_200 + 6_775, state.selected.total.nutrition.kcalTenths)
            assertEquals(DailyTargets(kcal = 2_400), state.targets)
        }

    @Test
    fun `says what has to soak for the day, or for the one after it`() =
        runTest(dispatcher) {
            val planned = plannedMeal(today.plusDays(1), Meal.LUNCH, RajmaMeal)
            val viewModel = open(planned = arrayOf(planned))
            assertEquals(
                listOf(Soak(Rajma, grams = 60)),
                viewModel.state.value
                    ?.soak
                    ?.soaks,
            )
            assertEquals(
                today,
                viewModel.state.value
                    ?.soak
                    ?.night,
            )
            viewModel.select(today.plusDays(1))
            runCurrent()
            assertEquals(
                listOf(planned),
                viewModel.state.value
                    ?.soak
                    ?.meals,
            )
            viewModel.select(today.plusDays(2))
            runCurrent()
            assertNull(viewModel.state.value?.soak)
            val tooLate = open(planned = arrayOf(plannedMeal(today, Meal.DINNER, RajmaMeal)))
            assertNull(tooLate.state.value?.soak)
        }

    @Test
    fun `says that a reminder comes only when it does`() =
        runTest(dispatcher) {
            val reminders = FakeReminderRepository()
            val planned = arrayOf(plannedMeal(today.plusDays(1), Meal.LUNCH, RajmaMeal))
            val viewModel = open(planned = planned, reminders = reminders)
            assertEquals(false, viewModel.state.value?.remindsToSoak)
            reminders.choices.value = ReminderChoices(on = setOf(ReminderKind.SOAK))
            runCurrent()
            assertEquals(true, viewModel.state.value?.remindsToSoak)
            assertEquals("Nothing has to soak", false, open(reminders = reminders).state.value?.remindsToSoak)

            val context = ApplicationProvider.getApplicationContext<Context>()
            shadowOf(context.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(false)
            val blocked = open(planned = planned, reminders = reminders)
            assertEquals(false, blocked.state.value?.remindsToSoak)
        }

    @Test
    fun `asks what the user eats the first time, and then fills what is empty`() =
        runTest(dispatcher) {
            val dinner = plannedMeal(today, Meal.DINNER, RiceTwice)
            val viewModel = open(planned = arrayOf(dinner))
            assertEquals("Breakfast is over", 26, viewModel.state.value?.gaps)
            viewModel.fill()
            runCurrent()
            assertEquals(FillQuestion.Diet, viewModel.state.value?.fillQuestion)
            assertEquals(listOf(dinner), plan.planned.value)

            viewModel.fill(DietFilter.WITH_EGGS)
            runCurrent()
            val state = checkNotNull(viewModel.state.value)
            assertNull(state.fillQuestion)
            assertEquals(0, state.gaps)
            assertEquals(27, plan.planned.value.size)
            assertTrue("What the user planned stays", dinner in plan.planned.value)
            val filled = checkNotNull(state.filled)
            assertEquals(listOf(26, 0), listOf(filled.ids.size, filled.leftEmpty))
            assertEquals(DietFilter.WITH_EGGS, filled.diet)

            viewModel.undoFill()
            runCurrent()
            assertEquals(listOf(dinner), plan.planned.value)
            assertNull(viewModel.state.value?.filled)
            viewModel.fill()
            runCurrent()
            assertEquals("Not asked again", 27, plan.planned.value.size)
        }

    @Test
    fun `needs something to aim for, and the prices of a budget`() =
        runTest(dispatcher) {
            targets.all.value = emptyList()
            val viewModel = open()
            viewModel.fill()
            runCurrent()
            assertEquals(FillQuestion.Targets, viewModel.state.value?.fillQuestion)
            viewModel.forgetQuestion()
            targets.change(DailyTargets(proteinGrams = 60))
            budgets.change(FoodBudget(rupeesAMonth = 1_800))
            viewModel.fill()
            runCurrent()
            assertEquals(FillQuestion.Prices(missing = 1), viewModel.state.value?.fillQuestion)
            assertEquals(emptyList<PlannedMeal>(), plan.planned.value)
        }

    @Test
    fun `stays within the budget and says what it could not do`() =
        runTest(dispatcher) {
            targets.change(DailyTargets(kcal = 2_400, proteinGrams = 60))
            // Two roti cost 8 rupees, and nobody knows what rice costs.
            prices.save(listOf(Roti.price(100)))
            budgets.change(FoodBudget(rupeesAMonth = 750))
            val viewModel = open()
            viewModel.fill()
            runCurrent()
            val state = checkNotNull(viewModel.state.value)
            val filled = checkNotNull(state.filled)
            assertEquals("Three meals a day cost 24 of 25 rupees", 21, filled.ids.size)
            assertEquals(6, filled.leftEmpty)
            assertEquals(7, filled.daysShortOfProtein)
            assertEquals(false, filled.isSoyaOften)
            assertEquals(CostTotal(paise = 21 * 800, withoutPrice = 0), state.money.week)
            assertEquals(7 * 25, state.money.weekLimit)
        }

    @Test
    fun `says so when nothing could be saved`() =
        runTest(dispatcher) {
            budgets.change(FoodBudget())
            val viewModel = open()
            plan.canSave = false
            viewModel.fill()
            runCurrent()
            assertEquals(true, viewModel.state.value?.changeFailed)
            assertNull(viewModel.state.value?.filled)
        }

    @Test
    fun `adds up what the day costs, and what was eaten keeps its price`() =
        runTest(dispatcher) {
            prices.save(listOf(Roti.price(100)))
            budgets.change(FoodBudget(rupeesAMonth = 3_600))
            val breakfast = eaten("1", now.minusHours(4), Meal.BREAKFAST, Roti, grams = 80).copy(paise = 500)
            val viewModel =
                open(
                    diary = FakeFoodDiaryRepository(breakfast),
                    planned =
                        arrayOf(
                            plannedMeal(today, Meal.LUNCH, RiceTwice),
                            plannedMeal(today, Meal.DINNER, TwoRoti),
                            plannedMeal(today.plusDays(1), Meal.DINNER, TwoRoti),
                        ),
                )
            val money = checkNotNull(viewModel.state.value).money
            assertEquals(CostTotal(paise = 1_300, withoutPrice = 1), money.day)
            assertEquals(CostTotal(paise = 2_100, withoutPrice = 1), money.week)
            assertEquals(120 to 840, money.dayLimit to money.weekLimit)
            val meals = mapOf(Meal.BREAKFAST to 500, Meal.LUNCH to null, Meal.SNACK to null, Meal.DINNER to 800)
            assertEquals(meals, money.meals)
            prices.all.value = emptyList()
            runCurrent()
            assertEquals(MealWeekMoney(), viewModel.state.value?.money)
        }

    private fun TestScope.open(
        handle: SavedStateHandle = SavedStateHandle(),
        at: LocalDateTime = now,
        planned: Array<PlannedMeal> = emptyArray(),
        diary: FakeFoodDiaryRepository = FakeFoodDiaryRepository(),
        reminders: FakeReminderRepository = FakeReminderRepository(),
    ): MealWeekViewModel {
        val clock = Clock.fixed(at.atZone(zone).toInstant(), zone)
        plan = FakeMealPlanRepository(diary, *planned)
        val book = priceBook(diary, clock, prices, foods)
        val source = budgetSource(foods, meals, book, clock, budgets, targets)
        val viewModel =
            MealWeekViewModel(
                plan = plan,
                diary = diary,
                source = source,
                budgets = budgets,
                filler = WeekFiller(source, plan, diary, clock, dispatcher),
                reminders = reminders,
                notifications = notificationsWithoutRoutines(),
                log = FoodLog(diary, plan, book, clock),
                saved = handle,
                clock = clock,
            )
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }
}
