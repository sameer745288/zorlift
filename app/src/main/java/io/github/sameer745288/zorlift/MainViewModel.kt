package io.github.sameer745288.zorlift

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.backup.BackupRepository
import io.github.sameer745288.zorlift.domain.settings.LookAndFeel
import io.github.sameer745288.zorlift.domain.settings.SettingsRepository
import io.github.sameer745288.zorlift.domain.settings.Units
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class MainState(
    val units: Units,
    val lookAndFeel: LookAndFeel,
    /** Nothing has happened here yet, so the app starts with a welcome. */
    val isNew: Boolean,
)

@HiltViewModel
class MainViewModel
    @Inject
    constructor(
        settings: SettingsRepository,
        backups: BackupRepository,
    ) : ViewModel() {
        /** Whoever has training here already, from an earlier version or a backup, needs no welcome. */
        private val isNew = settings.hasStarted.map { hasStarted -> !hasStarted && backups.counts().isEmpty }

        /** Null until the settings have been read. */
        val state: StateFlow<MainState?> =
            combine(settings.units, settings.lookAndFeel, isNew, ::MainState)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    }
