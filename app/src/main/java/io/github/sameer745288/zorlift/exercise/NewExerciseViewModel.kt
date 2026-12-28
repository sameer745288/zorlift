package io.github.sameer745288.zorlift.exercise

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.training.EquipmentGroup
import io.github.sameer745288.zorlift.domain.training.ExerciseRepository
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.MuscleGroup
import io.github.sameer745288.zorlift.domain.training.NewExercise
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.Serializable
import javax.inject.Inject

/** It survives Android closing the app. */
data class NewExerciseState(
    val name: String = "",
    val muscle: MuscleGroup? = null,
    val equipment: EquipmentGroup? = null,
    val logType: LogType? = null,
    /** Worth a warning, but allowed. */
    val isNameTaken: Boolean = false,
    val saveFailed: Boolean = false,
    val isDone: Boolean = false,
) : Serializable {
    /** Null while something is missing. */
    val exercise: NewExercise?
        get() {
            if (name.isBlank()) return null
            return NewExercise(name.trim(), muscle ?: return null, equipment ?: return null, logType ?: return null)
        }
}

@HiltViewModel
class NewExerciseViewModel
    @Inject
    constructor(
        private val exercises: ExerciseRepository,
        private val saved: SavedStateHandle,
    ) : ViewModel() {
        private val draft = saved.getStateFlow(DRAFT, NewExerciseState())
        private val takenNames = MutableStateFlow(emptySet<String>())
        private var isSaving = false

        val state: StateFlow<NewExerciseState> =
            combine(draft, takenNames) { draft, taken -> draft.copy(isNameTaken = draft.name.comparable() in taken) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), draft.value)

        init {
            // Read once, so that the new exercise does not count as a double of itself.
            viewModelScope.launch {
                exercises.all.catch { emit(emptyList()) }.first().let { all ->
                    takenNames.value = all.map { it.name.comparable() }.toSet()
                }
            }
        }

        fun rename(name: String) = edit { it.copy(name = name) }

        fun choose(muscle: MuscleGroup) = edit { it.copy(muscle = muscle) }

        fun choose(equipment: EquipmentGroup) = edit { it.copy(equipment = equipment) }

        fun choose(logType: LogType) = edit { it.copy(logType = logType) }

        fun save() {
            val exercise = draft.value.exercise ?: return
            if (isSaving || draft.value.isDone) return
            isSaving = true
            viewModelScope.launch {
                val isSaved = exercises.create(exercise)
                edit { it.copy(isDone = isSaved, saveFailed = !isSaved) }
                isSaving = false
            }
        }

        private fun edit(change: (NewExerciseState) -> NewExerciseState) {
            saved[DRAFT] = change(draft.value)
        }

        private fun String.comparable() = trim().lowercase()

        private companion object {
            const val DRAFT = "draft"
        }
    }
