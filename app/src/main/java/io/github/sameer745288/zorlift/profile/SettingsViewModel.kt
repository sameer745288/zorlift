package io.github.sameer745288.zorlift.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.di.AppVersion
import io.github.sameer745288.zorlift.domain.backup.BackupCounts
import io.github.sameer745288.zorlift.domain.backup.BackupRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Clock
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

        /** Null until the last backup has been read. */
        val state: StateFlow<SettingsState?> =
            combine(backups.lastBackup, progress) { last, progress ->
                val zone = ZoneId.systemDefault()
                SettingsState(
                    lastBackup = last?.atZone(zone)?.toLocalDate(),
                    today = today(),
                    progress = progress,
                    version = version.name,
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

        private fun today() = clock.instant().atZone(ZoneId.systemDefault()).toLocalDate()
    }
