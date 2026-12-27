package io.github.sameer745288.zorlift.equipment

import androidx.compose.runtime.getValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.training.Equipment
import io.github.sameer745288.zorlift.domain.training.EquipmentRepository
import io.github.sameer745288.zorlift.domain.training.FullGym
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class EquipmentState(
    /** Null when the user did not say. Empty for training without any. */
    val owned: Set<Equipment>?,
    val saveFailed: Boolean = false,
    val isDone: Boolean = false,
) {
    val hasFullGym: Boolean get() = owned.orEmpty().containsAll(FullGym)
}

@HiltViewModel
class EquipmentViewModel
    @Inject
    constructor(
        private val equipment: EquipmentRepository,
        private val saved: SavedStateHandle,
    ) : ViewModel() {
        private val mutableState = MutableStateFlow<EquipmentState?>(null)

        /** Null until it has been read. */
        val state: StateFlow<EquipmentState?> = mutableState.asStateFlow()

        init {
            viewModelScope.launch {
                val draft = saved.get<ArrayList<Equipment>>(DRAFT)?.toSet()
                mutableState.value = EquipmentState(draft ?: equipment.owned.first())
            }
        }

        fun chooseNothing() = edit { emptySet() }

        fun toggleFullGym() = edit { if (it.containsAll(FullGym)) it - FullGym else it + FullGym }

        fun toggle(item: Equipment) = edit { if (item in it) it - item else it + item }

        fun save() {
            val owned = state.value?.owned ?: return
            viewModelScope.launch {
                val isSaved = equipment.change(owned)
                mutableState.update { it?.copy(isDone = isSaved, saveFailed = !isSaved) }
            }
        }

        private fun edit(change: (Set<Equipment>) -> Set<Equipment>) {
            val old = state.value ?: return
            val owned = change(old.owned.orEmpty())
            mutableState.value = old.copy(owned = owned)
            saved[DRAFT] = ArrayList(owned)
        }

        private companion object {
            const val DRAFT = "draft"
        }
    }
