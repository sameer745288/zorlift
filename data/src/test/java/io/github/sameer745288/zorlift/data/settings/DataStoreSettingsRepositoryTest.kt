package io.github.sameer745288.zorlift.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.sameer745288.zorlift.domain.settings.Aim
import io.github.sameer745288.zorlift.domain.settings.Experience
import io.github.sameer745288.zorlift.domain.settings.Goal
import io.github.sameer745288.zorlift.domain.settings.LengthUnit
import io.github.sameer745288.zorlift.domain.settings.Look
import io.github.sameer745288.zorlift.domain.settings.LookAndFeel
import io.github.sameer745288.zorlift.domain.settings.TrainingTime
import io.github.sameer745288.zorlift.domain.settings.Units
import io.github.sameer745288.zorlift.domain.settings.WeightUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DataStoreSettingsRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `a name can be given, and taken back`() =
        runTest {
            val file = folder.root.resolve("s.preferences_pb")
            val settings =
                DataStoreSettingsRepository(PreferenceDataStoreFactory.create(scope = backgroundScope) { file })
            assertNull(settings.name.first())
            assertTrue(settings.changeName(" Asha "))
            assertEquals("Asha", settings.name.first())
            assertTrue(settings.changeName("  "))
            assertNull(settings.name.first())
        }

    @Test
    fun `units are metric until the user changes them`() =
        runTest {
            val file = folder.root.resolve("s.preferences_pb")
            val store = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
            val settings = DataStoreSettingsRepository(store)
            assertEquals(Units(), settings.units.first())

            val pounds = Units(weights = WeightUnit.POUNDS, lengths = LengthUnit.INCHES)
            assertTrue(settings.changeUnits(pounds))
            assertEquals(pounds, settings.units.first())

            store.edit { it[stringPreferencesKey("weight_unit")] = "STONES" }
            assertEquals(pounds.copy(weights = WeightUnit.KILOGRAMS), settings.units.first())
        }

    @Test
    fun `the goal is empty until the user says it, and goes into a backup`() =
        runTest {
            val file = folder.root.resolve("s.preferences_pb")
            val store = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
            val settings = DataStoreSettingsRepository(store)
            assertEquals(Aim(), settings.aim.first())

            val aim = Aim(Goal.GET_STRONGER, Experience.NEW)
            assertTrue(settings.changeAim(aim))
            assertEquals(aim, settings.aim.first())

            val backup = store.data.first().forBackup()
            settings.changeAim(Aim(Goal.LOSE_FAT))
            assertEquals(Aim(Goal.LOSE_FAT), settings.aim.first())
            store.edit { it.restoreFrom(backup) }
            assertEquals(aim, settings.aim.first())
        }

    @Test
    fun `days and time are empty until the user says them, and go into a backup`() =
        runTest {
            val file = folder.root.resolve("s.preferences_pb")
            val store = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
            val settings = DataStoreSettingsRepository(store)
            assertEquals(TrainingTime(), settings.trainingTime.first())

            val time = TrainingTime(daysAWeek = 3, minutes = 45)
            assertTrue(settings.changeTrainingTime(time))
            val backup = store.data.first().forBackup()
            settings.changeTrainingTime(TrainingTime(minutes = 60))
            assertEquals(TrainingTime(minutes = 60), settings.trainingTime.first())
            store.edit { it.restoreFrom(backup) }
            assertEquals(time, settings.trainingTime.first())

            store.edit { it[stringPreferencesKey("days_a_week")] = "12" }
            assertEquals("Nobody can choose that", TrainingTime(minutes = 45), settings.trainingTime.first())
        }

    @Test
    fun `the look and feel is kept and goes into a backup`() =
        runTest {
            val file = folder.root.resolve("s.preferences_pb")
            val store = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
            val settings = DataStoreSettingsRepository(store)
            assertEquals(LookAndFeel(), settings.lookAndFeel.first())

            val changed = LookAndFeel(Look.DARK, vibratesAfterRest = false, largerNumbers = true)
            assertTrue(settings.changeLookAndFeel(changed))
            assertEquals(changed, settings.lookAndFeel.first())

            val backup = store.data.first().forBackup()
            settings.changeLookAndFeel(LookAndFeel())
            store.edit { it.restoreFrom(backup) }
            assertEquals(changed, settings.lookAndFeel.first())
        }
}
