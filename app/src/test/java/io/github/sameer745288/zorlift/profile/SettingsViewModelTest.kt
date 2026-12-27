package io.github.sameer745288.zorlift.profile

import io.github.sameer745288.zorlift.di.AppVersion
import io.github.sameer745288.zorlift.domain.backup.BackupCounts
import kotlinx.coroutines.CompletableDeferred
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
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val now = Instant.parse("2026-12-27T12:00:00Z")
    private val backups = FakeBackupRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `it says saved only once the backup is there`() =
        runTest(dispatcher) {
            val viewModel = SettingsViewModel(backups, Clock.fixed(now, ZoneOffset.UTC), AppVersion("0.1.0"))
            backgroundScope.launch { viewModel.state.collect {} }
            runCurrent()
            assertNull(viewModel.state.value?.lastBackup)

            viewModel.backUp("a")
            viewModel.backUp("b")
            runCurrent()
            assertEquals(BackupProgress.Saving, viewModel.state.value?.progress)
            assertEquals("One at a time", listOf("a"), backups.destinations)

            backups.saving.complete(BackupCounts(workouts = 14, weighIns = 6))
            runCurrent()
            assertEquals(
                BackupProgress.Saved(BackupCounts(workouts = 14, weighIns = 6)),
                viewModel.state.value?.progress,
            )

            backups.saving = CompletableDeferred<BackupCounts?>().apply { complete(null) }
            viewModel.backUp("c")
            runCurrent()
            assertEquals(BackupProgress.NotSaved, viewModel.state.value?.progress)
        }
}
