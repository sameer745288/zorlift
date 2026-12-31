package io.github.sameer745288.zorlift.reminders

import androidx.test.core.app.ApplicationProvider
import io.github.sameer745288.zorlift.domain.reminders.ReminderChoices
import io.github.sameer745288.zorlift.domain.reminders.ReminderMemory
import io.github.sameer745288.zorlift.domain.reminders.ReminderRepository
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.RoutineRepository
import io.github.sameer745288.zorlift.domain.training.RoutineSummary
import io.github.sameer745288.zorlift.profile.FakeSettingsRepository
import io.github.sameer745288.zorlift.workout.FakeNextStepRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf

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

/** For what only asks whether the phone lets reminders through. */
internal fun notificationsWithoutRoutines() =
    ReminderNotifications(
        ApplicationProvider.getApplicationContext(),
        NoRoutines,
        FakeNextStepRepository(),
        FakeSettingsRepository(),
    )

private object NoRoutines : RoutineRepository {
    override val all = flowOf(emptyList<RoutineSummary>())

    override val withExercises = flowOf(emptyList<Routine>())

    override suspend fun byId(id: String) = error("Not used here")

    override suspend fun save(routine: Routine) = error("Not used here")

    override suspend fun remove(id: String) = error("Not used here")

    override suspend fun reorder(ids: List<String>) = error("Not used here")
}
