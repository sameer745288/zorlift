package io.github.sameer745288.zorlift.domain.reminders

import kotlinx.coroutines.flow.Flow

interface ReminderRepository {
    val choices: Flow<ReminderChoices>

    /** Returns false when nothing was saved. */
    suspend fun change(choices: ReminderChoices): Boolean

    /** Stays on this phone. */
    val memory: Flow<ReminderMemory>

    /** Returns false when nothing was saved. */
    suspend fun remember(change: (ReminderMemory) -> ReminderMemory): Boolean

    /** Whether the user has been asked if they want reminders. */
    val hasAsked: Flow<Boolean>

    /** At worst the user is asked again. */
    suspend fun asked()
}
