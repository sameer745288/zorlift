package io.github.sameer745288.zorlift.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.settings.SettingsRepository
import io.github.sameer745288.zorlift.domain.training.NextStep
import io.github.sameer745288.zorlift.domain.training.NextStepRepository
import io.github.sameer745288.zorlift.domain.training.WorkoutRepository
import io.github.sameer745288.zorlift.domain.training.WorkoutSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import javax.inject.Inject

data class FinishedState(
    /** Null until it has been read. */
    val summary: WorkoutSummary? = null,
    /** Lifts that are ready for more, in the order of the workout. */
    val steps: List<NextStep> = emptyList(),
    /** Null when the user did not say. */
    val name: String? = null,
    val saveFailed: Boolean = false,
    /** The workout is closed, so the screen can close too. */
    val isDone: Boolean = false,
)

@HiltViewModel
class FinishedViewModel
    @Inject
    constructor(
        private val repository: WorkoutRepository,
        private val settings: SettingsRepository,
        private val nextSteps: NextStepRepository,
        private val clock: Clock,
    ) : ViewModel() {
        private val mutableState = MutableStateFlow(FinishedState())
        private var shownAt: Instant? = null
        private var isSaving = false

        val state: StateFlow<FinishedState> = mutableState.asStateFlow()

        init {
            viewModelScope.launch {
                val summary = repository.summary()
                val name = settings.name.first()
                shownAt = clock.instant()
                mutableState.value = FinishedState(summary, name = name, isDone = summary == null)
                // Nothing is open once it is saved. The cards stay until the screen is closed.
                nextSteps.afterOpenWorkout.filterNotNull().collect { steps ->
                    mutableState.update { it.copy(steps = steps) }
                }
            }
        }

        fun save() {
            // "Finish workout" sits in the same place, so a double tap there must not save the workout here.
            val readyAt = shownAt?.plusMillis(DOUBLE_TAP_MS) ?: return
            if (isSaving || clock.instant() < readyAt) return
            isSaving = true
            viewModelScope.launch {
                val isSaved = repository.finish()
                mutableState.update { it.copy(isDone = isSaved, saveFailed = !isSaved) }
                isSaving = false
            }
        }
    }
