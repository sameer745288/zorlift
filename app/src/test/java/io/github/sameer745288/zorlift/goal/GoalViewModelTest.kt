package io.github.sameer745288.zorlift.goal

import androidx.lifecycle.SavedStateHandle
import io.github.sameer745288.zorlift.domain.settings.Aim
import io.github.sameer745288.zorlift.domain.settings.Experience
import io.github.sameer745288.zorlift.domain.settings.Goal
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GoalViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val settings = FakeSettingsRepository()
    private val saved = SavedStateHandle()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `nothing is chosen for the user, and an answer is kept`() =
        runTest(dispatcher) {
            val viewModel = open()
            assertEquals(Aim(), viewModel.now.aim)
            viewModel.choose(Goal.BUILD_MUSCLE)
            viewModel.choose(Experience.UNDER_A_YEAR)
            assertEquals("Not before it is saved", Aim(), settings.aim.value)

            viewModel.save()
            runCurrent()
            assertTrue(viewModel.now.isDone)
            assertEquals(Aim(Goal.BUILD_MUSCLE, Experience.UNDER_A_YEAR), settings.aim.value)
            viewModel.leave()
            assertFalse("Coming back does not go on by itself", viewModel.now.isDone)
        }

    @Test
    fun `the choice survives Android closing the app and a full phone`() =
        runTest(dispatcher) {
            settings.aim.value = Aim(Goal.LOSE_FAT, Experience.LONGER)
            settings.canSave = false
            open().choose(Goal.STAY_ACTIVE)
            val reopened = open()
            reopened.save()
            runCurrent()
            assertTrue(reopened.now.saveFailed)
            assertFalse(reopened.now.isDone)
            assertEquals(Aim(Goal.STAY_ACTIVE, Experience.LONGER), reopened.now.aim)
        }

    private val GoalViewModel.now get() = checkNotNull(state.value)

    private fun TestScope.open() = GoalViewModel(settings, saved).also { runCurrent() }
}
