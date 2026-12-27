package io.github.sameer745288.zorlift

import io.github.sameer745288.zorlift.domain.backup.BackupCounts
import io.github.sameer745288.zorlift.profile.FakeBackupRepository
import io.github.sameer745288.zorlift.profile.FakeSettingsRepository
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
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val settings = FakeSettingsRepository()
    private val backups = FakeBackupRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the welcome comes once`() =
        runTest(dispatcher) {
            assertEquals(true, isNew())
            settings.start()
            assertEquals(false, isNew())
        }

    @Test
    fun `whoever has training here already is not welcomed`() =
        runTest(dispatcher) {
            backups.onPhone = BackupCounts(routines = 1)
            assertEquals(false, isNew())
        }

    private fun TestScope.isNew(): Boolean? {
        val viewModel = MainViewModel(settings, backups)
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel.state.value?.isNew
    }
}
