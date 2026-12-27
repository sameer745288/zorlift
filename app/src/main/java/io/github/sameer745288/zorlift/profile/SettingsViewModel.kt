package io.github.sameer745288.zorlift.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.di.AppVersion
import io.github.sameer745288.zorlift.domain.backup.BackupCounts
import io.github.sameer745288.zorlift.domain.backup.BackupRepository
import io.github.sameer745288.zorlift.domain.backup.OpenedBackup
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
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

data class SettingsState(
    /** Null when there has never been one. */
    val lastBackup: LocalDate?,
    val today: LocalDate,
    val progress: BackupProgress,
    val version: String,
    /** Set while the user is asked whether a backup may replace what is here. */
    val replace: Replace?,
)

data class Replace(
    /** The backup file. */
    val source: String,
    val createdAt: LocalDate,
    val inBackup: BackupCounts,
    val onPhone: BackupCounts,
)

@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val backups: BackupRepository,
        private val clock: Clock,
        version: AppVersion,
    ) : ViewModel() {
        private val progress = MutableStateFlow<BackupProgress>(BackupProgress.None)
        private val replace = MutableStateFlow<Replace?>(null)
        private val restoreChannel = Channel<String>(Channel.BUFFERED)
        private var isOpening = false

        /** Files to restore now. There is nothing left to ask. */
        val restores: Flow<String> = restoreChannel.receiveAsFlow()

        /** Null until the last backup has been read. */
        val state: StateFlow<SettingsState?> =
            combine(backups.lastBackup, progress, replace) { last, progress, replace ->
                SettingsState(
                    lastBackup = last?.localDate(),
                    today = today(),
                    progress = progress,
                    version = version.name,
                    replace = replace,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        /** A name that sorts by date and says what it is. The user can change it. */
        fun fileName() = "Zorlift ${today()}.zorlift"

        fun backUp(destination: String) {
            if (progress.value == BackupProgress.Saving) return
            progress.value = BackupProgress.Saving
            viewModelScope.launch {
                // Leaving the screen must not leave half a file behind.
                val saved = withContext(NonCancellable) { backups.save(destination) }
                progress.value = saved?.let(BackupProgress::Saved) ?: BackupProgress.NotSaved
            }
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
            replace.value = null
        }

        private fun today() = clock.instant().localDate()
    }

internal fun Instant.localDate(): LocalDate = atZone(ZoneId.systemDefault()).toLocalDate()
