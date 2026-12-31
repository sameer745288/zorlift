package io.github.sameer745288.zorlift.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import io.github.sameer745288.zorlift.domain.reminders.ReminderChoices
import io.github.sameer745288.zorlift.domain.reminders.ReminderKind
import io.github.sameer745288.zorlift.domain.reminders.ReminderMemory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.LocalDate
import java.time.LocalTime

class DataStoreReminderRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `choices go into a backup, and what happened on this phone does not`() =
        runTest {
            val file = folder.root.resolve("s.preferences_pb")
            val store = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
            val reminders = DataStoreReminderRepository(store)
            assertEquals(ReminderChoices(), reminders.choices.first())
            assertEquals(ReminderMemory(), reminders.memory.first())
            assertFalse(reminders.hasAsked.first())

            val choices = ReminderChoices(setOf(ReminderKind.WORKOUT), LocalTime.of(7, 0), false, restTimer = false)
            assertTrue(reminders.change(choices))
            val day = LocalDate.of(2026, 12, 27)
            val memory =
                ReminderMemory(
                    lastShown = mapOf(ReminderKind.WEIGH_IN to day),
                    againAt = mapOf(ReminderKind.WORKOUT to day.atTime(18, 45)),
                    notToday = day,
                )
            assertTrue(reminders.remember { memory })
            reminders.asked()
            assertEquals(choices, reminders.choices.first())
            assertEquals(memory, reminders.memory.first())
            assertTrue(reminders.hasAsked.first())

            val backup = store.data.first().forBackup()
            assertFalse(backup.toString().contains("2026"))
            reminders.change(ReminderChoices())
            assertTrue(reminders.remember { it.copy(againAt = emptyMap()) })
            store.edit { it.restoreFrom(backup) }
            assertEquals(choices, reminders.choices.first())
            assertEquals(memory.copy(againAt = emptyMap()), reminders.memory.first())
        }

    @Test
    fun `a time that cannot be read is the usual one`() =
        runTest {
            val file = folder.root.resolve("s.preferences_pb")
            val store = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
            store.edit { it[ReminderKeys.WorkoutTime] = "half past six" }
            assertEquals(ReminderChoices(), DataStoreReminderRepository(store).choices.first())
        }
}
