package io.github.sameer745288.zorlift.equipment

import androidx.lifecycle.SavedStateHandle
import io.github.sameer745288.zorlift.domain.settings.TrainingTime
import io.github.sameer745288.zorlift.domain.training.Equipment
import io.github.sameer745288.zorlift.domain.training.FullGym
import io.github.sameer745288.zorlift.profile.FakeSettingsRepository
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
    private val settings = FakeSettingsRepository()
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
            assertFalse(viewModel.now.canSave)
            viewModel.save(wantsPlan = true)
            runCurrent()
            assertFalse("A plan needs answers", viewModel.now.isDone)
            viewModel.save()
            runCurrent()
            assertTrue("The user goes on without a plan", viewModel.now.isDone)
            assertNull(equipment.owned.value)

            viewModel.leave()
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
    fun `the days and the time are saved without the equipment`() =
        runTest(dispatcher) {
            val viewModel = open()
            viewModel.chooseDays(3)
            assertTrue(viewModel.now.canSave)
            viewModel.chooseMinutes(45)
            viewModel.save()
            runCurrent()
            assertTrue(viewModel.now.isDone)
            assertEquals(TrainingTime(daysAWeek = 3, minutes = 45), settings.trainingTime.value)
            assertNull("The user did not say", equipment.owned.value)
        }

    @Test
    fun `a plan needs to know the equipment, the days and the time`() =
        runTest(dispatcher) {
            val viewModel = open()
            viewModel.chooseDays(3)
            viewModel.chooseMinutes(45)
            assertFalse(viewModel.now.canBuildPlan)
            viewModel.chooseNothing()
            assertTrue(viewModel.now.canBuildPlan)

            viewModel.save(wantsPlan = true)
            runCurrent()
            assertTrue(viewModel.now.isDone && viewModel.now.wantsPlan)
            viewModel.leave()
            assertFalse("The user can come back", viewModel.now.isDone)
        }

    @Test
    fun `the choices are kept when Android closes the app and when saving fails`() =
        runTest(dispatcher) {
            equipment.isFull = true
            settings.trainingTime.value = TrainingTime(minutes = 60)
            open().run {
                toggle(Equipment.BENCH)
                chooseDays(5)
            }
            val reopened = open()
            reopened.save()
            runCurrent()
            assertTrue(reopened.now.saveFailed)
            assertFalse(reopened.now.isDone)
            assertEquals(setOf(Equipment.BENCH), reopened.now.owned)
            assertEquals(TrainingTime(daysAWeek = 5, minutes = 60), reopened.now.time)
        }

    private val EquipmentViewModel.now get() = checkNotNull(state.value)

    private fun TestScope.open() = EquipmentViewModel(equipment, settings, saved).also { runCurrent() }
}
