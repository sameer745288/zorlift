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
import io.github.sameer745288.zorlift.domain.training.LoadType
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.RoutineExercise
import io.github.sameer745288.zorlift.domain.training.RoutineRepository
import io.github.sameer745288.zorlift.domain.training.Targets
import io.github.sameer745288.zorlift.domain.training.blocks
import io.github.sameer745288.zorlift.domain.training.nextSupersetGroup
import io.github.sameer745288.zorlift.domain.training.usesWeight
import io.github.sameer745288.zorlift.domain.training.usualProgression
import io.github.sameer745288.zorlift.domain.training.withBlockMoved
import io.github.sameer745288.zorlift.domain.training.withSupersetSplit
import io.github.sameer745288.zorlift.domain.training.withSupersetTurned
import io.github.sameer745288.zorlift.domain.training.without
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
    /** Opened for this one page, so finishing it saves and leaves. */
    val isOnePage: Boolean = false,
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

        /** Picks two exercises that are done in turn. */
        data object SupersetPicker : Page {
            private fun readResolve(): Any = SupersetPicker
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
        @Assisted("routine") routineId: String?,
        /** An exercise that is not in the routine yet. */
        @Assisted("adding") addingId: String?,
        /** The only page to show. Null shows the whole routine. */
        @Assisted onlyPage: RoutineEditorState.Page?,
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
                    val added = newExercises(listOfNotNull(addingId))
                    savedState[STATE] =
                        RoutineEditorState(
                            routine = routine.copy(exercises = routine.exercises + added),
                            saved = saved,
                            page = onlyPage ?: RoutineEditorState.Page.Overview,
                            isOnePage = onlyPage != null,
                        )
                }
            }
        }

        fun rename(name: String) = edit { it.copy(name = name.take(MAX_NAME)) }

        /** A superset moves as one, so these are places in [Routine.blocks]. */
        fun move(
            from: Int,
            to: Int,
        ) = edit { it.withBlockMoved(from, to) }

        fun removeExercise(id: String) = edit { it.without(id) }

        fun turnSuperset(group: Int) = edit { it.withSupersetTurned(group) }

        fun splitSuperset(group: Int) = edit { it.withSupersetSplit(group) }

        fun changeTargets(
            id: String,
            targets: Targets,
        ) {
            edit { routine ->
                routine.copy(exercises = routine.exercises.map { if (it.id == id) it.copy(targets = targets) else it })
            }
            finishPage()
        }

        fun open(page: RoutineEditorState.Page) = update { it.copy(page = page) }

        fun leavePage() =
            update { if (it.isOnePage) it.copy(isDone = true) else it.copy(page = RoutineEditorState.Page.Overview) }

        private fun finishPage() {
            if (state.value?.isOnePage == true) save() else leavePage()
        }

        /** Adds the exercises at the end, in the order they were chosen. */
        fun add(
            exerciseIds: List<String>,
            asSuperset: Boolean = false,
        ) {
            viewModelScope.launch {
                val new = newExercises(exerciseIds)
                edit { routine ->
                    val group = if (asSuperset) routine.nextSupersetGroup() else null
                    routine.copy(exercises = routine.exercises + new.map { it.copy(supersetGroup = group) })
                }
                finishPage()
            }
        }

        private suspend fun newExercises(ids: List<String>): List<RoutineExercise> {
            if (ids.isEmpty()) return emptyList()
            val all = exercises.all.first().associateBy { it.id }
            return ids.mapNotNull(all::get).map {
                val needsWeight = it.loadType == LoadType.EXTERNAL
                RoutineExercise(
                    id = newId(),
                    exerciseId = it.id,
                    name = it.name,
                    logType = it.logType,
                    usesBarbell = it.equipment == EquipmentGroup.BARBELL,
                    usesWeight = usesWeight(it.logType, it.loadType),
                    muscleGroup = it.muscleGroup,
                    // The usual choice for lifts. The user can turn it off.
                    targets = Targets(progression = usualProgression(it.logType, needsWeight)),
                    hasDemo = it.demoId != null,
                    needsWeight = needsWeight,
                )
            }
        }

        fun save() {
            val current = state.value ?: return
            if (isSaving || !current.canSave) return
            isSaving = true
            viewModelScope.launch {
                val isSaved = routines.save(current.routine.copy(name = current.routine.name.trim()))
                update {
                    if (isSaved) {
                        it.copy(isDone = true, saveFailed = false)
                    } else {
                        // The whole routine says what went wrong and can try again.
                        it.copy(saveFailed = true, isOnePage = false, page = RoutineEditorState.Page.Overview)
                    }
                }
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
            fun create(
                @Assisted("routine") routineId: String?,
                @Assisted("adding") addingId: String?,
                onlyPage: RoutineEditorState.Page?,
            ): RoutineViewModel
        }

        private companion object {
            const val STATE = "state"
            const val MAX_NAME = 40
        }
    }
