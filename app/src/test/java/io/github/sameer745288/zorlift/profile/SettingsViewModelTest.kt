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

    @Test
    fun `a restore asks first when there is something to lose`() =
        runTest(dispatcher) {
            backups.file = FakeBackupRepository.Backup
            backups.onPhone = BackupCounts(routines = 1)
            val viewModel = SettingsViewModel(backups, Clock.fixed(now, ZoneOffset.UTC), AppVersion("0.1.0"))
            val restores = mutableListOf<String>()
            backgroundScope.launch { viewModel.state.collect {} }
            backgroundScope.launch { viewModel.restores.collect(restores::add) }

            viewModel.chooseBackup("a")
            runCurrent()
            val question = checkNotNull(viewModel.state.value?.replace)
            assertEquals(backups.onPhone, question.onPhone)
            assertEquals(FakeBackupRepository.Backup.counts, question.inBackup)
            viewModel.keepEverything()
            runCurrent()
            assertNull(viewModel.state.value?.replace)
            assertEquals(emptyList<String>(), restores)

            viewModel.chooseBackup("a")
            runCurrent()
            viewModel.replaceEverything()
            runCurrent()
            assertEquals(listOf("a"), restores)

            backups.onPhone = BackupCounts()
            viewModel.chooseBackup("b")
            runCurrent()
            assertEquals("Nothing to lose on a new phone", listOf("a", "b"), restores)
        }
}
