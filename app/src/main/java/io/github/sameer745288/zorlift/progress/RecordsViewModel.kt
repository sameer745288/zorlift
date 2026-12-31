package io.github.sameer745288.zorlift.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.settings.SettingsRepository
import io.github.sameer745288.zorlift.domain.training.HistoryRepository
import io.github.sameer745288.zorlift.domain.training.LiftRecord
import io.github.sameer745288.zorlift.domain.training.Milestones
import io.github.sameer745288.zorlift.domain.training.milestones
import io.github.sameer745288.zorlift.domain.training.records
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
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
    val milestones: Milestones,
    val today: LocalDate,
)

@HiltViewModel
class RecordsViewModel
    @Inject
    constructor(
        history: HistoryRepository,
        settings: SettingsRepository,
        clock: Clock,
        work: CoroutineDispatcher,
    ) : ViewModel() {
        /** Null until everything has been read. */
        val state: StateFlow<RecordsState?> =
            combine(history.exercises, history.workouts, settings.units) { exercises, workouts, units ->
                val today = clock.instant().atZone(ZoneId.systemDefault()).toLocalDate()
                val records = exercises.map { it.records() }.filter { it.isNotEmpty() }
                RecordsState(
                    count = records.sumOf { it.size },
                    best = records.map { it.last() }.sortedByDescending { it.best.date },
                    milestones = milestones(workouts, exercises, units.weights, today),
                    today = today,
                )
            }.flowOn(work).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    }
