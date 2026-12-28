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
class ExerciseFormViewModelTest {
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
            assertNull("A name of spaces is no name", viewModel.now().exercise)
            viewModel.save()
            runCurrent()
            assertTrue(repository.created.isEmpty())

            viewModel.rename(" Landmine press ")
            viewModel.save()
            viewModel.save()
            runCurrent()
            assertEquals("Two taps make one exercise", listOf(landminePress), repository.created)
            assertTrue(viewModel.now().isDone)
        }

    @Test
    fun `a name that is taken gets a warning, but can be saved`() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            fillIn(viewModel)
            assertFalse(viewModel.now().isNameTaken)
            viewModel.rename("bench Press ")
            runCurrent()
            assertTrue(viewModel.now().isNameTaken)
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
            assertTrue(viewModel.now().saveFailed)
            assertEquals("After Android closed the app", landminePress, viewModel().now().exercise)

            repository.isFull = false
            viewModel.save()
            runCurrent()
            assertEquals(false to true, viewModel.now().run { saveFailed to isDone })
        }

    @Test
    fun `an own exercise is changed, and its own name is not a double`() =
        runTest(dispatcher) {
            val viewModel = viewModel("bench-press")
            assertFalse(viewModel.now().isNameTaken)
            viewModel.rename("Floor press")
            viewModel.choose(LogType.REPS)
            viewModel.save()
            runCurrent()
            val floorPress = NewExercise("Floor press", MuscleGroup.CHEST, EquipmentGroup.BARBELL, LogType.REPS)
            assertEquals(mapOf("bench-press" to floorPress), repository.changed)
            assertTrue(viewModel.now().isDone && repository.created.isEmpty())
        }

    @Test
    fun `logged sets decide what is logged`() =
        runTest(dispatcher) {
            repository.hasSets = true
            val viewModel = viewModel("bench-press")
            viewModel.choose(LogType.TIME)
            runCurrent()
            assertEquals(LogType.WEIGHT_REPS, viewModel.now().logType)
        }

    @Test
    fun `removing says when it did not work`() =
        runTest(dispatcher) {
            repository.isFull = true
            val viewModel = viewModel("bench-press")
            viewModel.remove()
            runCurrent()
            assertEquals(true to false, viewModel.now().run { saveFailed to isRemoved })

            repository.isFull = false
            viewModel.remove()
            viewModel.save()
            runCurrent()
            assertEquals(false to true, viewModel.now().run { saveFailed to isRemoved })
            assertEquals(listOf("bench-press"), repository.removed)
            assertTrue("Only the first tap counts", repository.changed.isEmpty())
        }

    @Test
    fun `an exercise that is gone closes the form`() =
        runTest(dispatcher) { assertTrue(viewModel("gone").now().isDone) }

    private fun ExerciseFormViewModel.now() = checkNotNull(state.value)

    private fun TestScope.viewModel(exerciseId: String? = null): ExerciseFormViewModel {
        val viewModel = ExerciseFormViewModel(exerciseId, repository, saved)
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }

    private fun TestScope.fillIn(viewModel: ExerciseFormViewModel) {
        viewModel.rename(landminePress.name)
        viewModel.choose(landminePress.muscleGroup)
        viewModel.choose(landminePress.equipment)
        viewModel.choose(landminePress.logType)
        runCurrent()
    }
}
