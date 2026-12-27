package io.github.sameer745288.zorlift.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.planning.PlanRepository
import io.github.sameer745288.zorlift.domain.planning.nextUp
import io.github.sameer745288.zorlift.domain.training.HistoryRepository
import io.github.sameer745288.zorlift.domain.training.RoutineRepository
import io.github.sameer745288.zorlift.domain.training.RoutineSummary
import io.github.sameer745288.zorlift.domain.training.WorkoutRepository
import io.github.sameer745288.zorlift.domain.training.moved
import io.github.sameer745288.zorlift.domain.training.upNext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class WorkoutHomeState(
    val routines: List<RoutineSummary>,
    val upNext: RoutineSummary?,
    val open: OpenWorkout?,
    val today: LocalDate,
    val startFailed: Boolean,
)

data class OpenWorkout(
    val name: String,
    val loggedSets: Int,
)

sealed interface WorkoutHomeEvent {
    data object Started : WorkoutHomeEvent

    /** A workout is still open, so ask about that one first. */
    data object AskAboutOpen : WorkoutHomeEvent
}

@HiltViewModel
class WorkoutHomeViewModel
    @Inject
    constructor(
        private val routines: RoutineRepository,
        workouts: WorkoutRepository,
        plans: PlanRepository,
        history: HistoryRepository,
        private val startWorkout: StartWorkout,
        private val clock: Clock,
    ) : ViewModel() {
        private val startFailed = MutableStateFlow(false)
        private val eventChannel = Channel<WorkoutHomeEvent>(Channel.BUFFERED)
        private var isStarting = false

        val events: Flow<WorkoutHomeEvent> = eventChannel.receiveAsFlow()

        /** Null until the routines have been read. */
        val state: StateFlow<WorkoutHomeState?> =
            combine(
                routines.all,
                workouts.live,
                startFailed,
                plans.schedule,
                history.workouts,
            ) { routines, live, startFailed, schedule, done ->
                val today = clock.instant().atZone(ZoneId.systemDefault()).toLocalDate()
                val planned = schedule.nextUp(done, today)?.routine?.id
                WorkoutHomeState(
                    routines = routines,
                    upNext = routines.firstOrNull { it.id == planned } ?: routines.upNext(),
                    open = live?.let { OpenWorkout(it.routineName, it.loggedSets) },
                    today = today,
                    startFailed = startFailed,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        fun start(routineId: String) {
            if (isStarting) return
            isStarting = true
            viewModelScope.launch {
                val result = startWorkout(routineId)
                startFailed.value = result == StartResult.NOT_SAVED
                if (result == StartResult.STARTED) eventChannel.send(WorkoutHomeEvent.Started)
                if (result == StartResult.ALREADY_OPEN) eventChannel.send(WorkoutHomeEvent.AskAboutOpen)
                isStarting = false
            }
        }

        fun move(
            routineId: String,
            by: Int,
        ) {
            val ids =
                state.value
                    ?.routines
                    .orEmpty()
                    .map { it.id }
            val from = ids.indexOf(routineId)
            if (from == -1 || from + by !in ids.indices) return
            viewModelScope.launch { routines.reorder(ids.moved(from, from + by)) }
        }
    }
