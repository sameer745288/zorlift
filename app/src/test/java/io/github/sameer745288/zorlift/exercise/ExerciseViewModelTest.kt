package io.github.sameer745288.zorlift.exercise

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.domain.training.EquipmentGroup
import io.github.sameer745288.zorlift.domain.training.Exercise
import io.github.sameer745288.zorlift.domain.training.ExerciseRepository
import io.github.sameer745288.zorlift.domain.training.LoadType
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.MuscleGroup
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.RoutineExercise
import io.github.sameer745288.zorlift.domain.training.RoutineRepository
import io.github.sameer745288.zorlift.domain.training.RoutineSummary
import io.github.sameer745288.zorlift.history.FakeHistoryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class ExerciseViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    private val curl =
        Exercise(
            id = "curl",
            name = "Curl",
            equipment = EquipmentGroup.DUMBBELLS,
            muscleGroup = MuscleGroup.ARMS,
            logType = LogType.WEIGHT_REPS,
            loadType = LoadType.EXTERNAL,
            muscles = emptyList(),
            needs = null,
            steps = emptyList(),
            tip = null,
            demoId = null,
        )

    private val stored = listOf(routine("Pull", "row", "curl"), routine("Push", "bench"))

    private val exercises =
        object : ExerciseRepository {
            override val all = flowOf(listOf(curl))

            override fun byId(id: String) = flowOf(curl)
        }

    private val routines =
        object : RoutineRepository {
            override val all =
                flowOf(stored.map { RoutineSummary(it.id, it.name, it.exercises.size, it.sets, lastDone = null) })

            override val withExercises get() = error("Not used here")

            override suspend fun byId(id: String) = stored.find { it.id == id }

            override suspend fun save(routine: Routine) = false

            override suspend fun remove(id: String) = Unit

            override suspend fun reorder(ids: List<String>) = Unit
        }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `knows which routines have the exercise already`() =
        runTest(dispatcher) {
            val figures = Figures(ApplicationProvider.getApplicationContext<Context>())
            val viewModel = ExerciseViewModel("curl", exercises, FakeHistoryRepository(), routines, figures)
            assertEquals(
                listOf(RoutineChoice("Pull", "Pull", 2, true), RoutineChoice("Push", "Push", 1, false)),
                viewModel.state
                    .filterNotNull()
                    .first()
                    .routines,
            )
        }

    private fun routine(
        name: String,
        vararg exercises: String,
    ) = Routine(
        id = name,
        name = name,
        exercises =
            exercises.map {
                RoutineExercise(
                    id = it,
                    exerciseId = it,
                    name = it,
                    logType = LogType.WEIGHT_REPS,
                    usesBarbell = false,
                    usesWeight = true,
                    muscleGroup = MuscleGroup.CHEST,
                )
            },
    )
}
