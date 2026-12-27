package io.github.sameer745288.zorlift.profile

import io.github.sameer745288.zorlift.domain.settings.Units
import io.github.sameer745288.zorlift.domain.settings.WeightUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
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
class UnitsViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `shows a unit as chosen only after it is saved`() =
        runTest(dispatcher) {
            val settings = FakeSettingsRepository()
            val viewModel = UnitsViewModel(settings)
            backgroundScope.launch { viewModel.state.collect {} }
            val pounds = Units(weights = WeightUnit.POUNDS)

            settings.canSave = false
            viewModel.change(pounds)
            runCurrent()
            assertEquals(UnitsState(Units(), saveFailed = true), viewModel.state.value)

            settings.canSave = true
            viewModel.change(pounds)
            runCurrent()
            assertEquals(UnitsState(pounds), viewModel.state.value)
        }
}
