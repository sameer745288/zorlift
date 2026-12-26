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
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class ExerciseState(
    val exercise: Exercise,
    val figure: Figure?,
)

@HiltViewModel(assistedFactory = ExerciseViewModel.Factory::class)
class ExerciseViewModel
    @AssistedInject
    constructor(
        @Assisted exerciseId: String,
        repository: ExerciseRepository,
        figures: Figures,
    ) : ViewModel() {
        /** Null until the exercise has been read. */
        val state: StateFlow<ExerciseState?> =
            repository
                .byId(exerciseId)
                .map { exercise -> exercise?.let { ExerciseState(it, it.demoId?.let { id -> figures.load(id) }) } }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        @AssistedFactory
        interface Factory {
            fun create(exerciseId: String): ExerciseViewModel
        }
    }
