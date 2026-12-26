package io.github.sameer745288.zorlift.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.training.LiveWorkout
import io.github.sameer745288.zorlift.domain.training.WorkoutRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject

sealed interface RecoverState {
    data object Loading : RecoverState

    data object NothingOpen : RecoverState

    data class Open(
        val workout: LiveWorkout,
        val closedAt: ZonedDateTime,
        val isToday: Boolean,
        /** Then finishing is the better suggestion. */
        val isForgotten: Boolean,
    ) : RecoverState
}

@HiltViewModel
class RecoverViewModel
    @Inject
    constructor(
        private val repository: WorkoutRepository,
        private val clock: Clock,
    ) : ViewModel() {
        val state: StateFlow<RecoverState> =
            repository.live
                .map { workout ->
                    if (workout == null) return@map RecoverState.NothingOpen
                    val now = clock.instant()
                    val zone = ZoneId.systemDefault()
                    val closedAt = workout.changedAt.atZone(zone)
                    RecoverState.Open(
                        workout = workout,
                        closedAt = closedAt,
                        isToday = closedAt.toLocalDate() == now.atZone(zone).toLocalDate(),
                        isForgotten = workout.isForgotten(now),
                    )
                }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecoverState.Loading)

        fun finish() {
            val open = state.value as? RecoverState.Open ?: return
            viewModelScope.launch { repository.finish(atLastSet = open.isForgotten) }
        }
    }
