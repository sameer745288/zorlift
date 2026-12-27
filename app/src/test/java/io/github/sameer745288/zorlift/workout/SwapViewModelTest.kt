package io.github.sameer745288.zorlift.workout

import androidx.lifecycle.SavedStateHandle
import io.github.sameer745288.zorlift.domain.training.Equipment
import io.github.sameer745288.zorlift.domain.training.EquipmentGroup
import io.github.sameer745288.zorlift.domain.training.Exercise
import io.github.sameer745288.zorlift.domain.training.ExerciseRepository
import io.github.sameer745288.zorlift.domain.training.LiveExercise
import io.github.sameer745288.zorlift.domain.training.LiveWorkout
import io.github.sameer745288.zorlift.domain.training.LoadType
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.LoggedSet
import io.github.sameer745288.zorlift.domain.training.MuscleGroup
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.RoutineExercise
import io.github.sameer745288.zorlift.domain.training.RoutineRepository
import io.github.sameer745288.zorlift.domain.training.RoutineSummary
import io.github.sameer745288.zorlift.domain.training.SetType
import io.github.sameer745288.zorlift.domain.training.Swap
import io.github.sameer745288.zorlift.domain.training.WorkoutRepository
import io.github.sameer745288.zorlift.equipment.FakeEquipmentRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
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
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class SwapViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val swaps = mutableListOf<Triple<String, String, Boolean>>()
    private val saved = SavedStateHandle()
    private val equipment = FakeEquipmentRepository()
    private var isFull = false
    private var routine: Routine? =
        Routine(
            id = "push-a",
            name = "Push A",
            exercises =
                listOf(
                    RoutineExercise("r", "bench", "Bench press", LogType.WEIGHT_REPS, true, true, MuscleGroup.CHEST),
                ),
        )

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the closest is chosen and the routine stays the same`() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            assertEquals("fly", viewModel.now.chosenId)
            assertEquals(listOf(12_500, null), viewModel.now.choices.map { it.lastWeightGrams })
            viewModel.swap()
            viewModel.swap()
            runCurrent()
            assertEquals(listOf(Triple("live", "fly", false)), swaps)
            assertTrue(viewModel.now.isDone)
        }

    @Test
    fun `what the user has the equipment for is chosen`() =
        runTest(dispatcher) {
            equipment.change(emptySet())
            assertEquals("push-up", viewModel().now.chosenId)
        }

    @Test
    fun `a filter never leaves a hidden exercise chosen`() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            viewModel.filter(EquipmentGroup.NO_EQUIPMENT)
            assertEquals("push-up", viewModel.now.chosenId)
            viewModel.filter(null)
            assertEquals("Still in sight", "push-up", viewModel.now.chosenId)
            viewModel.changeRoutine(true)

            val reopened = viewModel()
            assertEquals(viewModel.now, reopened.now)
            reopened.swap()
            runCurrent()
            assertEquals(listOf(Triple("live", "push-up", true)), swaps)
        }

    @Test
    fun `a routine that is gone is not offered`() =
        runTest(dispatcher) {
            routine = null
            assertNull(viewModel().now.inRoutine)
        }

    @Test
    fun `a swap that was not saved stays on screen and says so`() =
        runTest(dispatcher) {
            isFull = true
            val viewModel = viewModel()
            viewModel.swap()
            runCurrent()
            assertTrue(viewModel.now.saveFailed)
            assertFalse(viewModel.now.isDone)
        }

    private val SwapViewModel.now get() = checkNotNull(state.value)

    private fun viewModel() =
        SwapViewModel(
            "live",
            workouts,
            exercises,
            equipment,
            routines,
            saved,
        ).also { dispatcher.scheduler.runCurrent() }

    private val workouts =
        object : WorkoutRepository {
            override val live =
                flowOf(LiveWorkout("w", "push-a", "Push A", Instant.EPOCH, Instant.EPOCH, null, null, listOf(bench)))

            override suspend fun swap(
                exerciseId: String,
                newExerciseId: String,
                inRoutine: Boolean,
            ): Boolean {
                if (!isFull) swaps += Triple(exerciseId, newExerciseId, inRoutine)
                return !isFull
            }

            override suspend fun lastTime(exerciseId: String) =
                listOf(LoggedSet(SetType.WORKING, 12_500, 10)).filter { exerciseId == "fly" }

            override suspend fun startWith(
                exerciseId: String,
                name: String,
            ) = error("Not used here")

            override suspend fun add(exerciseId: String) = error("Not used here")

            override suspend fun stop(id: String) = error("Not used here")

            override suspend fun goOn(id: String) = error("Not used here")

            override suspend fun start(routineId: String) = error("Not used here")

            override suspend fun log(
                exerciseId: String,
                position: Int,
                set: LoggedSet,
                restSeconds: Int?,
            ) = error("Not used here")

            override suspend fun changeRestEnd(end: Instant?) = error("Not used here")

            override suspend fun summary() = error("Not used here")

            override suspend fun finish() = error("Not used here")
        }

    private val exercises =
        object : ExerciseRepository {
            override val all =
                flowOf(
                    listOf(
                        exercise("bench", EquipmentGroup.BARBELL, "fly", "push-up"),
                        exercise("fly", EquipmentGroup.DUMBBELLS).copy(requires = setOf(Equipment.DUMBBELLS)),
                        exercise("push-up", EquipmentGroup.NO_EQUIPMENT),
                    ),
                )

            override fun byId(id: String) = flowOf(null)
        }

    private val routines =
        object : RoutineRepository {
            override val all = flowOf(emptyList<RoutineSummary>())

            override val withExercises get() = error("Not used here")

            override suspend fun byId(id: String) = routine

            override suspend fun save(routine: Routine) = error("Not used here")

            override suspend fun remove(id: String) = error("Not used here")

            override suspend fun reorder(ids: List<String>) = error("Not used here")
        }

    private fun exercise(
        id: String,
        equipment: EquipmentGroup,
        vararg swaps: String,
    ) = Exercise(
        id = id,
        name = id,
        equipment = equipment,
        muscleGroup = MuscleGroup.CHEST,
        logType = LogType.WEIGHT_REPS,
        loadType = LoadType.EXTERNAL,
        muscles = listOf("chest"),
        needs = null,
        steps = emptyList(),
        tip = null,
        demoId = null,
        swaps = swaps.map { Swap(it, "Why $it") },
    )

    private companion object {
        val bench =
            LiveExercise(
                id = "live",
                exerciseId = "bench",
                name = "Bench press",
                logType = LogType.WEIGHT_REPS,
                usesBarbell = true,
                usesWeight = true,
                perHand = false,
                needsWeight = true,
                plannedSets = 4,
                repsMax = 8,
                secondsTarget = null,
                restSeconds = 150,
                startWeightGrams = null,
                supersetGroup = null,
                logged = emptyList(),
                lastTime = emptyList(),
            )
    }
}
