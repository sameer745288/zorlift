package io.github.sameer745288.zorlift.equipment

import androidx.compose.runtime.getValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.settings.SettingsRepository
import io.github.sameer745288.zorlift.domain.settings.TrainingTime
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
    val time: TrainingTime = TrainingTime(),
    val saveFailed: Boolean = false,
    /** Saved, so the next screen can open. */
    val isDone: Boolean = false,
    /** Whether that is the one with the plan. */
    val wantsPlan: Boolean = false,
) {
    val hasFullGym: Boolean get() = owned.orEmpty().containsAll(FullGym)

    /** False while the user has not said anything. */
    val canSave: Boolean get() = owned != null || time != TrainingTime()

    val canBuildPlan: Boolean get() = owned != null && time.daysAWeek != null && time.minutes != null
}

@HiltViewModel
class EquipmentViewModel
    @Inject
    constructor(
        private val equipment: EquipmentRepository,
        private val settings: SettingsRepository,
        private val saved: SavedStateHandle,
    ) : ViewModel() {
        private val mutableState = MutableStateFlow<EquipmentState?>(null)

        /** Null until it has been read. */
        val state: StateFlow<EquipmentState?> = mutableState.asStateFlow()

        init {
            viewModelScope.launch {
                val draft = saved.get<ArrayList<Equipment>>(DRAFT)?.toSet()
                val time = saved[TIME] ?: settings.trainingTime.first()
                mutableState.value = EquipmentState(draft ?: equipment.owned.first(), time)
            }
        }

        fun chooseNothing() = edit { emptySet() }

        fun toggleFullGym() = edit { if (it.containsAll(FullGym)) it - FullGym else it + FullGym }

        fun toggle(item: Equipment) = edit { if (item in it) it - item else it + item }

        fun chooseDays(days: Int) = change { it.copy(daysAWeek = days) }

        fun chooseMinutes(minutes: Int) = change { it.copy(minutes = minutes) }

        fun save(wantsPlan: Boolean = false) {
            val now = state.value ?: return
            if (wantsPlan && !now.canBuildPlan) return
            viewModelScope.launch {
                val isSaved =
                    (now.owned == null || equipment.change(now.owned)) && settings.changeTrainingTime(now.time)
                mutableState.update { it?.copy(isDone = isSaved, wantsPlan = wantsPlan, saveFailed = !isSaved) }
            }
        }

        /** The user can come back to this screen from the next one. */
        fun leave() = mutableState.update { it?.copy(isDone = false) }

        private fun change(change: (TrainingTime) -> TrainingTime) {
            val old = state.value ?: return
            val time = change(old.time)
            mutableState.value = old.copy(time = time)
            saved[TIME] = time
        }

        private fun edit(change: (Set<Equipment>) -> Set<Equipment>) {
            val old = state.value ?: return
            val owned = change(old.owned.orEmpty())
            mutableState.value = old.copy(owned = owned)
            saved[DRAFT] = ArrayList(owned)
        }

        private companion object {
            const val DRAFT = "draft"
            const val TIME = "time"
        }
    }
