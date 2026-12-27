package io.github.sameer745288.zorlift.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.settings.SettingsRepository
import io.github.sameer745288.zorlift.domain.settings.Units
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class UnitsState(
    val units: Units,
    val saveFailed: Boolean = false,
)

@HiltViewModel
class UnitsViewModel
    @Inject
    constructor(
        private val settings: SettingsRepository,
    ) : ViewModel() {
        private val saveFailed = MutableStateFlow(false)

        /** Null until the units have been read. */
        val state: StateFlow<UnitsState?> =
            combine(settings.units, saveFailed, ::UnitsState)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        fun change(units: Units) {
            viewModelScope.launch { saveFailed.value = !settings.changeUnits(units) }
        }
    }
