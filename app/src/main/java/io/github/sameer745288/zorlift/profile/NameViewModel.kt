package io.github.sameer745288.zorlift.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.settings.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class NameState(
    /** As it was when the screen opened. Empty when there was none. */
    val saved: String,
    val saveFailed: Boolean = false,
    val isDone: Boolean = false,
)

@HiltViewModel
class NameViewModel
    @Inject
    constructor(
        private val settings: SettingsRepository,
    ) : ViewModel() {
        private val mutableState = MutableStateFlow<NameState?>(null)

        /** Null until the name has been read. */
        val state: StateFlow<NameState?> = mutableState.asStateFlow()

        init {
            viewModelScope.launch { mutableState.value = NameState(settings.name.first().orEmpty()) }
        }

        fun save(name: String) {
            viewModelScope.launch {
                val isSaved = settings.changeName(name)
                mutableState.update { it?.copy(isDone = isSaved, saveFailed = !isSaved) }
            }
        }
    }
