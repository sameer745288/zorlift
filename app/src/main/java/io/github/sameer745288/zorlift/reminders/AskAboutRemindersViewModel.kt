package io.github.sameer745288.zorlift.reminders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.reminders.ReminderKind
import io.github.sameer745288.zorlift.domain.reminders.ReminderRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AskAboutRemindersViewModel
    @Inject
    constructor(
        private val reminders: ReminderRepository,
        private val notifications: ReminderNotifications,
    ) : ViewModel() {
        private val _answer = MutableStateFlow<Boolean?>(null)

        /** Null until the user has answered and the answer is kept. */
        val answer: StateFlow<Boolean?> = _answer.asStateFlow()

        /** Before Android 13 an app may send notifications without a question from Android. */
        val isAllowed: Boolean get() = !notifications.isBlocked(ReminderKind.WORKOUT)

        /** Nothing is on without a yes, and then each can be turned off on its own. */
        fun answer(isYes: Boolean) {
            viewModelScope.launch {
                if (isYes) {
                    val choices = reminders.choices.first()
                    reminders.change(choices.copy(on = choices.on + ReminderKind.entries.filter { it.comesWithYes }))
                }
                reminders.asked()
                _answer.value = isYes
            }
        }
    }
