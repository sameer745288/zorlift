package io.github.sameer745288.zorlift.workout

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.training.EquipmentGroup
import io.github.sameer745288.zorlift.domain.training.EquipmentRepository
import io.github.sameer745288.zorlift.domain.training.ExerciseRepository
import io.github.sameer745288.zorlift.domain.training.RoutineRepository
import io.github.sameer745288.zorlift.domain.training.SwapOption
import io.github.sameer745288.zorlift.domain.training.WorkoutRepository
import io.github.sameer745288.zorlift.domain.training.swapOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SwapChoice(
    val option: SwapOption,
    /** From the user's own workouts. Null when there is none. */
    val lastWeightGrams: Int?,
)

data class SwapState(
    val exerciseName: String,
    val loggedSets: Int,
    val choices: List<SwapChoice>,
    /** Null when the routine is gone or no longer has the exercise, so it cannot be changed. */
    val inRoutine: InRoutine?,
    /** Null means that this filter is off. */
    val equipment: EquipmentGroup? = null,
    val chosenId: String? =
        choices
            .firstOrNull()
            ?.option
            ?.exercise
            ?.id,
    val changesRoutine: Boolean = false,
    val saveFailed: Boolean = false,
    val isDone: Boolean = false,
) {
    val equipments: List<EquipmentGroup> get() = choices.map { it.option.exercise.equipment }.distinct()
    val shown: List<SwapChoice>
        get() = choices.filter { equipment == null || it.option.exercise.equipment == equipment }
}

data class InRoutine(
    val routineName: String,
    val exerciseName: String,
)

@HiltViewModel(assistedFactory = SwapViewModel.Factory::class)
class SwapViewModel
    @AssistedInject
    constructor(
        @Assisted private val id: String,
        private val workouts: WorkoutRepository,
        private val exercises: ExerciseRepository,
        private val equipment: EquipmentRepository,
        private val routines: RoutineRepository,
        private val saved: SavedStateHandle,
    ) : ViewModel() {
        private val mutableState = MutableStateFlow<SwapState?>(null)
        private var isSaving = false

        /** Null until it has been read. */
        val state: StateFlow<SwapState?> = mutableState.asStateFlow()

        init {
            viewModelScope.launch { mutableState.value = read() }
        }

        private suspend fun read(): SwapState {
            val workout = workouts.live.first()
            val exercise = workout?.exercises?.firstOrNull { it.id == id }
            if (workout == null || exercise == null) return SwapState("", 0, emptyList(), null, isDone = true)
            val options = workout.swapOptions(exercise, exercises.all.first(), equipment.owned.first())
            val choices =
                options.map { option ->
                    val lastWeight = workouts.lastTime(option.exercise.id).firstOrNull()?.weightGrams
                    SwapChoice(option, lastWeight?.takeIf { it > 0 })
                }
            val routine = workout.routineId?.let { routines.byId(it) }
            val planned =
                routine?.exercises?.run {
                    firstOrNull { it.exerciseId == exercise.exerciseId }
                        ?: firstOrNull { it.exerciseId == exercise.plannedExerciseId }
                }
            val fresh =
                SwapState(
                    exerciseName = exercise.name,
                    loggedSets = exercise.logged.size,
                    choices = choices,
                    inRoutine = planned?.let { InRoutine(routine.name, it.name) },
                )
            return fresh.copy(
                equipment = saved.get<EquipmentGroup>(EQUIPMENT),
                chosenId = saved.get<String>(CHOSEN) ?: fresh.chosenId,
                changesRoutine = saved.get<Boolean>(ROUTINE) ?: false,
            )
        }

        /** Also chooses the first one it shows, so that the button never swaps for something out of sight. */
        fun filter(equipment: EquipmentGroup?) =
            edit { state ->
                val filtered = state.copy(equipment = equipment)
                val isVisible = filtered.shown.any { it.option.exercise.id == state.chosenId }
                if (isVisible) {
                    filtered
                } else {
                    filtered.copy(
                        chosenId =
                            filtered.shown
                                .firstOrNull()
                                ?.option
                                ?.exercise
                                ?.id,
                    )
                }
            }

        fun choose(exerciseId: String) = edit { it.copy(chosenId = exerciseId) }

        fun changeRoutine(changes: Boolean) = edit { it.copy(changesRoutine = changes) }

        fun swap() {
            val now = state.value ?: return
            val newId = now.chosenId ?: return
            if (isSaving || now.isDone) return
            isSaving = true
            viewModelScope.launch {
                val isSaved = workouts.swap(id, newId, inRoutine = now.changesRoutine && now.inRoutine != null)
                mutableState.update { it?.copy(isDone = isSaved, saveFailed = !isSaved) }
                isSaving = false
            }
        }

        private fun edit(change: (SwapState) -> SwapState) {
            val new = change(state.value ?: return)
            mutableState.value = new
            saved[EQUIPMENT] = new.equipment
            saved[CHOSEN] = new.chosenId
            saved[ROUTINE] = new.changesRoutine
        }

        @AssistedFactory
        interface Factory {
            fun create(id: String): SwapViewModel
        }

        private companion object {
            const val EQUIPMENT = "equipment"
            const val CHOSEN = "chosen"
            const val ROUTINE = "routine"
        }
    }
