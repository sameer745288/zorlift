package io.github.sameer745288.zorlift.exercise

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.designsystem.Figure
import io.github.sameer745288.zorlift.domain.training.Exercise
import io.github.sameer745288.zorlift.domain.training.ExerciseRepository
import io.github.sameer745288.zorlift.domain.training.HistoryRepository
import io.github.sameer745288.zorlift.domain.training.RoutineRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class ExerciseState(
    val exercise: Exercise,
    val figure: Figure?,
    /** Whether there is progress to show. */
    val hasHistory: Boolean,
    val routines: List<RoutineChoice>,
)

data class RoutineChoice(
    val id: String,
    val name: String,
    val exercises: Int,
    val hasExercise: Boolean,
)

@HiltViewModel(assistedFactory = ExerciseViewModel.Factory::class)
class ExerciseViewModel
    @AssistedInject
    constructor(
        @Assisted exerciseId: String,
        repository: ExerciseRepository,
        history: HistoryRepository,
        routines: RoutineRepository,
        figures: Figures,
    ) : ViewModel() {
        private val choices =
            routines.all.map { all ->
                all.map { summary ->
                    val exercises = routines.byId(summary.id)?.exercises.orEmpty()
                    RoutineChoice(
                        id = summary.id,
                        name = summary.name,
                        exercises = summary.exercises,
                        hasExercise = exercises.any { it.exerciseId == exerciseId },
                    )
                }
            }

        /** Null until the exercise has been read. */
        val state: StateFlow<ExerciseState?> =
            repository
                .byId(exerciseId)
                .map { exercise -> exercise?.let { it to it.demoId?.let { id -> figures.load(id) } } }
                .combine(history.exercise(exerciseId)) { exercise, done -> exercise to (done != null) }
                .combine(choices) { (found, hasHistory), routines ->
                    found?.let { (exercise, figure) -> ExerciseState(exercise, figure, hasHistory, routines) }
                }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        @AssistedFactory
        interface Factory {
            fun create(exerciseId: String): ExerciseViewModel
        }
    }
