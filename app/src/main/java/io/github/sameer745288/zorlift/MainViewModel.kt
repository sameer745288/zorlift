package io.github.sameer745288.zorlift

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.settings.LookAndFeel
import io.github.sameer745288.zorlift.domain.settings.SettingsRepository
import io.github.sameer745288.zorlift.domain.settings.Units
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class MainState(
    val units: Units,
    val lookAndFeel: LookAndFeel,
)

@HiltViewModel
class MainViewModel
    @Inject
    constructor(
        settings: SettingsRepository,
    ) : ViewModel() {
        /** Null until the settings have been read. */
        val state: StateFlow<MainState?> =
            combine(settings.units, settings.lookAndFeel, ::MainState)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    }
