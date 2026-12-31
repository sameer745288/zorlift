package io.github.sameer745288.zorlift.nutrition

import androidx.lifecycle.SavedStateHandle
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.budget.FakeBudgetRepository
import io.github.sameer745288.zorlift.budget.FakePriceRepository
import io.github.sameer745288.zorlift.budget.budgetSource
import io.github.sameer745288.zorlift.budget.price
import io.github.sameer745288.zorlift.budget.priceBook
import io.github.sameer745288.zorlift.domain.food.Age
import io.github.sameer745288.zorlift.domain.food.BodyAnswers
import io.github.sameer745288.zorlift.domain.food.DailyTargets
import io.github.sameer745288.zorlift.domain.food.Diet
import io.github.sameer745288.zorlift.domain.food.Eaten
import io.github.sameer745288.zorlift.domain.food.FoodBudget
import io.github.sameer745288.zorlift.domain.food.FoodPrice
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.Nutrition
import io.github.sameer745288.zorlift.domain.food.PlannedMeal
import io.github.sameer745288.zorlift.domain.food.SaleUnit
import io.github.sameer745288.zorlift.meals.FakeMealPlanRepository
import io.github.sameer745288.zorlift.meals.FakeMealRepository
import io.github.sameer745288.zorlift.meals.RiceTwice
import io.github.sameer745288.zorlift.meals.TwoRoti
import io.github.sameer745288.zorlift.meals.plannedMeal
import io.github.sameer745288.zorlift.profile.FakeSettingsRepository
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
import java.time.Clock
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId

/** The food tab and the three screens that add to it. */
@OptIn(ExperimentalCoroutinesApi::class)
class NutritionViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val now = LocalDateTime.of(2026, 12, 29, 20, 0)
    private val clock = Clock.fixed(now.atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault())
    private val foods = FakeFoodRepository(Rice, Roti)
    private val lunch = eaten("lunch", now.minusHours(7), Meal.LUNCH, Rice, grams = 200)
    private val yesterday = now.minusDays(1)
    private val diary =
        FakeFoodDiaryRepository(
            eaten("1", yesterday, Meal.DINNER, Roti, grams = 80),
            eaten("2", yesterday.plusMinutes(1), Meal.DINNER, Rice, grams = 150),
            lunch,
        )
    private val recipes = FakeRecipeRepository(EggRoll)
    private val targets = FakeTargetRepository(now.toLocalDate())
    private val settings = FakeSettingsRepository()
    private val plan = FakeMealPlanRepository(diary)
    private val prices = FakePriceRepository()
    private val budgets = FakeBudgetRepository(now.toLocalDate())
    private val book = priceBook(diary, clock, prices, foods, recipes)
    private val log = FoodLog(diary, plan, book, clock)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `adds up today and offers targets until there are some`() =
        runTest(dispatcher) {
            val viewModel = open()
            val state = checkNotNull(viewModel.state.value)
            assertEquals(2_600, state.total.nutrition.kcalTenths)
            assertEquals(listOf(Meal.LUNCH), state.meals.map { it.meal })
            assertTrue(state.offersTargets)

            targets.change(DailyTargets(kcal = 2_000))
            runCurrent()
            assertEquals(DailyTargets(kcal = 2_000), viewModel.state.value?.targets)
            assertEquals(false, viewModel.state.value?.offersTargets)
            targets.change(DailyTargets())
            settings.bodyAnswers.value = BodyAnswers(age = Age(17, on = now.toLocalDate()))
            runCurrent()
            assertEquals("Too young", false, viewModel.state.value?.offersTargets)
        }

    @Test
    fun `raw or cooked is asked once and then remembered`() =
        runTest(dispatcher) {
            diary.entries.value = emptyList()
            val first = openAmount(Rice.id)
            assertNull(first.state.value?.variant)
            first.add()
            runCurrent()
            assertTrue(diary.entries.value.isEmpty())
            first.choose(Rice.variants.last())
            runCurrent()
            assertEquals("A usual portion", 100, first.state.value?.grams)
            first.change(180)
            first.change(180.nextGrams(up = true))
            // A quick double tap.
            repeat(2) { first.add() }
            runCurrent()
            assertEquals(listOf(Eaten.OfFood("rice-cooked", 190)), diary.entries.value.map { it.eaten })

            val again = openAmount(Rice.id).state.value
            assertEquals(Rice.variants.last(), again?.variant)
            assertEquals(190, again?.grams)
            assertEquals("One kind has no question", Roti.variants.single(), openAmount(Roti.id).state.value?.variant)
        }

    @Test
    fun `what was added can be taken back`() =
        runTest(dispatcher) {
            val viewModel = open()
            val amount = openAmount(Roti.id)
            diary.canSave = false
            amount.add()
            runCurrent()
            assertEquals(true, amount.state.value?.saveFailed)
            diary.canSave = true
            amount.add()
            runCurrent()
            assertEquals(true, amount.state.value?.isDone)
            assertEquals("Roti", (viewModel.state.value?.undoable as FoodChange.Added).name)
            assertEquals(
                listOf(Meal.DINNER, Meal.LUNCH),
                viewModel.state.value
                    ?.meals
                    ?.map { it.meal },
            )

            diary.canSave = false
            viewModel.undo()
            runCurrent()
            assertEquals(true, viewModel.state.value?.changeFailed)
            diary.canSave = true
            viewModel.undo()
            runCurrent()
            assertNull(viewModel.state.value?.undoable)
            assertEquals(
                listOf(Meal.LUNCH),
                viewModel.state.value
                    ?.meals
                    ?.map { it.meal },
            )
        }

    @Test
    fun `the evening has an idea for dinner that fits the money and the calories`() =
        runTest(dispatcher) {
            targets.change(DailyTargets(kcal = 1_000, proteinGrams = 40))
            budgets.change(FoodBudget(rupeesAMonth = 750))
            diary.save(listOf(lunch.copy(paise = 500)))
            val viewModel = open()
            assertNull("There are no prices", viewModel.state.value?.idea)
            prices.save(listOf(Rice.price(60), Roti.price(100)))
            runCurrent()
            // 5.38 g from lunch and 13.385 g from dinner.
            val idea =
                DinnerIdea(
                    meal = RiceTwice,
                    paise = 1_114,
                    paiseLeft = 2_000,
                    proteinMilligrams = 18_765,
                    proteinGoal = 40,
                )
            assertEquals(idea, viewModel.state.value?.idea)
            assertNull("Too early", open(Clock.offset(clock, Duration.ofHours(-5))).state.value?.idea)

            budgets.change(FoodBudget(rupeesAMonth = 450))
            runCurrent()
            assertEquals(
                "10 rupees are left",
                TwoRoti,
                viewModel.state.value
                    ?.idea
                    ?.meal,
            )
            targets.change(DailyTargets(kcal = 450, proteinGrams = 40))
            runCurrent()
            assertNull("Two roti have 240 kcal, and 190 are left", viewModel.state.value?.idea)
        }

    @Test
    fun `there is no idea for dinner once it is known, or when lunch had no price`() =
        runTest(dispatcher) {
            targets.change(DailyTargets(kcal = 1_000))
            budgets.change(FoodBudget(rupeesAMonth = 750))
            prices.save(listOf(Rice.price(60), Roti.price(100)))
            val viewModel = open()
            assertNull("Nobody knows what is left", viewModel.state.value?.idea)
            diary.save(listOf(lunch.copy(paise = 500)))
            runCurrent()
            assertEquals(
                RiceTwice,
                viewModel.state.value
                    ?.idea
                    ?.meal,
            )
            plan.planned.value = listOf(plannedMeal(now.toLocalDate(), Meal.DINNER, TwoRoti))
            runCurrent()
            assertNull(viewModel.state.value?.idea)
            assertEquals(
                listOf(800),
                viewModel.state.value
                    ?.planned
                    ?.map { it.paise },
            )
        }

    @Test
    fun `a planned meal is logged part by part, once, and can be taken back`() =
        runTest(dispatcher) {
            val today = now.toLocalDate()
            val planned = plannedMeal(today, Meal.DINNER, RiceTwice)
            plan.planned.value = listOf(planned, plannedMeal(today.plusDays(1), Meal.DINNER, RiceTwice))
            val viewModel = open()
            assertEquals(listOf(planned), viewModel.plannedMeals())
            diary.canSave = false
            viewModel.eat(planned)
            runCurrent()
            assertEquals(true, viewModel.state.value?.changeFailed)
            diary.canSave = true
            repeat(2) { viewModel.eat(planned) }
            runCurrent()
            assertEquals(false, viewModel.state.value?.changeFailed)
            assertEquals(emptyList<PlannedMeal>(), viewModel.plannedMeals())
            val dinner = diary.entries.value.filter { it.date == today && it.meal == Meal.DINNER }
            assertEquals(listOf("Plain rice", "Rice"), dinner.sortedBy { it.eatenAt }.map { it.name })
            assertEquals(
                listOf(Eaten.OfRecipe(PlainRice.id, 2), Eaten.OfFood("rice-cooked", 100)),
                dinner.map { it.eaten },
            )
            assertEquals(RiceTwice.name, (viewModel.state.value?.undoable as FoodChange.Added).name)
            viewModel.undo()
            runCurrent()
            assertEquals("On the plan again", listOf(planned), viewModel.plannedMeals())
            assertFalse("Another day", log.eat(planned.copy(date = today.plusDays(1))))
        }

    @Test
    fun `a copy of yesterday does not count for the plan`() =
        runTest(dispatcher) {
            diary.entries.value = emptyList()
            assertTrue(log.copyToToday(listOf(lunch.copy(plannedMealId = "a plan of yesterday")), Meal.LUNCH))
            val copy = diary.entries.value.single()
            assertEquals(lunch.eaten, copy.eaten)
            assertNull(copy.plannedMealId)
        }

    @Test
    fun `a meal shows its foods and is empty once they are gone`() =
        runTest(dispatcher) {
            val viewModel = openMeal(Meal.DINNER)
            assertEquals("Not those of yesterday", emptyList<LoggedFood>(), viewModel.state.value?.foods)
            openAmount(Roti.id).add()
            runCurrent()
            val state = checkNotNull(viewModel.state.value)
            assertEquals(listOf(Roti), state.foods.map { it.food })
            assertEquals(Roti.variants.single(), state.foods.single().variant)
            assertEquals(
                state.foods
                    .single()
                    .entry.nutrition,
                state.total.nutrition,
            )
            assertEquals("Roti", (state.undoable as FoodChange.Added).name)
            viewModel.undo()
            runCurrent()
            assertEquals(emptyList<LoggedFood>(), viewModel.state.value?.foods)
            assertEquals("The meal that was open", Meal.LUNCH, openAdd(Meal.LUNCH).state.value.meal)
        }

    @Test
    fun `a correction works the numbers out again, and only for that food`() =
        runTest(dispatcher) {
            val other = eaten("tea", now.minusHours(6), Meal.LUNCH, Roti, grams = 40)
            // From a time when the list had other values.
            val old = lunch.copy(nutrition = Nutrition(kcalTenths = 2_000))
            diary.save(listOf(other, old))
            val viewModel = openLogged("lunch")
            viewModel.choose(Meal.BREAKFAST)
            runCurrent()
            assertEquals(
                "Another meal keeps them",
                old.nutrition,
                viewModel.state.value
                    ?.corrected
                    ?.entry
                    ?.nutrition,
            )
            viewModel.choose(Rice.variants.first())
            runCurrent()
            assertEquals(
                "The scale showed the same",
                Eaten.OfFood("rice-raw", 200),
                viewModel.state.value
                    ?.corrected
                    ?.entry
                    ?.eaten,
            )
            viewModel.change(0)
            viewModel.save()
            runCurrent()
            assertFalse(viewModel.isDone.value)
            viewModel.change(100)
            diary.canSave = false
            viewModel.save()
            runCurrent()
            assertEquals(true, viewModel.state.value?.saveFailed)
            diary.canSave = true
            repeat(2) { viewModel.save() }
            runCurrent()
            assertTrue(viewModel.isDone.value)
            val raw = Rice.variants.first()
            val corrected =
                lunch.copy(meal = Meal.BREAKFAST, eaten = Eaten.OfFood(raw.id, 100), nutrition = raw.nutrition)
            val today = diary.entries.value.filter { it.date == now.toLocalDate() }
            assertEquals(setOf(other, corrected), today.toSet())
        }

    @Test
    fun `a correction keeps the prices of the day`() =
        runTest(dispatcher) {
            fun LoggedFoodViewModel.paise() =
                state.value
                    ?.corrected
                    ?.entry
                    ?.paise
            diary.save(listOf(lunch.copy(paise = 500)))
            val viewModel = openLogged("lunch")
            viewModel.change(300)
            runCurrent()
            assertEquals(750, viewModel.paise())
            viewModel.choose(Rice.variants.first())
            viewModel.change(100)
            runCurrent()
            assertEquals("Raw rice has more in it", 702, viewModel.paise())

            diary.save(listOf(lunch))
            val unknown = openLogged("lunch")
            unknown.change(300)
            runCurrent()
            assertNull(unknown.paise())
        }

    @Test
    fun `servings of a recipe are corrected in halves, from what was in it then`() =
        runTest(dispatcher) {
            assertTrue(log.add(EggRoll, Meal.DINNER))
            diary.save(
                listOf(
                    diary.entries.value
                        .last()
                        .copy(paise = 800),
                ),
            )
            val logged = diary.entries.value.last()
            assertEquals(EggRoll.serving, logged.nutrition)
            recipes.all.value = listOf(EggRoll.copy(servings = 4))
            val meal = openMeal(Meal.DINNER)
            assertEquals(
                Diet.EGG,
                meal.state.value
                    ?.foods
                    ?.single()
                    ?.diet,
            )

            val viewModel = openLogged(logged.id)
            viewModel.changeServings(0)
            runCurrent()
            assertEquals(
                "At least a half",
                Eaten.OfRecipe(EggRoll.id, 1),
                viewModel.state.value
                    ?.corrected
                    ?.entry
                    ?.eaten,
            )
            viewModel.changeServings(3)
            viewModel.save()
            runCurrent()
            val corrected =
                logged.copy(
                    eaten = Eaten.OfRecipe(EggRoll.id, 3),
                    nutrition = Nutrition(7_200, 19_200, 110_400, 21_600),
                    paise = 1_200,
                )
            assertEquals(corrected, diary.entries.value.last())
        }

    @Test
    fun `a deleted food comes back as it was`() =
        runTest(dispatcher) {
            val before = diary.entries.value.toSet()
            val meal = openMeal(Meal.LUNCH)
            val viewModel = openLogged("lunch")
            repeat(2) { viewModel.delete() }
            runCurrent()
            assertTrue(viewModel.isDone.value)
            assertEquals(FoodChange.Deleted(lunch), meal.state.value?.undoable)
            assertEquals(emptyList<LoggedFood>(), meal.state.value?.foods)
            assertTrue("Nothing to correct any more", openLogged("lunch").isDone.value)
            meal.undo()
            runCurrent()
            assertEquals(before, diary.entries.value.toSet())
            assertNull(meal.state.value?.undoable)
        }

    @Test
    fun `the clock guesses the meal, and yesterday's can be copied`() =
        runTest(dispatcher) {
            val viewModel = openAdd()
            assertEquals(Meal.DINNER, viewModel.state.value.meal)
            assertEquals(
                listOf("1", "2"),
                viewModel.ready.yesterday
                    ?.entries
                    ?.map { it.id },
            )
            viewModel.choose(Meal.SNACK)
            runCurrent()
            assertNull(viewModel.ready.yesterday)
            viewModel.choose(Meal.DINNER)
            runCurrent()

            repeat(2) { viewModel.copyYesterday() }
            runCurrent()
            assertTrue(viewModel.state.value.isDone)
            val dinner = diary.entries.value.filter { it.date == now.toLocalDate() && it.meal == Meal.DINNER }
            assertEquals(
                listOf(Eaten.OfFood("roti-as-sold", 80), Eaten.OfFood("rice-cooked", 150)),
                dinner.sortedBy { it.eatenAt }.map { it.eaten },
            )
            log.undo()
            assertEquals(3, diary.entries.value.size)
        }

    @Test
    fun `what is eaten most comes first, and a search looks through everything`() =
        runTest(dispatcher) {
            val viewModel = openAdd()
            assertEquals(
                listOf("Rice" to 200, "Roti" to 80),
                viewModel.ready.usual.map {
                    (it as Choice.OfFood).food.name to
                        it.grams
                },
            )
            viewModel.search("chaval")
            runCurrent()
            assertEquals(listOf("Rice"), viewModel.ready.foods.map { it.food.name })
            assertTrue(viewModel.ready.usual.isEmpty())
            viewModel.search("soya chaap")
            runCurrent()
            assertTrue(viewModel.ready.foods.isEmpty())

            val form = NewFoodViewModel("soya chaap", foods, book, clock, SavedStateHandle()).also { it.collect(this) }
            assertEquals(R.string.new_food_needs_diet, form.state.value.missing)
            form.choose(Diet.VEG)
            form.change { it.copy(proteinMilligrams = 140_000) }
            runCurrent()
            assertEquals(R.string.new_food_check_numbers, form.state.value.missing)
            form.change { it.copy(proteinMilligrams = 14_000) }
            runCurrent()
            repeat(2) { form.save() }
            runCurrent()
            assertTrue(form.state.value.isDone)
            assertEquals(listOf("Soya chaap"), viewModel.ready.foods.map { it.food.name })
            viewModel.search("")
            runCurrent()
            assertEquals(AddFoodFilter.entries, viewModel.ready.filters)
            viewModel.choose(AddFoodFilter.OWN)
            runCurrent()
            assertEquals(
                listOf(Nutrition(proteinMilligrams = 14_000)),
                viewModel.ready.foods.map { it.variant.nutrition },
            )
        }

    @Test
    fun `a new food can come with its price`() =
        runTest(dispatcher) {
            val form =
                NewFoodViewModel("soya chaap", foods, book, clock, SavedStateHandle()).also { it.collect(this) }
            form.choose(Diet.VEG)
            form.changePrice(0)
            runCurrent()
            assertNull("Nothing is free", form.state.value.draft.paise)
            form.changePrice(2_850)
            prices.canSave = false
            form.save()
            runCurrent()
            assertTrue(form.state.value.saveFailed)
            prices.canSave = true
            form.save()
            runCurrent()
            assertTrue(form.state.value.isDone)
            val chaap = foods.all.value.single { it.isOwn }
            val price = FoodPrice(chaap.id, now.toLocalDate(), 2_850, SaleUnit.WEIGHT, amount = 100, grams = 100)
            assertEquals(listOf(price), prices.all.value)

            val amount = openAmount(chaap.id)
            amount.change(200)
            runCurrent()
            assertEquals(5_700, amount.state.value?.paise)
            assertNull("Has no price", openAmount(Roti.id).state.value?.paise)
        }

    @Test
    fun `recipes have a filter, and are found and remembered like foods`() =
        runTest(dispatcher) {
            assertTrue(log.add(EggRoll, Meal.LUNCH))
            val viewModel = openAdd()
            assertEquals(listOf(AddFoodFilter.RECENT, AddFoodFilter.RECIPES), viewModel.ready.filters)
            assertTrue(Choice.OfRecipe(EggRoll) in viewModel.ready.usual)
            assertTrue("Under their own filter", viewModel.ready.recipes.isEmpty())

            viewModel.choose(AddFoodFilter.RECIPES)
            runCurrent()
            assertEquals(listOf(Choice.OfRecipe(EggRoll)), viewModel.ready.usual)
            assertEquals(listOf(Choice.OfRecipe(EggRoll)), viewModel.ready.recipes)
            assertTrue(viewModel.ready.foods.isEmpty())
            viewModel.search("rice")
            runCurrent()
            assertEquals("Also what the filter hides", listOf("Rice"), viewModel.ready.foods.map { it.food.name })
            viewModel.search("egg roll")
            runCurrent()
            assertEquals(listOf(Choice.OfRecipe(EggRoll)), viewModel.ready.recipes)

            recipes.all.value = emptyList()
            viewModel.search("")
            runCurrent()
            assertEquals(listOf(AddFoodFilter.RECENT), viewModel.ready.filters)
        }

    private val AddFoodViewModel.ready get() = state.value.content as AddFoodContent.Ready

    private fun NewFoodViewModel.collect(scope: TestScope) {
        scope.backgroundScope.launch { state.collect {} }
        scope.runCurrent()
    }

    private fun NutritionViewModel.plannedMeals() = state.value?.planned?.map { it.planned }

    private fun TestScope.open(clock: Clock = this@NutritionViewModelTest.clock): NutritionViewModel {
        val meals = FakeMealRepository(TwoRoti, RiceTwice)
        val source = budgetSource(foods, meals, book, clock, budgets, targets)
        return NutritionViewModel(diary, plan, source, settings, log, clock, dispatcher).also {
            backgroundScope.launch { it.state.collect {} }
            runCurrent()
        }
    }

    private fun TestScope.openMeal(meal: Meal) =
        LoggedMealViewModel(meal, diary, foods, recipes, log, clock).also {
            backgroundScope.launch { it.state.collect {} }
            runCurrent()
        }

    private fun TestScope.openLogged(id: String) =
        LoggedFoodViewModel(id, diary, foods, log, clock, SavedStateHandle()).also {
            backgroundScope.launch { it.state.collect {} }
            runCurrent()
        }

    private fun TestScope.openAdd(meal: Meal? = null) =
        AddFoodViewModel(meal, foods, recipes, diary, log, clock, SavedStateHandle()).also {
            backgroundScope.launch { it.state.collect {} }
            runCurrent()
        }

    private fun TestScope.openAmount(foodId: String) =
        FoodAmountViewModel(foodId, Meal.DINNER, foods, diary, book, log, clock, SavedStateHandle()).also {
            backgroundScope.launch { it.state.collect {} }
            runCurrent()
        }
}
