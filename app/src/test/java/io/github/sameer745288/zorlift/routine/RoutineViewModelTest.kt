package io.github.sameer745288.zorlift.routine

import androidx.lifecycle.SavedStateHandle
import io.github.sameer745288.zorlift.domain.training.EquipmentGroup
import io.github.sameer745288.zorlift.domain.training.Exercise
import io.github.sameer745288.zorlift.domain.training.LoadType
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.MuscleGroup
import io.github.sameer745288.zorlift.domain.training.Progression
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.RoutineRepository
import io.github.sameer745288.zorlift.domain.training.RoutineSummary
import io.github.sameer745288.zorlift.domain.training.Targets
import io.github.sameer745288.zorlift.exercise.FakeExerciseRepository
import io.github.sameer745288.zorlift.routine.RoutineEditorState.Page
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream

@OptIn(ExperimentalCoroutinesApi::class)
class RoutineViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val stored = mutableMapOf<String, Routine>()
    private var isFull = false

    private val routines =
        object : RoutineRepository {
            override val all = flowOf(emptyList<RoutineSummary>())

            override val withExercises get() = error("Not used here")

            override suspend fun byId(id: String) = stored[id]

            override suspend fun save(routine: Routine): Boolean {
                if (!isFull) stored[routine.id] = routine
                return !isFull
            }

            override suspend fun remove(id: String) {
                stored -= id
            }

            override suspend fun reorder(ids: List<String>) = Unit
        }

    private val exercises =
        FakeExerciseRepository(
            exercise("bench", EquipmentGroup.BARBELL),
            exercise("curl", EquipmentGroup.DUMBBELLS),
            exercise("press", EquipmentGroup.BARBELL),
            exercise("pull-up", EquipmentGroup.BARBELL).copy(loadType = LoadType.BODYWEIGHT_PLUS),
        )

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a new routine needs a name and an exercise`() =
        runTest(dispatcher) {
            val viewModel = viewModel(null)
            assertFalse("Nothing to lose yet", viewModel.now.isChanged)
            viewModel.rename("  Push A ")
            assertFalse(viewModel.now.canSave)
            viewModel.save()
            runCurrent()
            assertEquals(0, stored.size)

            viewModel.open(Page.Picker)
            viewModel.add(listOf("curl", "bench"))
            runCurrent()
            assertEquals(Page.Overview, viewModel.now.page)
            assertTrue(viewModel.now.isChanged)

            viewModel.save()
            runCurrent()
            val routine = stored.values.single()
            assertEquals("Push A", routine.name)
            assertEquals("In the order of the taps", listOf("curl", "bench"), routine.exercises.map { it.exerciseId })
            assertTrue(viewModel.now.isDone)
        }

    @Test
    fun `a new lift goes up in weight unless the user says otherwise`() =
        runTest(dispatcher) {
            val viewModel = viewModel(null)
            viewModel.add(listOf("curl", "pull-up"))
            runCurrent()
            assertEquals(
                listOf(Progression.ADD_WEIGHT, Progression.MANUAL),
                viewModel.now.routine.exercises
                    .map { it.targets.progression },
            )
        }

    @Test
    fun `a page that was opened alone saves and leaves by itself`() =
        runTest(dispatcher) {
            val whole = viewModel(null)
            whole.rename("Push A")
            whole.add(listOf("bench"))
            runCurrent()
            whole.save()
            runCurrent()
            val routine = stored.values.single()

            val picker = viewModel(routine.id, saved = SavedStateHandle(), onlyPage = Page.Picker)
            assertEquals(Page.Picker, picker.now.page)
            isFull = true
            picker.add(listOf("curl"))
            runCurrent()
            assertTrue(picker.now.saveFailed)
            assertEquals("The whole routine can try again", Page.Overview, picker.now.page)
            isFull = false
            picker.save()
            runCurrent()
            assertEquals(
                listOf("bench", "curl"),
                stored.values
                    .single()
                    .exercises
                    .map { it.exerciseId },
            )

            val targets = Page.ForTargets(routine.exercises.single().id)
            val left = viewModel(routine.id, saved = SavedStateHandle(), onlyPage = targets)
            left.leavePage()
            assertTrue(left.now.isDone)
        }

    @Test
    fun `exercises can be moved, changed and removed`() =
        runTest(dispatcher) {
            val viewModel = viewModel(null)
            viewModel.add(listOf("curl", "bench"))
            runCurrent()
            viewModel.move(0, 1)
            viewModel.move(0, -1)
            assertEquals(
                listOf("bench", "curl"),
                viewModel.now.routine.exercises
                    .map { it.exerciseId },
            )

            val (bench, curl) = viewModel.now.routine.exercises
            viewModel.changeTargets(bench.id, Targets(sets = 5))
            viewModel.removeExercise(curl.id)
            assertEquals(5, viewModel.now.routine.sets)
        }

    @Test
    fun `a superset stays together until one of its exercises is removed`() =
        runTest(dispatcher) {
            val viewModel = viewModel(null)
            viewModel.add(listOf("press"))
            viewModel.add(listOf("curl", "bench"), asSuperset = true)
            runCurrent()
            val order = {
                viewModel.now.routine.exercises
                    .joinToString(" ") { it.exerciseId }
            }
            viewModel.move(1, 0)
            assertEquals("curl bench press", order())
            viewModel.turnSuperset(1)
            assertEquals("bench curl press", order())
            assertEquals(
                listOf(1, 1, null),
                viewModel.now.routine.exercises
                    .map { it.supersetGroup },
            )

            viewModel.removeExercise(
                viewModel.now.routine.exercises
                    .first()
                    .id,
            )
            assertEquals(
                listOf(null, null),
                viewModel.now.routine.exercises
                    .map { it.supersetGroup },
            )
        }

    @Test
    fun `an exercise from the library goes to the end, but only once`() =
        runTest(dispatcher) {
            val first = viewModel(null, adding = "bench")
            first.rename("Push A")
            first.save()
            runCurrent()
            val id = stored.keys.single()

            val saved = SavedStateHandle()
            val second = viewModel(id, saved, adding = "curl")
            assertEquals(
                listOf("bench", "curl"),
                second.now.routine.exercises
                    .map { it.exerciseId },
            )
            assertTrue("Leaving asks first", second.now.isChanged)
            assertEquals("Not saved yet", 1, stored.getValue(id).exercises.size)

            val again = viewModel(id, saved, adding = "curl")
            assertEquals(2, again.now.routine.exercises.size)
        }

    @Test
    fun `a full phone keeps the changes on screen`() =
        runTest(dispatcher) {
            val viewModel = viewModel(null)
            viewModel.rename("Push A")
            viewModel.add(listOf("bench"))
            runCurrent()
            isFull = true
            viewModel.save()
            runCurrent()
            assertTrue(viewModel.now.saveFailed)
            assertFalse(viewModel.now.isDone)
            assertEquals("Push A", viewModel.now.routine.name)
        }

    @Test
    fun `unsaved changes survive Android closing the app`() =
        runTest(dispatcher) {
            val viewModel = viewModel(null)
            viewModel.rename("Push A")
            viewModel.add(listOf("bench"))
            runCurrent()
            viewModel.open(
                Page.ForTargets(
                    viewModel.now.routine.exercises
                        .single()
                        .id,
                ),
            )

            val restored = viewModel(null, SavedStateHandle(mapOf("state" to throughBytes(viewModel.now))))
            assertEquals(viewModel.now, restored.now)
            assertEquals("Compared with when, not by identity", Page.Overview, throughBytes(Page.Overview))
        }

    @Test
    fun `an unchanged routine closes without a question`() =
        runTest(dispatcher) {
            stored["push"] = Routine("push", "Push A", emptyList())
            val viewModel = viewModel("push")
            assertFalse(viewModel.now.isChanged)
            viewModel.rename("Push B")
            assertTrue(viewModel.now.isChanged)
            viewModel.remove()
            runCurrent()
            assertTrue(stored.isEmpty() && viewModel.now.isDone)
        }

    private fun exercise(
        id: String,
        equipment: EquipmentGroup,
    ) = Exercise(
        id = id,
        name = id,
        equipment = equipment,
        muscleGroup = MuscleGroup.ARMS,
        logType = LogType.WEIGHT_REPS,
        loadType = LoadType.EXTERNAL,
        muscles = emptyList(),
        needs = null,
        steps = emptyList(),
        tip = null,
        demoId = null,
    )

    private val RoutineViewModel.now get() = checkNotNull(state.value)

    private fun TestScope.viewModel(
        id: String?,
        saved: SavedStateHandle = SavedStateHandle(),
        adding: String? = null,
        onlyPage: Page? = null,
    ) = RoutineViewModel(id, adding, onlyPage, routines, exercises, saved).also { runCurrent() }

    @Suppress("UNCHECKED_CAST")
    private fun <T> throughBytes(value: T): T {
        val bytes = ByteArrayOutputStream().also { ObjectOutputStream(it).writeObject(value) }.toByteArray()
        return ObjectInputStream(ByteArrayInputStream(bytes)).readObject() as T
    }
}
