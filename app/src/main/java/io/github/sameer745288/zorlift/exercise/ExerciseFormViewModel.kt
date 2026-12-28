package io.github.sameer745288.zorlift.exercise

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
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

/** It survives Android closing the app. */
data class ExerciseFormState(
    val name: String = "",
    val muscle: MuscleGroup? = null,
    val equipment: EquipmentGroup? = null,
    val logType: LogType? = null,
    /** They would mean nothing if something else was logged from now on. */
    val hasSets: Boolean = false,
    /** Worth a warning, but allowed. */
    val isNameTaken: Boolean = false,
    val saveFailed: Boolean = false,
    /** Saved, or there is nothing to change. */
    val isDone: Boolean = false,
    val isRemoved: Boolean = false,
) : Serializable {
    /** Null while something is missing. */
    val exercise: NewExercise?
        get() {
            if (name.isBlank()) return null
            return NewExercise(name.trim(), muscle ?: return null, equipment ?: return null, logType ?: return null)
        }
}

@HiltViewModel(assistedFactory = ExerciseFormViewModel.Factory::class)
class ExerciseFormViewModel
    @AssistedInject
    constructor(
        /** Null makes a new one. */
        @Assisted private val exerciseId: String?,
        private val exercises: ExerciseRepository,
        private val saved: SavedStateHandle,
    ) : ViewModel() {
        private val draft = saved.getStateFlow<ExerciseFormState?>(DRAFT, null)
        private val takenNames = MutableStateFlow(emptySet<String>())
        private var isSaving = false

        /** Null until the exercise has been read. */
        val state: StateFlow<ExerciseFormState?> =
            combine(draft, takenNames) { draft, taken -> draft?.copy(isNameTaken = draft.name.comparable() in taken) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), draft.value)

        init {
            if (draft.value == null) viewModelScope.launch { saved[DRAFT] = read() }
            // Read once, so that a new exercise does not count as a double of itself.
            viewModelScope.launch {
                exercises.all.catch { emit(emptyList()) }.first().let { all ->
                    takenNames.value = all.filter { it.id != exerciseId }.map { it.name.comparable() }.toSet()
                }
            }
        }

        private suspend fun read(): ExerciseFormState {
            if (exerciseId == null) return ExerciseFormState()
            val exercise = exercises.byId(exerciseId).first() ?: return ExerciseFormState(isDone = true)
            return ExerciseFormState(
                name = exercise.name,
                muscle = exercise.muscleGroup,
                equipment = exercise.equipment,
                logType = exercise.logType,
                hasSets = exercises.hasSets(exerciseId),
            )
        }

        fun rename(name: String) = edit { it.copy(name = name) }

        fun choose(muscle: MuscleGroup) = edit { it.copy(muscle = muscle) }

        fun choose(equipment: EquipmentGroup) = edit { it.copy(equipment = equipment) }

        fun choose(logType: LogType) = edit { if (it.hasSets) it else it.copy(logType = logType) }

        fun save() {
            val exercise = draft.value?.exercise ?: return
            write {
                val isSaved =
                    if (exerciseId == null) exercises.create(exercise) else exercises.change(exerciseId, exercise)
                edit { it.copy(isDone = isSaved, saveFailed = !isSaved) }
            }
        }

        fun remove() {
            if (exerciseId == null) return
            write {
                val isRemoved = exercises.remove(exerciseId)
                edit { it.copy(isRemoved = isRemoved, saveFailed = !isRemoved) }
            }
        }

        /** A second tap does nothing. */
        private fun write(change: suspend () -> Unit) {
            val isOver = draft.value?.run { isDone || isRemoved } ?: true
            if (isSaving || isOver) return
            isSaving = true
            viewModelScope.launch {
                change()
                isSaving = false
            }
        }

        private fun edit(change: (ExerciseFormState) -> ExerciseFormState) {
            draft.value?.let { saved[DRAFT] = change(it) }
        }

        private fun String.comparable() = trim().lowercase()

        @AssistedFactory
        interface Factory {
            fun create(exerciseId: String?): ExerciseFormViewModel
        }

        private companion object {
            const val DRAFT = "draft"
        }
    }
