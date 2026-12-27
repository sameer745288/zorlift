package io.github.sameer745288.zorlift.data.training

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.data.database.OwnedEquipmentEntity
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.training.Equipment
import io.github.sameer745288.zorlift.domain.training.FullGym
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomEquipmentRepositoryTest {
    private val db = ZorliftDatabase.inMemory(ApplicationProvider.getApplicationContext<Context>())
    private val repository = RoomEquipmentRepository(db)

    @After
    fun close() = db.close()

    @Test
    fun `nothing at all is not the same as not saying`() =
        runTest {
            assertNull(repository.owned.first())
            assertTrue(repository.change(emptySet()))
            assertEquals(emptySet<Equipment>(), repository.owned.first())
        }

    @Test
    fun `a new choice replaces the old one`() =
        runTest {
            repository.change(FullGym)
            assertEquals(FullGym, repository.owned.first())
            repository.change(setOf(Equipment.PULL_UP_BAR, Equipment.OTHER))
            assertEquals(setOf(Equipment.PULL_UP_BAR, Equipment.OTHER), repository.owned.first())
        }

    @Test
    fun `an item from a newer version is skipped`() =
        runTest {
            db.exercises().insertOwnedEquipment(listOf("bench", "sled").map(::OwnedEquipmentEntity))
            assertEquals(setOf(Equipment.BENCH), repository.owned.first())
        }
}
