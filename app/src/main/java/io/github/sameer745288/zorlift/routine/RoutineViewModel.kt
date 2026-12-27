package io.github.sameer745288.zorlift.routine

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.training.EquipmentGroup
import io.github.sameer745288.zorlift.domain.training.ExerciseRepository
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.RoutineExercise
import io.github.sameer745288.zorlift.domain.training.RoutineRepository
import io.github.sameer745288.zorlift.domain.training.Targets
import io.github.sameer745288.zorlift.domain.training.moved
import io.github.sameer745288.zorlift.domain.training.usesWeight
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.Serializable
import java.util.UUID

/** Everything about a routine that is being edited. It survives Android closing the app. */
data class RoutineEditorState(
    val routine: Routine,
    /** As it is in the database. Null for a new routine. */
    val saved: Routine?,
    val page: Page = Page.Overview,
    val saveFailed: Boolean = false,
    /** Saved, removed or given up, so the screen can close. */
    val isDone: Boolean = false,
) : Serializable {
    val isChanged: Boolean get() = routine != (saved ?: Routine(routine.id, name = "", exercises = emptyList()))
    val canSave: Boolean get() = routine.name.isNotBlank() && routine.exercises.isNotEmpty()

    sealed interface Page : Serializable {
        data object Overview : Page {
            private fun readResolve(): Any = Overview
        }

        data object Picker : Page {
            private fun readResolve(): Any = Picker
        }

        data class ForTargets(
            /** The place in the routine, see [RoutineExercise.id]. */
            val id: String,
        ) : Page
    }
}

@HiltViewModel(assistedFactory = RoutineViewModel.Factory::class)
class RoutineViewModel
    @AssistedInject
    constructor(
        /** Null makes a new routine. */
        @Assisted routineId: String?,
        private val routines: RoutineRepository,
        private val exercises: ExerciseRepository,
        private val savedState: SavedStateHandle,
    ) : ViewModel() {
        private var isSaving = false

        /** Null until the routine has been read. */
        val state: StateFlow<RoutineEditorState?> = savedState.getStateFlow(STATE, null)

        init {
            if (state.value == null) {
                viewModelScope.launch {
                    val saved = routineId?.let { routines.byId(it) }
                    val routine = saved ?: Routine(id = newId(), name = "", exercises = emptyList())
                    savedState[STATE] = RoutineEditorState(routine, saved)
                }
            }
        }

        fun rename(name: String) = edit { it.copy(name = name.take(MAX_NAME)) }

        fun move(
            from: Int,
            to: Int,
        ) = edit { if (to in it.exercises.indices) it.copy(exercises = it.exercises.moved(from, to)) else it }

        fun removeExercise(id: String) =
            edit { routine -> routine.copy(exercises = routine.exercises.filterNot { it.id == id }) }

        fun changeTargets(
            id: String,
            targets: Targets,
        ) = edit { routine ->
            routine.copy(exercises = routine.exercises.map { if (it.id == id) it.copy(targets = targets) else it })
        }

        fun open(page: RoutineEditorState.Page) = update { it.copy(page = page) }

        /** Adds the exercises at the end, in the order they were chosen. */
        fun add(exerciseIds: List<String>) {
            viewModelScope.launch {
                val all = exercises.all.first().associateBy { it.id }
                val new =
                    exerciseIds.mapNotNull(all::get).map {
                        RoutineExercise(
                            id = newId(),
                            exerciseId = it.id,
                            name = it.name,
                            logType = it.logType,
                            usesBarbell = it.equipment == EquipmentGroup.BARBELL,
                            usesWeight = usesWeight(it.logType, it.loadType),
                        )
                    }
                edit { it.copy(exercises = it.exercises + new) }
                open(RoutineEditorState.Page.Overview)
            }
        }

        fun save() {
            val current = state.value ?: return
            if (isSaving || !current.canSave) return
            isSaving = true
            viewModelScope.launch {
                val isSaved = routines.save(current.routine.copy(name = current.routine.name.trim()))
                update { it.copy(isDone = isSaved, saveFailed = !isSaved) }
                isSaving = false
            }
        }

        fun remove() {
            val id = state.value?.saved?.id ?: return
            viewModelScope.launch {
                routines.remove(id)
                update { it.copy(isDone = true) }
            }
        }

        private fun edit(change: (Routine) -> Routine) = update { it.copy(routine = change(it.routine)) }

        private fun update(change: (RoutineEditorState) -> RoutineEditorState) {
            state.value?.let { savedState[STATE] = change(it) }
        }

        private fun newId() = UUID.randomUUID().toString()

        @AssistedFactory
        interface Factory {
            fun create(routineId: String?): RoutineViewModel
        }

        private companion object {
            const val STATE = "state"
            const val MAX_NAME = 40
        }
    }
