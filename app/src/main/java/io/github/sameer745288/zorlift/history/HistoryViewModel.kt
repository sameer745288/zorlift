package io.github.sameer745288.zorlift.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.training.HistoryRepository
import io.github.sameer745288.zorlift.domain.training.WorkoutWeek
import io.github.sameer745288.zorlift.domain.training.byWeek
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject

data class HistoryState(
    val weeks: List<WorkoutWeek>,
    val thisMonth: Int,
    val today: LocalDate,
)

@HiltViewModel
class HistoryViewModel
    @Inject
    constructor(
        history: HistoryRepository,
        clock: Clock,
    ) : ViewModel() {
        /** Null until the workouts have been read. */
        val state: StateFlow<HistoryState?> =
            history.workouts
                .map { workouts ->
                    val today = clock.instant().atZone(ZoneId.systemDefault()).toLocalDate()
                    HistoryState(
                        weeks = workouts.byWeek(),
                        thisMonth = workouts.count { YearMonth.from(it.date) == YearMonth.from(today) },
                        today = today,
                    )
                }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    }
