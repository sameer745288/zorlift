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
import io.github.sameer745288.zorlift.domain.training.bestSets
import io.github.sameer745288.zorlift.domain.training.measure
import io.github.sameer745288.zorlift.workout.clock
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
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
) {
    /** Null when it is not more than at the start of the chart. Lower numbers are shown without a comment. */
    val gain: Int? get() = if (best.isEmpty()) null else (best.last().value - best.first().value).takeIf { it > 0 }
}

@HiltViewModel(assistedFactory = ProgressViewModel.Factory::class)
class ProgressViewModel
    @AssistedInject
    constructor(
        @Assisted exerciseId: String,
        history: HistoryRepository,
        clock: Clock,
    ) : ViewModel() {
        /** Null until it has been read, and when the last set of the exercise is gone. */
        val state: StateFlow<ProgressState?> =
            history
                .exercise(exerciseId)
                .map { exercise ->
                    exercise?.let {
                        ProgressState(
                            history = it,
                            measure = it.measure,
                            best = it.bestSets().takeLast(LATEST_WORKOUTS),
                            today = clock.instant().atZone(ZoneId.systemDefault()).toLocalDate(),
                        )
                    }
                }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        @AssistedFactory
        interface Factory {
            fun create(exerciseId: String): ProgressViewModel
        }
    }
