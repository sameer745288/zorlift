package io.github.sameer745288.zorlift.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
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
}
