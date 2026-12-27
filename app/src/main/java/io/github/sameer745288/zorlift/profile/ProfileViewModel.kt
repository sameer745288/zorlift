package io.github.sameer745288.zorlift.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.backup.BackupRepository
import io.github.sameer745288.zorlift.domain.settings.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

data class ProfileState(
    /** Null when the user did not say. */
    val name: String?,
    /** Null when there has never been one. */
    val lastBackup: LocalDate?,
    val today: LocalDate,
)

@HiltViewModel
class ProfileViewModel
    @Inject
    constructor(
        settings: SettingsRepository,
        backups: BackupRepository,
        clock: Clock,
    ) : ViewModel() {
        /** Null until everything has been read. */
        val state: StateFlow<ProfileState?> =
            combine(settings.name, backups.lastBackup) { name, lastBackup ->
                ProfileState(name, lastBackup?.localDate(), today = clock.instant().localDate())
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    }
