package io.github.sameer745288.zorlift.exercise

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.domain.training.EquipmentGroup
import io.github.sameer745288.zorlift.domain.training.Exercise
import io.github.sameer745288.zorlift.domain.training.ExerciseRepository
import io.github.sameer745288.zorlift.domain.training.LoadType
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.MuscleGroup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class LibraryViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val saved = SavedStateHandle()
    private var isFull = false
    private val repository =
        object : ExerciseRepository {
            override val all =
                flow {
                    if (isFull) throw IOException("disk full")
                    emit(
                        listOf(
                            exercise("push-up", EquipmentGroup.NO_EQUIPMENT, MuscleGroup.CHEST),
                            exercise("bench-press", EquipmentGroup.BARBELL, MuscleGroup.CHEST),
                            exercise("back-squat", EquipmentGroup.BARBELL, MuscleGroup.LEGS),
                        ),
                    )
                }

            override fun byId(id: String) = flowOf(null)
        }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the filters narrow the list and are kept`() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            assertEquals(listOf("push-up", "bench-press", "back-squat"), viewModel.shown())
            assertEquals(
                listOf(EquipmentGroup.NO_EQUIPMENT, EquipmentGroup.BARBELL),
                (viewModel.state.value.content as LibraryContent.Ready).equipmentChoices,
            )
            viewModel.choose(EquipmentGroup.BARBELL)
            viewModel.choose(MuscleGroup.CHEST)
            runCurrent()
            assertEquals(listOf("bench-press"), viewModel.shown())
            assertEquals("After Android closed the app", listOf("bench-press"), viewModel().shown())
        }

    @Test
    fun `a failure is shown and can be tried again`() =
        runTest(dispatcher) {
            isFull = true
            val viewModel = viewModel()
            assertEquals(LibraryContent.Failed, viewModel.state.value.content)

            isFull = false
            viewModel.tryAgain()
            runCurrent()
            assertEquals(3, viewModel.shown().size)
        }

    private fun TestScope.viewModel(): LibraryViewModel {
        val figures = Figures(ApplicationProvider.getApplicationContext<Context>())
        val viewModel = LibraryViewModel(repository, figures, saved)
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }

    private fun LibraryViewModel.shown() =
        (state.value.content as LibraryContent.Ready).sections.flatMap { it.exercises }.map { it.id }

    private fun exercise(
        id: String,
        equipment: EquipmentGroup,
        muscle: MuscleGroup,
    ) = Exercise(
        id,
        id,
        equipment,
        muscle,
        LogType.WEIGHT_REPS,
        LoadType.EXTERNAL,
        emptyList(),
        null,
        emptyList(),
        null,
        null,
    )
}
