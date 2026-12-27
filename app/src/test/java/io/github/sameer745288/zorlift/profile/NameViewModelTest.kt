package io.github.sameer745288.zorlift.profile

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NameViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `closes only after the name is saved`() =
        runTest(dispatcher) {
            val settings = FakeSettingsRepository("Asha")
            val viewModel = NameViewModel(settings)
            runCurrent()
            assertEquals(NameState("Asha"), viewModel.state.value)

            settings.canSave = false
            viewModel.save("Ravi")
            runCurrent()
            assertEquals(NameState("Asha", saveFailed = true), viewModel.state.value)

            settings.canSave = true
            viewModel.save("Ravi")
            runCurrent()
            assertEquals(NameState("Asha", isDone = true), viewModel.state.value)
            assertEquals("Ravi", settings.name.value)
        }
}
