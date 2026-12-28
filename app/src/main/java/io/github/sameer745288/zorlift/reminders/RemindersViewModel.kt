package io.github.sameer745288.zorlift.reminders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.planning.PlanRepository
import io.github.sameer745288.zorlift.domain.reminders.ReminderChoices
import io.github.sameer745288.zorlift.domain.reminders.ReminderKind
import io.github.sameer745288.zorlift.domain.reminders.ReminderRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject

data class RemindersState(
    val choices: ReminderChoices,
    /** Those that the phone's settings do not let through. */
    val blocked: Set<ReminderKind>,
    val hasPlan: Boolean,
    val saveFailed: Boolean,
) {
    /** The user wants something that cannot come. */
    val isBlocked: Boolean get() = choices.on.any { it in blocked }
}

@HiltViewModel
class RemindersViewModel
    @Inject
    constructor(
        private val reminders: ReminderRepository,
        plans: PlanRepository,
        private val notifications: ReminderNotifications,
        private val clock: Clock,
    ) : ViewModel() {
        private val blocked = MutableStateFlow(blockedNow())
        private val saveFailed = MutableStateFlow(false)

        /** Null until the choices have been read. */
        val state: StateFlow<RemindersState?> =
            combine(reminders.choices, blocked, plans.schedule, saveFailed) { choices, blocked, schedule, failed ->
                val today = clock.instant().atZone(ZoneId.systemDefault()).toLocalDate()
                RemindersState(
                    choices = choices,
                    blocked = blocked,
                    hasPlan = (schedule.now(today) ?: schedule.next(today)) != null,
                    saveFailed = failed,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        /** Nothing tells the app when the user comes back from the phone's settings. */
        fun lookAgain() {
            blocked.value = blockedNow()
        }

        fun turn(
            kind: ReminderKind,
            isOn: Boolean,
        ) = change { it.copy(on = if (isOn) it.on + kind else it.on - kind) }

        fun changeWorkoutTime(time: LocalTime) = change { it.copy(workoutTime = time) }

        fun hideNumbers(isHidden: Boolean) = change { it.copy(hidesNumbers = isHidden) }

        private fun change(change: (ReminderChoices) -> ReminderChoices) {
            viewModelScope.launch { saveFailed.value = !reminders.change(change(reminders.choices.first())) }
        }

        private fun blockedNow() = ReminderKind.entries.filter(notifications::isBlocked).toSet()
    }
