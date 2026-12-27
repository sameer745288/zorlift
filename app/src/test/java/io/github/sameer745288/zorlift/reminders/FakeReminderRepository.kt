package io.github.sameer745288.zorlift.reminders

import io.github.sameer745288.zorlift.domain.reminders.ReminderChoices
import io.github.sameer745288.zorlift.domain.reminders.ReminderMemory
import io.github.sameer745288.zorlift.domain.reminders.ReminderRepository
import kotlinx.coroutines.flow.MutableStateFlow

class FakeReminderRepository(
    choices: ReminderChoices = ReminderChoices(),
) : ReminderRepository {
    var isFull = false

    override val choices = MutableStateFlow(choices)

    override suspend fun change(choices: ReminderChoices): Boolean {
        if (!isFull) this.choices.value = choices
        return !isFull
    }

    override val memory = MutableStateFlow(ReminderMemory())

    override suspend fun remember(change: (ReminderMemory) -> ReminderMemory): Boolean {
        if (!isFull) memory.value = change(memory.value)
        return !isFull
    }

    override val hasAsked = MutableStateFlow(false)

    override suspend fun asked() {
        hasAsked.value = true
    }
}
