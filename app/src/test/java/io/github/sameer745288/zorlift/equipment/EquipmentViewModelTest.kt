package io.github.sameer745288.zorlift.equipment

import androidx.lifecycle.SavedStateHandle
import io.github.sameer745288.zorlift.domain.training.Equipment
import io.github.sameer745288.zorlift.domain.training.FullGym
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
class EquipmentViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val equipment = FakeEquipmentRepository()
    private val saved = SavedStateHandle()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `nothing is saved before the user says something`() =
        runTest(dispatcher) {
            val viewModel = open()
            assertNull(viewModel.now.owned)
            viewModel.save()
            runCurrent()
            assertFalse(viewModel.now.isDone)
            assertNull(equipment.owned.value)

            viewModel.chooseNothing()
            viewModel.save()
            runCurrent()
            assertTrue(viewModel.now.isDone)
            assertEquals(emptySet<Equipment>(), equipment.owned.value)
        }

    @Test
    fun `the shortcuts agree with the single choices`() =
        runTest(dispatcher) {
            val viewModel = open()
            viewModel.toggle(Equipment.OTHER)
            viewModel.toggleFullGym()
            assertTrue(viewModel.now.hasFullGym)
            viewModel.toggle(Equipment.CABLE)
            assertFalse(viewModel.now.hasFullGym)
            viewModel.toggleFullGym()
            assertEquals(FullGym + Equipment.OTHER, viewModel.now.owned)
            viewModel.toggleFullGym()
            assertEquals("Only the gym goes", setOf(Equipment.OTHER), viewModel.now.owned)
            viewModel.chooseNothing()
            assertEquals(emptySet<Equipment>(), viewModel.now.owned)
        }

    @Test
    fun `the choices are kept when Android closes the app and when saving fails`() =
        runTest(dispatcher) {
            equipment.isFull = true
            open().toggle(Equipment.BENCH)
            val reopened = open()
            reopened.save()
            runCurrent()
            assertTrue(reopened.now.saveFailed)
            assertFalse(reopened.now.isDone)
            assertEquals(setOf(Equipment.BENCH), reopened.now.owned)
        }

    private val EquipmentViewModel.now get() = checkNotNull(state.value)

    private fun TestScope.open() = EquipmentViewModel(equipment, saved).also { runCurrent() }
}
