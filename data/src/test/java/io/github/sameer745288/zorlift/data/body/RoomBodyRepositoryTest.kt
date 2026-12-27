package io.github.sameer745288.zorlift.data.body

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.data.database.Now
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.body.BodyEntry
import io.github.sameer745288.zorlift.domain.body.MeasurementKind
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class RoomBodyRepositoryTest {
    private val db = ZorliftDatabase.inMemory(ApplicationProvider.getApplicationContext<Context>())
    private val body = RoomBodyRepository(db, Clock.fixed(Now, ZoneOffset.UTC)) { ZoneOffset.UTC }
    private val today = LocalDate.ofInstant(Now, ZoneOffset.UTC)
    private val weight = BodyEntry(MeasurementKind.WEIGHT, 71_400, today)

    @After
    fun close() = db.close()

    @Test
    fun `a day keeps one entry of each kind`() =
        runTest {
            val waist = BodyEntry(MeasurementKind.WAIST, 810, today)
            assertTrue(body.save(waist))
            assertTrue(body.save(weight.copy(value = 74_100)))
            assertTrue(body.save(weight))
            assertEquals(setOf(waist, weight), body.entries.first().toSet())
        }

    @Test
    fun `an entry for an earlier day is not the latest weight`() =
        runTest {
            body.save(weight)
            body.save(weight.copy(value = 70_000, date = today.minusDays(1)))
            assertEquals(listOf(70_000, 71_400), body.entries.first().map { it.value })
            assertEquals("A new set gets the weight of today", 71_400, db.workouts().latestBodyweight())
        }

    @Test
    fun `only what is there can be deleted`() =
        runTest {
            body.save(weight)
            assertFalse(body.delete(weight.copy(date = today.minusDays(1))))
            assertTrue(body.delete(weight))
            assertEquals(emptyList<BodyEntry>(), body.entries.first())
        }
}
