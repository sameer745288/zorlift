package io.github.sameer745288.zorlift.goal

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.settings.Aim
import io.github.sameer745288.zorlift.domain.settings.Experience
import io.github.sameer745288.zorlift.domain.settings.Goal
import io.github.sameer745288.zorlift.domain.settings.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GoalState(
    val aim: Aim,
    val saveFailed: Boolean = false,
    val isDone: Boolean = false,
)

@HiltViewModel
class GoalViewModel
    @Inject
    constructor(
        private val settings: SettingsRepository,
        private val saved: SavedStateHandle,
    ) : ViewModel() {
        private val mutableState = MutableStateFlow<GoalState?>(null)

        /** Null until it has been read. */
        val state: StateFlow<GoalState?> = mutableState.asStateFlow()

        init {
            viewModelScope.launch { mutableState.value = GoalState(saved[DRAFT] ?: settings.aim.first()) }
        }

        fun choose(goal: Goal) = edit { it.copy(goal = goal) }

        fun choose(experience: Experience) = edit { it.copy(experience = experience) }

        fun save() {
            val aim = state.value?.aim ?: return
            viewModelScope.launch {
                val isSaved = settings.changeAim(aim)
                mutableState.update { it?.copy(isDone = isSaved, saveFailed = !isSaved) }
            }
        }

        /** The user can come back to this screen from the next one. */
        fun leave() = mutableState.update { it?.copy(isDone = false) }

        private fun edit(change: (Aim) -> Aim) {
            val old = state.value ?: return
            val aim = change(old.aim)
            mutableState.value = old.copy(aim = aim)
            saved[DRAFT] = aim
        }

        private companion object {
            const val DRAFT = "draft"
        }
    }
