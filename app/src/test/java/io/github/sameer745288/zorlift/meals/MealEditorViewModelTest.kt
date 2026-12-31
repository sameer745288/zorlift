package io.github.sameer745288.zorlift.meals

import androidx.lifecycle.SavedStateHandle
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.MealPart
import io.github.sameer745288.zorlift.domain.food.PlannedMeal
import io.github.sameer745288.zorlift.nutrition.AddFoodFilter
import io.github.sameer745288.zorlift.nutrition.Choice
import io.github.sameer745288.zorlift.nutrition.FakeFoodDiaryRepository
import io.github.sameer745288.zorlift.nutrition.FakeFoodRepository
import io.github.sameer745288.zorlift.nutrition.Rice
import io.github.sameer745288.zorlift.nutrition.Roti
import io.github.sameer745288.zorlift.nutrition.eaten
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
import java.time.LocalDateTime
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class MealEditorViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val zone = ZoneId.systemDefault()
    private val now = LocalDateTime.of(2026, 12, 30, 12, 0)
    private val today = now.toLocalDate()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val foods = FakeFoodRepository(Rice, Roti)
    private val recipes = FakeRecipeRepository(PlainRice, EggRoll)
    private val diary = FakeFoodDiaryRepository()
    private val plan = FakeMealPlanRepository(diary)
    private val meals = FakeMealRepository(TwoRoti, RiceTwice)
    private val lunchTomorrow = PlanPlace(today.plusDays(1), Meal.LUNCH)
    private val ownMeal = RiceTwice.copy(id = "own", name = "Hostel lunch", isOwn = true, copiedFromId = RiceTwice.id)

    @Test
    fun `a new meal is saved and planned where the user came from`() =
        runTest(dispatcher) {
            val handle = SavedStateHandle()
            val viewModel = open(mealId = null, handle)
            assertEquals(listOf(Meal.LUNCH), viewModel.now.meal.goodFor)
            assertEquals(R.string.routine_needs_name, viewModel.now.missing)
            viewModel.rename(" Hostel lunch ")
            viewModel.changeGoodFor(Meal.LUNCH)
            runCurrent()
            assertEquals(R.string.meal_needs_time, viewModel.now.missing)
            viewModel.changeGoodFor(Meal.DINNER)
            viewModel.changeGoodFor(Meal.BREAKFAST)
            runCurrent()
            assertEquals(R.string.meal_needs_part, viewModel.now.missing)
            viewModel.save()
            runCurrent()
            assertNull(viewModel.end.value)

            viewModel.openPicker()
            viewModel.search("roti")
            runCurrent()
            viewModel.pick(
                viewModel.now.search.content.foods
                    .single(),
            )
            viewModel.changeGrams(120)
            viewModel.done()
            viewModel.openPicker()
            viewModel.choose(AddFoodFilter.RECIPES)
            runCurrent()
            assertEquals("The search is empty again", "", viewModel.now.search.query)
            viewModel.pick(
                viewModel.now.search.content.recipes
                    .first(),
            )
            viewModel.changeServings(0)
            viewModel.done()
            runCurrent()

            val again = open(mealId = null, handle)
            assertEquals("Android closed the app", viewModel.now.meal, again.now.meal)
            meals.canSave = false
            again.save()
            runCurrent()
            assertTrue(again.now.saveFailed)
            meals.canSave = true
            repeat(2) { again.save() }
            runCurrent()
            assertEquals(MealEditorEnd.Saved, again.end.value)
            val saved = meals.all.value.single { it.isOwn }
            assertEquals("Hostel lunch", saved.name)
            assertEquals(listOf(Meal.BREAKFAST, Meal.DINNER), saved.goodFor)
            assertEquals(listOf(120, 1), saved.parts.amounts())
            val planned = plan.planned.value.single()
            assertEquals(lunchTomorrow, PlanPlace(planned.date, planned.meal))
            assertEquals(saved, planned.dish)
        }

    @Test
    fun `a meal without a place only goes into the list`() =
        runTest(dispatcher) {
            val viewModel = open(mealId = null, place = null)
            assertEquals("The user has to say it", emptyList<Meal>(), viewModel.now.meal.goodFor)
            viewModel.rename("Paneer bowl")
            viewModel.changeGoodFor(Meal.DINNER)
            viewModel.openPicker()
            viewModel.search("roti")
            runCurrent()
            viewModel.pick(
                viewModel.now.search.content.foods
                    .single(),
            )
            viewModel.done()
            viewModel.save()
            runCurrent()
            assertEquals(MealEditorEnd.Saved, viewModel.end.value)
            assertEquals(
                "Paneer bowl",
                meals.all.value
                    .single { it.isOwn }
                    .name,
            )
            assertEquals(emptyList<PlannedMeal>(), plan.planned.value)
        }

    @Test
    fun `raw or cooked is asked unless it was eaten before`() =
        runTest(dispatcher) {
            val rice = Choice.OfFood(Rice, Rice.variants.last(), grams = 100)
            val viewModel = open(mealId = null)
            viewModel.openPicker()
            viewModel.pick(rice)
            runCurrent()
            assertEquals(Rice, viewModel.now.food)
            assertNull(viewModel.now.part)
            viewModel.done()
            runCurrent()
            assertTrue(
                "Not complete",
                viewModel.now.meal.parts
                    .isEmpty(),
            )

            viewModel.openPicker()
            viewModel.pick(rice)
            viewModel.choose(Rice.variants.last())
            viewModel.back()
            runCurrent()
            assertEquals(MealEdit.Page.Picker, viewModel.now.edit.page)
            assertTrue(
                "The user went back",
                viewModel.now.meal.parts
                    .isEmpty(),
            )

            diary.save(listOf(eaten("1", now, Meal.LUNCH, Rice, grams = 150)))
            val later = open(mealId = null)
            later.pick(rice.copy(grams = 150))
            later.done()
            runCurrent()
            assertEquals(
                listOf(150),
                later.now.meal.parts
                    .amounts(),
            )
        }

    @Test
    fun `a meal of the app is copied, and the copy takes its place`() =
        runTest(dispatcher) {
            plan.plan(lunchTomorrow.date, Meal.LUNCH, RiceTwice)
            plan.plan(lunchTomorrow.date, Meal.DINNER, RiceTwice)
            val viewModel = open(RiceTwice.id)
            assertFalse(viewModel.now.edit.isChanged)
            assertFalse(viewModel.now.edit.isInList)
            viewModel.openPart(
                viewModel.now.meal.parts
                    .last()
                    .id,
            )
            viewModel.changeGrams(200)
            viewModel.back()
            runCurrent()
            assertTrue("Going back keeps it", viewModel.now.edit.isChanged)
            viewModel.save()
            runCurrent()
            val copy = meals.all.value.first()
            assertEquals(RiceTwice.id, copy.copiedFromId)
            assertEquals(listOf(2, 200), copy.parts.amounts())
            assertTrue(copy.parts.none { part -> RiceTwice.parts.any { it.id == part.id } })
            assertTrue(RiceTwice in meals.all.value)
            assertEquals(
                listOf(copy, RiceTwice),
                plan.planned.value
                    .sortedBy { it.meal }
                    .map { it.dish },
            )
        }

    @Test
    fun `an own meal is changed in place, or removed after saying what goes with it`() =
        runTest(dispatcher) {
            meals.save(ownMeal)
            listOf(0L, 1L, 2L).forEach { plan.plan(today.plusDays(it), Meal.LUNCH, ownMeal) }
            plan.plan(today.plusDays(2), Meal.DINNER, ownMeal)
            val eatenToday = plan.planned.value.first()
            plan.eat(eatenToday.id, listOf(eaten("1", now, Meal.LUNCH, Roti, grams = 40)))
            val before = plan.planned.value
            val viewModel = open(ownMeal.id)
            assertEquals("Two days, one of them twice", 2, viewModel.now.plannedDays)
            viewModel.openPart(ownMeal.parts.first().id)
            viewModel.removePart()
            viewModel.save()
            runCurrent()
            assertEquals(
                listOf(100),
                meals.all.value
                    .first()
                    .parts
                    .amounts(),
            )
            assertEquals("Follows by itself", before, plan.planned.value)

            val remove = open(ownMeal.id)
            remove.removeMeal()
            runCurrent()
            assertEquals(MealEditorEnd.Removed, remove.end.value)
            assertEquals(listOf(TwoRoti, RiceTwice), meals.all.value)
            assertEquals(MealEditorEnd.Gone, open(ownMeal.id).end.value)
        }

    @Test
    fun `a recipe that was removed stays in the meal`() =
        runTest(dispatcher) {
            meals.save(ownMeal)
            recipes.all.value = emptyList()
            val viewModel = open(ownMeal.id)
            assertEquals(ownMeal, viewModel.now.meal)
            assertTrue(
                viewModel.now.search.content.recipes
                    .isEmpty(),
            )
            viewModel.rename("Lunch")
            viewModel.save()
            runCurrent()
            assertEquals(ownMeal.copy(name = "Lunch"), meals.all.value.first())
        }

    private val MealEditorViewModel.now get() = checkNotNull(state.value)

    private fun List<MealPart>.amounts() =
        map {
            when (it) {
                is MealPart.OfFood -> it.grams
                is MealPart.OfRecipe -> it.halfServings
            }
        }

    private fun TestScope.open(
        mealId: String?,
        handle: SavedStateHandle = SavedStateHandle(),
        place: PlanPlace? = lunchTomorrow,
    ): MealEditorViewModel {
        val clock = Clock.fixed(now.atZone(zone).toInstant(), zone)
        val viewModel =
            MealEditorViewModel(mealId, place, foods, recipes, diary, meals, plan, clock, handle)
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }
}
