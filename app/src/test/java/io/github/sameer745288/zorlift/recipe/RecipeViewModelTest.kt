package io.github.sameer745288.zorlift.recipe

import androidx.lifecycle.SavedStateHandle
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
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RecipeViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val recipes = FakeRecipeRepository(PlainRice, EggRoll)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `starts with the servings of the recipe and stays between 1 and 8`() =
        runTest(dispatcher) {
            val handle = SavedStateHandle()
            val viewModel = open(handle = handle)
            assertEquals(RecipeState(PlainRice, people = 2, changeFailed = false), viewModel.state.value)
            viewModel.cookFor(9)
            runCurrent()
            assertEquals(8, viewModel.state.value?.people)
            assertEquals("Android closed the app", 8, open(handle = handle).state.value?.people)
            viewModel.cookFor(0)
            runCurrent()
            assertEquals(1, viewModel.state.value?.people)
        }

    @Test
    fun `the heart says when it could not be saved`() =
        runTest(dispatcher) {
            val viewModel = open()
            recipes.canSave = false
            viewModel.changeSaved(true)
            runCurrent()
            assertEquals(RecipeState(PlainRice, people = 2, changeFailed = true), viewModel.state.value)
            recipes.canSave = true
            viewModel.changeSaved(true)
            runCurrent()
            val saved = PlainRice.copy(isSaved = true)
            assertEquals(RecipeState(saved, people = 2, changeFailed = false), viewModel.state.value)
        }

    @Test
    fun `a recipe that is gone has no page`() =
        runTest(dispatcher) { assertNull(checkNotNull(open(id = "gone").state.value).recipe) }

    private fun TestScope.open(
        id: String = PlainRice.id,
        handle: SavedStateHandle = SavedStateHandle(),
    ): RecipeViewModel {
        val viewModel = RecipeViewModel(id, recipes, handle)
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }
}
