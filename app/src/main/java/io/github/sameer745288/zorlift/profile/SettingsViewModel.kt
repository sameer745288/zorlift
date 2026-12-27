package io.github.sameer745288.zorlift.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.di.AppVersion
import io.github.sameer745288.zorlift.domain.backup.BackupCounts
import io.github.sameer745288.zorlift.domain.backup.BackupRepository
import io.github.sameer745288.zorlift.domain.backup.OpenedBackup
import io.github.sameer745288.zorlift.domain.settings.LookAndFeel
import io.github.sameer745288.zorlift.domain.settings.SettingsRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

sealed interface BackupProgress {
    data object None : BackupProgress

    data object Saving : BackupProgress

    data class Saved(
        val backup: BackupCounts,
    ) : BackupProgress

    data object NotSaved : BackupProgress
}

sealed interface ExportProgress {
    data object None : ExportProgress

    data object Saving : ExportProgress

    data class Saved(
        val sheet: Spreadsheet,
        val lines: Int,
    ) : ExportProgress

    data object NotSaved : ExportProgress
}

data class SettingsState(
    /** Null when there has never been one. */
    val lastBackup: LocalDate?,
    val today: LocalDate,
    val progress: BackupProgress,
    val version: String,
    /** Set while the user is asked whether a backup may replace what is here. */
    val replace: Replace?,
    /** Set while the user is asked whether everything may go. */
    val delete: Delete? = null,
    val export: ExportProgress = ExportProgress.None,
    val lookAndFeel: LookAndFeel = LookAndFeel(),
    val lookNotSaved: Boolean = false,
)

data class Replace(
    /** The backup file. */
    val source: String,
    val createdAt: LocalDate,
    val inBackup: BackupCounts,
    val onPhone: BackupCounts,
)

data class Delete(
    val onPhone: BackupCounts,
    /** The second question. */
    val isLastQuestion: Boolean = false,
    val isDeleting: Boolean = false,
    val hasFailed: Boolean = false,
)

@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val backups: BackupRepository,
        private val spreadsheets: Spreadsheets,
        private val settings: SettingsRepository,
        private val clock: Clock,
        version: AppVersion,
    ) : ViewModel() {
        private val progress = MutableStateFlow<BackupProgress>(BackupProgress.None)
        private val replace = MutableStateFlow<Replace?>(null)
        private val delete = MutableStateFlow<Delete?>(null)
        private val export = MutableStateFlow<ExportProgress>(ExportProgress.None)
        private val lookNotSaved = MutableStateFlow(false)
        private val deletedChannel = Channel<Unit>(Channel.BUFFERED)
        private val restoreChannel = Channel<String>(Channel.BUFFERED)
        private var isOpening = false

        /** Files to restore now. There is nothing left to ask. */
        val restores: Flow<String> = restoreChannel.receiveAsFlow()

        /** Everything is gone. */
        val deleted: Flow<Unit> = deletedChannel.receiveAsFlow()

        /** Null until the last backup has been read. */
        val state: StateFlow<SettingsState?> =
            combine(backups.lastBackup, progress, replace, delete, export) { last, progress, replace, delete, export ->
                SettingsState(
                    lastBackup = last?.localDate(),
                    today = today(),
                    progress = progress,
                    version = version.name,
                    replace = replace,
                    delete = delete,
                    export = export,
                )
            }.combine(settings.lookAndFeel) { state, lookAndFeel -> state.copy(lookAndFeel = lookAndFeel) }
                .combine(lookNotSaved) { state, notSaved -> state.copy(lookNotSaved = notSaved) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        fun change(lookAndFeel: LookAndFeel) {
            viewModelScope.launch { lookNotSaved.value = !settings.changeLookAndFeel(lookAndFeel) }
        }

        /** A name that sorts by date and says what it is. The user can change it. */
        fun fileName() = "Zorlift ${today()}.zorlift"

        fun backUp(destination: String) {
            if (progress.value == BackupProgress.Saving) return
            progress.value = BackupProgress.Saving
            viewModelScope.launch {
                // Leaving the screen must not leave half a file behind.
                val saved = withContext(NonCancellable) { backups.save(destination) }
                progress.value = saved?.let(BackupProgress::Saved) ?: BackupProgress.NotSaved
                if (saved != null) goOnDeleting()
            }
        }

        fun fileName(sheet: Spreadsheet) =
            when (sheet) {
                Spreadsheet.WORKOUTS -> "Zorlift workouts ${today()}.csv"
                Spreadsheet.BODY -> "Zorlift body ${today()}.csv"
            }

        fun export(
            sheet: Spreadsheet,
            destination: String,
        ) {
            if (export.value == ExportProgress.Saving) return
            export.value = ExportProgress.Saving
            viewModelScope.launch {
                val lines = withContext(NonCancellable) { spreadsheets.save(sheet, destination) }
                export.value = lines?.let { ExportProgress.Saved(sheet, it) } ?: ExportProgress.NotSaved
            }
        }

        fun noPlaceToExport() {
            export.value = ExportProgress.NotSaved
        }

        /** This phone has nothing to pick a place with. */
        fun noPlaceToSave() {
            progress.value = BackupProgress.NotSaved
        }

        /** Asks first, unless there is nothing to lose. A file that is no good explains itself on the next screen. */
        fun chooseBackup(source: String) {
            if (isOpening) return
            isOpening = true
            viewModelScope.launch {
                val backup = backups.open(source)
                val onPhone = backups.counts()
                if (backup is OpenedBackup.Ready && !onPhone.isEmpty) {
                    progress.value = BackupProgress.None
                    replace.value = Replace(source, backup.createdAt.localDate(), backup.counts, onPhone)
                } else {
                    restoreChannel.send(source)
                }
                isOpening = false
            }
        }

        fun replaceEverything() {
            if (progress.value == BackupProgress.Saving) return
            val source = replace.value?.source ?: return
            replace.value = null
            restoreChannel.trySend(source)
        }

        fun keepEverything() {
            if (delete.value?.isDeleting == true) return
            replace.value = null
            delete.value = null
        }

        fun askToDelete() {
            if (progress.value == BackupProgress.Saving) return
            viewModelScope.launch {
                val onPhone = backups.counts()
                progress.value = BackupProgress.None
                delete.value = Delete(onPhone)
            }
        }

        fun goOnDeleting() = delete.update { it?.copy(isLastQuestion = true) }

        fun deleteEverything() {
            val asked = delete.value ?: return
            if (!asked.isLastQuestion || asked.isDeleting) return
            delete.value = asked.copy(isDeleting = true, hasFailed = false)
            viewModelScope.launch {
                if (backups.deleteEverything()) {
                    delete.value = null
                    progress.value = BackupProgress.None
                    deletedChannel.send(Unit)
                } else {
                    delete.value = asked.copy(hasFailed = true)
                }
            }
        }

        private fun today() = clock.instant().localDate()
    }

internal fun Instant.localDate(): LocalDate = atZone(ZoneId.systemDefault()).toLocalDate()
