package io.github.sameer745288.zorlift.recipe

import androidx.lifecycle.SavedStateHandle
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.budget.FakePriceRepository
import io.github.sameer745288.zorlift.budget.price
import io.github.sameer745288.zorlift.budget.priceBook
import io.github.sameer745288.zorlift.domain.food.Diet
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.Recipe
import io.github.sameer745288.zorlift.nutrition.FakeFoodDiaryRepository
import io.github.sameer745288.zorlift.nutrition.FakeFoodRepository
import io.github.sameer745288.zorlift.nutrition.Rice
import io.github.sameer745288.zorlift.nutrition.Roti
import io.github.sameer745288.zorlift.recipe.RecipeEdit.Page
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

@OptIn(ExperimentalCoroutinesApi::class)
class RecipeEditorViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val egg =
        Roti.copy(
            id = "egg",
            name = "Egg",
            diet = Diet.EGG,
            variants =
                Roti.variants.map {
                    it.copy("egg-as-sold")
                },
        )
    private val foods = FakeFoodRepository(Rice, Roti, egg)
    private val own = PlainRice.copy(id = "own", name = "My rice", isOwn = true, cookedGrams = 840)
    private val recipes = FakeRecipeRepository(own, PlainRice)
    private val prices = FakePriceRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a new recipe starts with its details and needs a name and one ingredient`() =
        runTest(dispatcher) {
            val editor = open(null)
            assertEquals(Page.Details(isFirst = true), editor.page)
            assertFalse(editor.now.edit.isChanged)
            assertEquals(R.string.routine_needs_name, editor.now.missing)
            editor.rename("Fried rice ")
            editor.changeGoodFor(Meal.DINNER)
            editor.change { it.copy(toTaste = " Salt ") }
            editor.done()
            runCurrent()
            assertEquals(R.string.recipe_needs_ingredient, editor.now.missing)
            editor.save()
            runCurrent()
            assertNull(editor.end.value)

            editor.openPicker()
            editor.search("chaval")
            runCurrent()
            assertEquals(listOf(Rice), editor.now.foods)
            editor.pick(Rice)
            runCurrent()
            assertNull("Raw or cooked is asked", editor.ingredient.variantId)
            editor.done()
            editor.openPicker()
            editor.pick(Rice)
            editor.choose(Rice.variants.first())
            editor.changeGrams(150)
            editor.changeSoaking(true)
            editor.done()
            runCurrent()
            assertNull(editor.now.missing)
            repeat(2) { editor.save() }
            runCurrent()

            val saved = recipes.all.value.first()
            assertEquals(RecipeEditorEnd.Saved(saved.id), editor.end.value)
            assertEquals(listOf<Any?>("Fried rice", "Salt", true), listOf(saved.name, saved.toTaste, saved.isOwn))
            assertEquals(listOf(Meal.DINNER) to Diet.VEG, saved.goodFor to saved.diet)
            assertEquals("Nothing without its form", listOf(150), saved.ingredients.map { it.grams })
            assertTrue(saved.soaksOvernight)
            assertEquals(3, recipes.all.value.size)
        }

    @Test
    fun `an own version shares nothing with the recipe of the app`() =
        runTest(dispatcher) {
            val editor = open(PlainRice.id)
            assertEquals(Page.Overview, editor.page)
            assertFalse(editor.now.edit.isChanged || editor.now.edit.isInList)
            editor.save()
            runCurrent()
            val copy = recipes.all.value.first()
            assertEquals(PlainRice.id, copy.copiedFromId)
            assertFalse(copy.id == PlainRice.id || copy.ingredients.single().id == PlainRice.ingredients.single().id)
            assertEquals(listOf(copy.ingredients.single().id), copy.steps.first().uses)
            assertEquals(PlainRice.serving, copy.serving)
            assertTrue(PlainRice in recipes.all.value)
        }

    @Test
    fun `a page changes the recipe when the user leaves it, if it is complete`() =
        runTest(dispatcher) {
            val editor = open(own.id)
            val rice = own.ingredients.single().id
            editor.openIngredient(rice)
            editor.changeSoaking(true)
            editor.choose(Rice.variants.last())
            runCurrent()
            assertEquals("The scale showed the same", 300, editor.ingredient.grams)
            assertFalse("Cooked rice does not soak", editor.ingredient.soaksOvernight)
            editor.changeGrams(0)
            editor.back()
            runCurrent()
            assertEquals(own, editor.now.recipe)

            editor.openWeight()
            editor.changeWeight(900)
            editor.back()
            runCurrent()
            assertEquals(450, editor.now.recipe.servingGrams)
            editor.openWeight()
            editor.removeFromRecipe()
            editor.openPicker()
            editor.pick(Roti)
            editor.back()
            runCurrent()
            assertEquals("Back to the search", Page.Picker, editor.page)
            assertEquals(own.copy(cookedGrams = null), editor.now.recipe)
        }

    @Test
    fun `steps are added, moved and removed`() =
        runTest(dispatcher) {
            val editor = open(own.id)
            editor.showSteps(true)
            editor.openStep(null)
            editor.changeStep { it.copy(text = "Soak it.", minutes = 30) }
            editor.moveStep(-1)
            editor.moveStep(-1)
            editor.back()
            runCurrent()
            assertEquals(
                listOf("Soak it.") + own.steps.map { it.text },
                editor.now.recipe.steps
                    .map { it.text },
            )
            assertTrue(editor.now.edit.showsSteps)

            editor.openStep(null)
            editor.back()
            editor.openStep(
                editor.now.edit.draft.steps
                    .last()
                    .id,
            )
            editor.removeFromRecipe()
            runCurrent()
            assertEquals(
                "Not an empty one",
                listOf("Soak it.", "Rinse the rice."),
                editor.now.recipe.steps
                    .map { it.text },
            )
            editor.openIngredient(own.ingredients.single().id)
            editor.removeFromRecipe()
            runCurrent()
            assertTrue(
                editor.now.recipe.steps
                    .all { it.uses.isEmpty() },
            )
            assertEquals(R.string.recipe_needs_ingredient, editor.now.missing)
        }

    @Test
    fun `an egg changes the mark until it is taken out`() =
        runTest(dispatcher) {
            val editor = open(own.id)
            add(editor, egg)
            assertEquals(Diet.EGG, editor.now.recipe.diet)
            editor.change { it.copy(diet = Diet.VEG) }
            runCurrent()
            assertEquals(Diet.EGG, editor.now.recipe.diet)
            editor.openIngredient(
                editor.now.recipe.ingredients
                    .last()
                    .id,
            )
            editor.removeFromRecipe()
            runCurrent()
            assertEquals(Diet.VEG, editor.now.recipe.diet)
        }

    @Test
    fun `a failure is said, and nothing is lost`() =
        runTest(dispatcher) {
            val editor = open(own.id)
            editor.rename("Better rice")
            recipes.canSave = false
            editor.save()
            runCurrent()
            assertTrue(editor.now.saveFailed && editor.now.edit.isChanged)
            assertNull(editor.end.value)
            recipes.canSave = true
            foods.all.value = listOf(Roti)
            editor.save()
            runCurrent()
            assertNull("Not without the rice", editor.end.value)
            foods.all.value = listOf(Rice, Roti)
            editor.save()
            runCurrent()
            assertEquals(RecipeEditorEnd.Saved(own.id), editor.end.value)
            assertEquals(listOf(own.copy(name = "Better rice"), PlainRice), recipes.all.value)
        }

    @Test
    fun `only an own recipe can be removed`() =
        runTest(dispatcher) {
            val editor = open(own.id)
            assertTrue(editor.now.edit.isInList)
            editor.removeRecipe()
            runCurrent()
            assertEquals(RecipeEditorEnd.Removed, editor.end.value)
            assertEquals(listOf<Recipe>(PlainRice), recipes.all.value)
            assertEquals(RecipeEditorEnd.Gone, open(own.id).end.value)
        }

    @Test
    fun `the draft survives the app being closed`() =
        runTest(dispatcher) {
            val handle = SavedStateHandle()
            open(own.id, handle).apply {
                openIngredient(own.ingredients.single().id)
                changeGrams(400)
            }
            val again = open(own.id, handle)
            assertEquals(400, again.ingredient.grams)
            again.back()
            runCurrent()
            assertTrue(again.now.edit.isChanged)
        }

    @Test
    fun `a timer goes in minutes, and then in fives`() {
        assertEquals(1, null.nextMinutes(up = true))
        assertEquals(listOf(10, 15, 180), listOf(9, 10, 178).map { it.nextMinutes(up = true) })
        assertEquals(listOf(null, 9, 10, 175), listOf(1, 10, 15, 180).map { it.nextMinutes(up = false) })
        assertNull(null.nextMinutes(up = false))
        assertEquals(
            listOf(10, 480, 470, 0),
            listOf(0.nextTen(true), 471.nextTen(true), 471.nextTen(false), 0.nextTen(false)),
        )
        assertEquals(listOf(30, 5), listOf(25.nextFive(up = true), 5.nextFive(up = false)))
    }

    private val RecipeEditorViewModel.now get() = checkNotNull(state.value)
    private val RecipeEditorViewModel.page get() = now.edit.page
    private val RecipeEditorViewModel.ingredient get() = (page as Page.Amount).ingredient

    private fun TestScope.add(
        editor: RecipeEditorViewModel,
        food: Food,
    ) {
        editor.openPicker()
        editor.pick(food)
        editor.done()
        runCurrent()
    }

    @Test
    fun `says what a serving costs once everything in it has a price`() =
        runTest(dispatcher) {
            val editor = open(own.id)
            assertNull(editor.now.paise)
            prices.save(listOf(Rice.price(60)))
            runCurrent()
            assertEquals("150 g of rice", 900, editor.now.paise)
            editor.change { it.copy(servings = 3) }
            runCurrent()
            assertEquals(600, editor.now.paise)
            add(editor, Roti)
            assertNull(editor.now.paise)
        }

    private fun TestScope.open(
        id: String?,
        handle: SavedStateHandle = SavedStateHandle(),
    ): RecipeEditorViewModel {
        val book = priceBook(FakeFoodDiaryRepository(), Clock.systemDefaultZone(), prices, foods, recipes)
        val editor = RecipeEditorViewModel(id, foods, recipes, book, handle)
        backgroundScope.launch { editor.state.collect {} }
        runCurrent()
        return editor
    }
}
