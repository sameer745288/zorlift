package io.github.sameer745288.zorlift.workout

import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.reminders.ReminderRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What the workout screen has to do with the timer on the lock screen. */
@HiltViewModel
class RestTimerViewModel
    @Inject
    constructor(
        private val timer: RestTimer,
        private val reminders: ReminderRepository,
        notifications: RestNotifications,
    ) : ViewModel() {
        private val hasAnswered = MutableStateFlow(false)

        /** Only while Android still has to be asked. Before Android 13 it lets everything through by itself. */
        val asks: StateFlow<Boolean> =
            combine(reminders.choices, hasAnswered) { choices, hasAnswered ->
                choices.restTimer == null && !hasAnswered && notifications.isBlocked &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

        fun look(isOnScreen: Boolean) {
            timer.isOnScreen = isOnScreen
        }

        /** The rest that runs now shows at once after a yes. */
        fun answer(isYes: Boolean) {
            hasAnswered.value = true
            viewModelScope.launch { reminders.change(reminders.choices.first().copy(restTimer = isYes)) }
        }
    }
