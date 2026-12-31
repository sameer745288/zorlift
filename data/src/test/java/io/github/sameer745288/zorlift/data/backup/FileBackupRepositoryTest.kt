package io.github.sameer745288.zorlift.data.backup

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.room3.PooledConnection
import androidx.room3.useReaderConnection
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.data.database.Now
import io.github.sameer745288.zorlift.data.database.Workout
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.data.database.logFirstSet
import io.github.sameer745288.zorlift.data.settings.DataStoreSettingsRepository
import io.github.sameer745288.zorlift.data.settings.restoreFrom
import io.github.sameer745288.zorlift.domain.backup.BackupCounts
import io.github.sameer745288.zorlift.domain.backup.OpenedBackup
import io.github.sameer745288.zorlift.domain.backup.RestoreProgress
import io.github.sameer745288.zorlift.domain.backup.RestoreResult
import io.github.sameer745288.zorlift.domain.settings.LengthUnit
import io.github.sameer745288.zorlift.domain.settings.Units
import io.github.sameer745288.zorlift.domain.settings.WeightUnit
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = ZorliftDatabase.inMemory(context)
    private var exerciseUpdates = 0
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

            assertEquals(
                "The open workout is in the file, but not done",
                BackupCounts(routines = 1),
                repository.save("a"),
            )
            db.workouts().finish(Workout.id, end = Now, now = Now)
            assertEquals(BackupCounts(workouts = 1, routines = 1), repository.save("b"))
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

    @Test
    fun `a restore reports real counts and brings everything back`() =
        runTest {
            db.logFirstSet()
            db.workouts().finish(Workout.id, end = Now, now = Now)
            val repository = repository()
            val counts = checkNotNull(repository.save("a"))
            db.workouts().delete(Workout.id)
            assertEquals(BackupCounts(routines = 1), repository.counts())

            val backup = repository.open("a") as OpenedBackup.Ready
            assertEquals(Now, backup.createdAt)
            assertEquals(counts, backup.counts)
            val progress = mutableListOf<RestoreProgress>()
            assertEquals(RestoreResult.Done, repository.restore(backup, progress::add) { true })

            assertEquals(counts, repository.counts())
            assertEquals(RestoreProgress(percent = 100, done = counts), progress.last())
            assertEquals(progress.sortedBy { it.percent }, progress)
            val tried = progress.takeWhile { it.percent <= 50 }
            assertEquals(
                "Nothing is written while it is tried out",
                50 to BackupCounts(),
                tried.last().run {
                    percent to
                        done
                },
            )
            assertEquals("Not before its set", 0, progress[progress.lastIndex - 1].done.workouts)
            assertEquals(1, exerciseUpdates)
        }

    @Test
    fun `the name and the units come back`() =
        runTest {
            val store = settings()
            val settings = DataStoreSettingsRepository(store)
            val repository = repository(store)
            val pounds = Units(weights = WeightUnit.POUNDS)
            settings.changeName("Asha")
            settings.changeUnits(pounds)
            repository.save("a")

            settings.changeName("Ravi")
            settings.changeUnits(Units(lengths = LengthUnit.INCHES))
            val backup = repository.open("a") as OpenedBackup.Ready
            assertEquals(RestoreResult.Done, repository.restore(backup, onProgress = {}) { true })
            assertEquals("Asha", settings.name.first())
            assertEquals(pounds, settings.units.first())

            store.edit { it.restoreFrom(JsonObject(emptyMap())) }
            assertNull("The backup was made without a name", settings.name.first())
            assertEquals(Units(), settings.units.first())
        }

    @Test
    fun `a restore that was cancelled changes nothing`() =
        runTest {
            db.logFirstSet()
            val repository = repository()
            repository.save("a")
            db.workouts().delete(Workout.id)
            val backup = repository.open("a") as OpenedBackup.Ready

            assertEquals(RestoreResult.Cancelled, repository.restore(backup, onProgress = {}) { false })
            assertNull(db.workouts().session(Workout.id))
            assertEquals(0, exerciseUpdates)
        }

    @Test
    fun `deleting everything leaves the app as on the first day`() =
        runTest {
            val store = settings()
            val settings = DataStoreSettingsRepository(store)
            val repository = repository(store)
            db.logFirstSet()
            settings.changeName("Asha")
            repository.save("a")

            assertTrue(repository.deleteEverything())
            val rows = db.useReaderConnection { reader -> reader.tableNames().map { reader.count(it) } }
            assertEquals("No table is forgotten", rows.map { 0L }, rows)
            assertNull(settings.name.first())
            assertNull(repository.lastBackup.first())
            assertEquals("The built-in exercises come back", 1, exerciseUpdates)
            assertEquals("The backup stays with the user", setOf("a"), files.keys)
        }

    @Test
    fun `a file that is something else is not opened`() =
        runTest {
            files["photo"] = ByteArrayOutputStream().apply { write(ByteArray(500) { 7 }) }
            assertEquals(OpenedBackup.NotABackup, repository().open("photo"))
            isGone = true
            assertEquals(OpenedBackup.CannotOpen, repository().open("photo"))
        }

    private suspend fun PooledConnection.count(table: String) =
        usePrepared("SELECT COUNT(*) FROM `$table`") {
            it.step()
            it.getLong(0)
        }

    private fun TestScope.settings() =
        PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.root.resolve("s.preferences_pb") }

    private fun TestScope.repository(settings: DataStore<Preferences> = settings()) =
        FileBackupRepository(
            database = db,
            restorer = BackupRestorer(context, db),
            updateExercises = { exerciseUpdates++ },
            writer = BackupWriter(db, appVersion = "0.0.1", clock = Clock.fixed(Now, ZoneOffset.UTC)),
            documents = documents,
            settings = settings,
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

            override fun read(uri: String): InputStream {
                if (isGone) throw IOException("Gone")
                return files.getValue(uri).toByteArray().inputStream()
            }

            override fun delete(uri: String) {
                files -= uri
            }
        }
}
