package io.github.sameer745288.zorlift.profile

import androidx.lifecycle.SavedStateHandle
import io.github.sameer745288.zorlift.domain.backup.BackupCounts
import io.github.sameer745288.zorlift.domain.backup.OpenedBackup
import io.github.sameer745288.zorlift.domain.backup.RestoreResult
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
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class RestoreViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val clock = Clock.fixed(Instant.parse("2026-12-27T12:00:00Z"), ZoneOffset.UTC)
    private val old = BackupCounts(workouts = 14)
    private val backup = FakeBackupRepository.Backup
    private val backups =
        FakeBackupRepository().apply {
            onPhone = old
            file = backup
        }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `cancelling before the last step changes nothing`() =
        runTest(dispatcher) {
            val viewModel = open()
            val restoring = viewModel.state.value as RestoreState.Restoring
            assertEquals(50, restoring.progress.percent)
            assertEquals(backup.counts, restoring.total)
            assertTrue(restoring.canCancel)

            assertTrue(viewModel.cancel())
            backups.trying.complete(Unit)
            backups.replacing.complete(Unit)
            runCurrent()
            assertEquals(old, backups.onPhone)
        }

    @Test
    fun `the last step cannot be cancelled`() =
        runTest(dispatcher) {
            val viewModel = open()
            backups.trying.complete(Unit)
            runCurrent()
            val restoring = viewModel.state.value as RestoreState.Restoring
            assertEquals(75, restoring.progress.percent)
            assertFalse(restoring.canCancel)
            assertFalse(viewModel.cancel())

            backups.replacing.complete(Unit)
            runCurrent()
            assertEquals(RestoreState.Restored(backup.counts), viewModel.state.value)
            assertEquals(backup.counts, backups.onPhone)
        }

    @Test
    fun `coming back to the finished screen does not restore again`() =
        runTest(dispatcher) {
            backups.trying.complete(Unit)
            backups.replacing.complete(Unit)
            val saved = SavedStateHandle()
            open(saved)
            assertEquals(RestoreState.Restored(backup.counts), open(saved).state.value)
            assertEquals(1, backups.restores)
        }

    @Test
    fun `every problem has its own words`() =
        runTest(dispatcher) {
            val files =
                mapOf(
                    OpenedBackup.NotABackup to RestoreProblem.NOT_A_BACKUP,
                    OpenedBackup.Damaged to RestoreProblem.DAMAGED,
                    OpenedBackup.TooNew to RestoreProblem.TOO_NEW,
                    OpenedBackup.CannotOpen to RestoreProblem.CANNOT_OPEN,
                )
            files.forEach { (file, problem) ->
                backups.file = file
                assertEquals(RestoreState.NotRestored(problem), open().state.value)
            }

            backups.file = backup
            backups.trying.complete(Unit)
            backups.replacing.complete(Unit)
            backups.result = RestoreResult.CouldNotSave
            assertEquals(RestoreState.NotRestored(RestoreProblem.NOT_SAVED), open().state.value)
            assertEquals(old, backups.onPhone)
        }

    private fun TestScope.open(saved: SavedStateHandle = SavedStateHandle()): RestoreViewModel {
        val viewModel = RestoreViewModel("file", backups, clock, saved)
        runCurrent()
        return viewModel
    }
}
