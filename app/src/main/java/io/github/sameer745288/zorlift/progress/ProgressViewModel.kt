package io.github.sameer745288.zorlift.progress

import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.training.BestSet
import io.github.sameer745288.zorlift.domain.training.ExerciseHistory
import io.github.sameer745288.zorlift.domain.training.HistoryRepository
import io.github.sameer745288.zorlift.domain.training.Measure
import io.github.sameer745288.zorlift.domain.training.NextStep
import io.github.sameer745288.zorlift.domain.training.NextStepRepository
import io.github.sameer745288.zorlift.domain.training.StepAnswer
import io.github.sameer745288.zorlift.domain.training.bestSets
import io.github.sameer745288.zorlift.domain.training.measure
import io.github.sameer745288.zorlift.workout.clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

/** What the chart shows. More would make the line of a long history impossible to read. */
private const val LATEST_WORKOUTS = 12

data class ProgressState(
    val history: ExerciseHistory,
    /** Null when the exercise has no number to compare. */
    val measure: Measure?,
    /** The best set of the latest workouts, the oldest first. */
    val best: List<BestSet>,
    val today: LocalDate,
    /** Null when there is nothing to suggest. */
    val step: NextStep? = null,
    val saveFailed: Boolean = false,
) {
    /** Null when it is not more than at the start of the chart. Lower numbers are shown without a comment. */
    val gain: Int? get() = if (best.isEmpty()) null else (best.last().value - best.first().value).takeIf { it > 0 }
}

@HiltViewModel(assistedFactory = ProgressViewModel.Factory::class)
class ProgressViewModel
    @AssistedInject
    constructor(
        @Assisted exerciseId: String,
        /** From the summary of a workout that is not saved yet. */
        @Assisted withOpenWorkout: Boolean,
        history: HistoryRepository,
        private val nextSteps: NextStepRepository,
        clock: Clock,
    ) : ViewModel() {
        private val saveFailed = MutableStateFlow(false)

        /** Null until it has been read, and when the last set of the exercise is gone. */
        val state: StateFlow<ProgressState?> =
            combine(
                history.exercise(exerciseId, withOpenWorkout),
                nextSteps.after(exerciseId, withOpenWorkout),
                saveFailed,
            ) { exercise, step, saveFailed ->
                exercise?.let {
                    ProgressState(
                        history = it,
                        measure = it.measure,
                        best = it.bestSets().takeLast(LATEST_WORKOUTS),
                        today = clock.instant().atZone(ZoneId.systemDefault()).toLocalDate(),
                        step = step,
                        saveFailed = saveFailed,
                    )
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        fun answer(answer: StepAnswer) {
            val step = state.value?.step ?: return
            viewModelScope.launch { saveFailed.value = !nextSteps.answer(step, answer) }
        }

        @AssistedFactory
        interface Factory {
            fun create(
                exerciseId: String,
                withOpenWorkout: Boolean,
            ): ProgressViewModel
        }
    }
