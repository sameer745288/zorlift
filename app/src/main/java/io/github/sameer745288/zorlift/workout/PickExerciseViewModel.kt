package io.github.sameer745288.zorlift.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.training.WorkoutRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The next exercise of a workout without a routine. The first one also starts it. */
@HiltViewModel
class PickExerciseViewModel
    @Inject
    constructor(
        private val workouts: WorkoutRepository,
        private val startWorkout: StartWorkout,
    ) : ViewModel() {
        private val mutableSaveFailed = MutableStateFlow(false)
        private val picked = Channel<StartResult>(Channel.BUFFERED)
        private var isSaving = false

        val saveFailed: StateFlow<Boolean> = mutableSaveFailed.asStateFlow()

        /** Anything but [StartResult.NOT_SAVED]. */
        val results: Flow<StartResult> = picked.receiveAsFlow()

        fun start(
            exerciseId: String,
            name: String,
        ) = save { startWorkout.with(exerciseId, name) }

        fun add(exerciseId: String) =
            save { if (workouts.add(exerciseId)) StartResult.STARTED else StartResult.NOT_SAVED }

        /** Only the first tap counts, also while the screen is closing. */
        private fun save(write: suspend () -> StartResult) {
            if (isSaving) return
            isSaving = true
            viewModelScope.launch {
                val result = write()
                mutableSaveFailed.value = result == StartResult.NOT_SAVED
                if (result == StartResult.NOT_SAVED) isSaving = false else picked.send(result)
            }
        }
    }
