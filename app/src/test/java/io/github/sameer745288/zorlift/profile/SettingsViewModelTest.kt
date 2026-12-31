package io.github.sameer745288.zorlift.profile

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.body.FakeBodyRepository
import io.github.sameer745288.zorlift.di.AppVersion
import io.github.sameer745288.zorlift.domain.backup.BackupCounts
import io.github.sameer745288.zorlift.domain.settings.Look
import io.github.sameer745288.zorlift.domain.settings.LookAndFeel
import kotlinx.coroutines.CompletableDeferred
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class SettingsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val now = Instant.parse("2026-12-27T12:00:00Z")
    private val backups = FakeBackupRepository()
    private val exports = FakeExportRepository()
    private val settings = FakeSettingsRepository()
    private val spreadsheets =
        Spreadsheets(
            ApplicationProvider.getApplicationContext<Context>(),
            exports,
            FakeBodyRepository(),
            settings,
            dispatcher,
        )

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `it says saved only once the backup is there`() =
        runTest(dispatcher) {
            val viewModel = open()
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
            val viewModel = open()
            val restores = mutableListOf<String>()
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

    @Test
    fun `deleting takes two questions`() =
        runTest(dispatcher) {
            backups.onPhone = BackupCounts(workouts = 14)
            val viewModel = open()
            var isDeleted = false
            backgroundScope.launch { viewModel.deleted.collect { isDeleted = true } }

            viewModel.askToDelete()
            runCurrent()
            assertEquals(Delete(BackupCounts(workouts = 14)), viewModel.state.value?.delete)
            viewModel.deleteEverything()
            runCurrent()
            assertEquals(
                "Not after one question",
                false,
                viewModel.state.value
                    ?.delete
                    ?.isDeleting,
            )

            viewModel.goOnDeleting()
            viewModel.deleteEverything()
            viewModel.keepEverything()
            runCurrent()
            assertEquals(
                "Too late to stop",
                true,
                viewModel.state.value
                    ?.delete
                    ?.isDeleting,
            )

            backups.deleting.complete(false)
            runCurrent()
            assertEquals(
                true,
                viewModel.state.value
                    ?.delete
                    ?.hasFailed,
            )
            assertFalse(isDeleted)

            backups.deleting = CompletableDeferred(true)
            viewModel.deleteEverything()
            runCurrent()
            assertTrue(isDeleted)
            assertNull(viewModel.state.value?.delete)
        }

    @Test
    fun `a backup leads to the last question, but only when it is there`() =
        runTest(dispatcher) {
            val viewModel = open()
            viewModel.askToDelete()
            runCurrent()
            backups.saving.complete(null)
            viewModel.backUp("a")
            runCurrent()
            assertEquals(
                false,
                viewModel.state.value
                    ?.delete
                    ?.isLastQuestion,
            )

            backups.saving = CompletableDeferred(BackupCounts(workouts = 14))
            viewModel.backUp("b")
            runCurrent()
            assertEquals(
                true,
                viewModel.state.value
                    ?.delete
                    ?.isLastQuestion,
            )
            viewModel.keepEverything()
            runCurrent()
            assertNull(viewModel.state.value?.delete)
        }

    @Test
    fun `a look that was not saved is not shown as chosen`() =
        runTest(dispatcher) {
            val viewModel = open()
            viewModel.change(LookAndFeel(Look.DARK))
            runCurrent()
            assertEquals(
                Look.DARK,
                viewModel.state.value
                    ?.lookAndFeel
                    ?.look,
            )

            settings.canSave = false
            viewModel.change(LookAndFeel(Look.LIGHT))
            runCurrent()
            assertEquals(
                Look.DARK,
                viewModel.state.value
                    ?.lookAndFeel
                    ?.look,
            )
            assertEquals(true, viewModel.state.value?.lookNotSaved)
        }

    @Test
    fun `an export says what is in the file, or that there is none`() =
        runTest(dispatcher) {
            val viewModel = open()
            assertEquals("Zorlift workouts 2026-12-27.csv", viewModel.fileName(Spreadsheet.WORKOUTS))
            viewModel.export(Spreadsheet.BODY, "a")
            runCurrent()
            assertEquals(ExportProgress.Saved(Spreadsheet.BODY, lines = 0), viewModel.state.value?.export)

            exports.isFull = true
            viewModel.export(Spreadsheet.WORKOUTS, "b")
            runCurrent()
            assertEquals(ExportProgress.NotSaved, viewModel.state.value?.export)
        }

    private fun TestScope.open(): SettingsViewModel {
        val viewModel =
            SettingsViewModel(backups, spreadsheets, settings, Clock.fixed(now, ZoneOffset.UTC), AppVersion("0.1.0"))
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }
}
