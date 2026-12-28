package io.github.sameer745288.zorlift.exercise

import androidx.lifecycle.SavedStateHandle
import io.github.sameer745288.zorlift.domain.training.EquipmentGroup
import io.github.sameer745288.zorlift.domain.training.Exercise
import io.github.sameer745288.zorlift.domain.training.LoadType
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.MuscleGroup
import io.github.sameer745288.zorlift.domain.training.NewExercise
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

@OptIn(ExperimentalCoroutinesApi::class)
class NewExerciseViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val saved = SavedStateHandle()
    private val repository =
        FakeExerciseRepository(
            Exercise(
                id = "bench-press",
                name = "Bench press",
                equipment = EquipmentGroup.BARBELL,
                muscleGroup = MuscleGroup.CHEST,
                logType = LogType.WEIGHT_REPS,
                loadType = LoadType.EXTERNAL,
                muscles = listOf("chest"),
                needs = null,
                steps = emptyList(),
                tip = null,
                demoId = null,
            ),
        )
    private val landminePress =
        NewExercise("Landmine press", MuscleGroup.SHOULDERS, EquipmentGroup.BARBELL, LogType.WEIGHT_REPS)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `nothing is saved until everything is said`() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            viewModel.rename("  ")
            viewModel.choose(MuscleGroup.SHOULDERS)
            viewModel.choose(EquipmentGroup.BARBELL)
            viewModel.choose(LogType.WEIGHT_REPS)
            runCurrent()
            assertNull("A name of spaces is no name", viewModel.state.value.exercise)
            viewModel.save()
            runCurrent()
            assertTrue(repository.created.isEmpty())

            viewModel.rename(" Landmine press ")
            viewModel.save()
            viewModel.save()
            runCurrent()
            assertEquals("Two taps make one exercise", listOf(landminePress), repository.created)
            assertTrue(viewModel.state.value.isDone)
        }

    @Test
    fun `a name that is taken gets a warning, but can be saved`() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            fillIn(viewModel)
            assertFalse(viewModel.state.value.isNameTaken)
            viewModel.rename("bench Press ")
            runCurrent()
            assertTrue(viewModel.state.value.isNameTaken)
            viewModel.save()
            runCurrent()
            assertEquals("bench Press", repository.created.single().name)
        }

    @Test
    fun `a failure keeps the form and can be tried again`() =
        runTest(dispatcher) {
            repository.isFull = true
            val viewModel = viewModel()
            fillIn(viewModel)
            viewModel.save()
            runCurrent()
            assertTrue(viewModel.state.value.saveFailed)
            assertEquals("After Android closed the app", landminePress, viewModel().state.value.exercise)

            repository.isFull = false
            viewModel.save()
            runCurrent()
            assertEquals(false to true, viewModel.state.value.run { saveFailed to isDone })
        }

    private fun TestScope.viewModel(): NewExerciseViewModel {
        val viewModel = NewExerciseViewModel(repository, saved)
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }

    private fun TestScope.fillIn(viewModel: NewExerciseViewModel) {
        viewModel.rename(landminePress.name)
        viewModel.choose(landminePress.muscleGroup)
        viewModel.choose(landminePress.equipment)
        viewModel.choose(landminePress.logType)
        runCurrent()
    }
}
