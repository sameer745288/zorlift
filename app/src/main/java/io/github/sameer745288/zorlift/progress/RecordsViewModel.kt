package io.github.sameer745288.zorlift.progress

import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.training.HistoryRepository
import io.github.sameer745288.zorlift.domain.training.LiftRecord
import io.github.sameer745288.zorlift.domain.training.records
import io.github.sameer745288.zorlift.workout.clock
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class RecordsState(
    /** How often a best lift was beaten. */
    val count: Int,
    /** The one that stands now for each exercise, the latest first. */
    val best: List<LiftRecord>,
    val today: LocalDate,
)

@HiltViewModel
class RecordsViewModel
    @Inject
    constructor(
        history: HistoryRepository,
        clock: Clock,
    ) : ViewModel() {
        /** Null until everything has been read. */
        val state: StateFlow<RecordsState?> =
            history.exercises
                .map { exercises ->
                    val records = exercises.map { it.records() }.filter { it.isNotEmpty() }
                    RecordsState(
                        count = records.sumOf { it.size },
                        best = records.map { it.last() }.sortedByDescending { it.best.date },
                        today = clock.instant().atZone(ZoneId.systemDefault()).toLocalDate(),
                    )
                }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    }
