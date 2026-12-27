package io.github.sameer745288.zorlift.data.backup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.data.database.FirstSet
import io.github.sameer745288.zorlift.data.database.Now
import io.github.sameer745288.zorlift.data.database.Workout
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.data.database.logFirstSet
import io.github.sameer745288.zorlift.domain.backup.ExportedSet
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

@RunWith(AndroidJUnit4::class)
class FileExportRepositoryTest {
    private val db = ZorliftDatabase.inMemory(ApplicationProvider.getApplicationContext<Context>())
    private var file: ByteArrayOutputStream? = null
    private var losesTheEnd = false
    private val documents =
        object : Documents {
            override fun write(uri: String) = ByteArrayOutputStream().also { file = it }

            override fun read(uri: String) =
                ByteArrayInputStream(checkNotNull(file).toByteArray().let { if (losesTheEnd) it.copyOf(2) else it })

            override fun delete(uri: String) {
                file = null
            }
        }
    private val exports = FileExportRepository(db, documents)

    @After
    fun close() = db.close()

    @Test
    fun `only finished workouts are exported`() =
        runTest {
            db.logFirstSet()
            assertEquals(emptyList<ExportedSet>(), exports.sets())
            db.workouts().finish(Workout.id, end = Now, now = Now)
            val set = exports.sets().single()
            assertEquals(Workout.localDate to Workout.routineName, set.date to set.workout)
            assertEquals("Bench press", set.exercise)
            assertEquals(1, set.number)
            assertEquals(FirstSet.weightGrams to FirstSet.reps, set.weightGrams to set.reps)
        }

    @Test
    fun `a file that lost its end is removed and reported`() =
        runTest {
            assertTrue(exports.save("a", "Zürich, 72.5"))
            assertEquals("Zürich, 72.5", file?.toByteArray()?.decodeToString())
            losesTheEnd = true
            assertFalse(exports.save("a", "Zürich, 72.5"))
            assertEquals(null, file)
        }
}
