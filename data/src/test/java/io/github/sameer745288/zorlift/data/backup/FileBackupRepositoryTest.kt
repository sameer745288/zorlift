package io.github.sameer745288.zorlift.data.backup

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.data.database.Now
import io.github.sameer745288.zorlift.data.database.Workout
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.data.database.logFirstSet
import io.github.sameer745288.zorlift.domain.backup.SavedBackup
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.time.Clock
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class FileBackupRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val db = ZorliftDatabase.inMemory(ApplicationProvider.getApplicationContext<Context>())
    private val files = mutableMapOf<String, ByteArrayOutputStream>()
    private var room = Int.MAX_VALUE
    private var isGone = false

    @After
    fun close() = db.close()

    @Test
    fun `a backup is written, checked and remembered`() =
        runTest {
            db.logFirstSet()
            val repository = repository()
            assertNull(repository.lastBackup.first())

            assertEquals("The open workout is in the file, but not done", SavedBackup(0, 0), repository.save("a"))
            db.workouts().finish(Workout.id, end = Now, now = Now)
            assertEquals(SavedBackup(workouts = 1, weighIns = 0), repository.save("b"))
            assertEquals(Now, repository.lastBackup.first())
            assertEquals(setOf("a", "b"), files.keys)
        }

    @Test
    fun `a file that lost its end is no backup`() =
        runTest {
            db.logFirstSet()
            room = 900
            val repository = repository()
            assertNull(repository.save("a"))
            assertNull(repository.lastBackup.first())
            assertEquals("Nothing half-written stays behind", emptySet<String>(), files.keys)
        }

    @Test
    fun `a place that is gone is reported`() =
        runTest {
            isGone = true
            assertNull(repository().save("a"))
        }

    private fun TestScope.repository() =
        FileBackupRepository(
            writer = BackupWriter(db, appVersion = "0.0.1", clock = Clock.fixed(Now, ZoneOffset.UTC)),
            documents = documents,
            settings =
                PreferenceDataStoreFactory.create(
                    scope = backgroundScope,
                ) { folder.root.resolve("s.preferences_pb") },
            dispatcher = UnconfinedTestDispatcher(testScheduler),
        )

    private val documents =
        object : Documents {
            override fun write(uri: String): OutputStream {
                if (isGone) throw IOException("Gone")
                val file = ByteArrayOutputStream().also { files[uri] = it }
                return object : OutputStream() {
                    override fun write(byte: Int) {
                        if (file.size() < room) file.write(byte)
                    }
                }
            }

            override fun read(uri: String): InputStream = files.getValue(uri).toByteArray().inputStream()

            override fun delete(uri: String) {
                files -= uri
            }
        }
}
