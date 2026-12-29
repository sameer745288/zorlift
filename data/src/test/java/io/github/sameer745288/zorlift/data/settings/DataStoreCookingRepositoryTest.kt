package io.github.sameer745288.zorlift.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.sameer745288.zorlift.domain.food.Cooking
import io.github.sameer745288.zorlift.domain.food.StepTimer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.Instant

class DataStoreCookingRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `the step and its timers are kept on this phone only`() =
        runTest {
            val file = folder.root.resolve("s.preferences_pb")
            val store = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
            val stove = DataStoreCookingRepository(store)
            assertNull(stove.current.first())

            val now = Instant.parse("2026-12-30T13:30:00Z")
            val timers = mapOf(1 to StepTimer.Running(now.plusSeconds(1_800)), 2 to StepTimer.Paused(90))
            val cooking = Cooking("rajma-rice", people = 3, step = 2, timers = timers, changedAt = now)
            assertTrue(stove.change(cooking))
            assertEquals(cooking, stove.current.first())
            assertEquals(
                0,
                store.data
                    .first()
                    .forBackup()
                    .size,
            )

            store.edit { it[stringPreferencesKey("cooking")] = """{"recipeId": "rajma-rice"}""" }
            assertNull("Written by another version", stove.current.first())
            assertTrue(stove.change(cooking))
            assertTrue(stove.change(null))
            assertNull(stove.current.first())
        }
}
