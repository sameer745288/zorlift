package io.github.sameer745288.zorlift.data.backup

import android.content.ContentResolver
import android.content.Context
import android.database.SQLException
import android.net.Uri
import android.provider.DocumentsContract
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.data.settings.forBackup
import io.github.sameer745288.zorlift.data.settings.readable
import io.github.sameer745288.zorlift.data.settings.restoreFrom
import io.github.sameer745288.zorlift.data.settings.settings
import io.github.sameer745288.zorlift.domain.backup.BackupContent
import io.github.sameer745288.zorlift.domain.backup.BackupCounts
import io.github.sameer745288.zorlift.domain.backup.BackupRepository
import io.github.sameer745288.zorlift.domain.backup.OpenedBackup
import io.github.sameer745288.zorlift.domain.backup.RestoreProgress
import io.github.sameer745288.zorlift.domain.backup.RestoreResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant

/** The places where a backup can be kept, such as the files on the phone. */
internal interface Documents {
    @Throws(IOException::class)
    fun write(uri: String): OutputStream

    @Throws(IOException::class)
    fun read(uri: String): InputStream

    fun delete(uri: String)
}

class FileBackupRepository internal constructor(
    private val database: ZorliftDatabase,
    private val writer: BackupWriter,
    private val restorer: BackupRestorer,
    /** A backup brings the exercises of its own time. */
    private val updateExercises: suspend () -> Unit,
    private val documents: Documents,
    private val settings: DataStore<Preferences>,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : BackupRepository {
    constructor(
        context: Context,
        database: ZorliftDatabase,
        writer: BackupWriter,
        updateExercises: suspend () -> Unit,
    ) : this(
        database = database,
        writer = writer,
        restorer = BackupRestorer(context, database),
        updateExercises = updateExercises,
        documents = PickedDocuments(context.contentResolver),
        settings = context.settings,
    )

    override val lastBackup: Flow<Instant?> = settings.readable.map { it[LastBackup]?.let(Instant::ofEpochMilli) }

    override suspend fun counts(): BackupCounts =
        database.everyRow().counts().let { BackupCounts(it.workouts, it.routines, it.weighIns) }

    override suspend fun save(destination: String): BackupCounts? =
        withContext(dispatcher) {
            val backup = writeAndCheck(destination)
            if (backup == null) {
                documents.delete(destination)
            } else {
                settings.edit { it[LastBackup] = backup.manifest.createdAt }
            }
            backup?.tables?.counts()
        }

    override suspend fun open(source: String): OpenedBackup =
        withContext(dispatcher) {
            try {
                when (val result = BackupReader(ZorliftDatabase.VERSION).read(documents.read(source))) {
                    is BackupResult.Good -> {
                        OpenedBackup.Ready(
                            createdAt = Instant.ofEpochMilli(result.manifest.createdAt),
                            counts = result.tables.counts(),
                            content = CheckedContent(result),
                        )
                    }

                    BackupResult.TooNew -> {
                        OpenedBackup.TooNew
                    }

                    BackupResult.Damaged -> {
                        OpenedBackup.Damaged
                    }

                    BackupResult.NotABackup -> {
                        OpenedBackup.NotABackup
                    }
                }
            } catch (_: IOException) {
                OpenedBackup.CannotOpen
            } catch (_: SecurityException) {
                OpenedBackup.CannotOpen
            }
        }

    override suspend fun restore(
        backup: OpenedBackup.Ready,
        onProgress: (RestoreProgress) -> Unit,
        mayReplace: () -> Boolean,
    ): RestoreResult =
        withContext(dispatcher) {
            val file = (backup.content as CheckedContent).file
            val total = file.tables.values.sumOf { it.size }
            var tried = 0
            val workouts = WorkoutCounter(file.tables)
            var done = BackupCounts()
            val result =
                restorer.restore(
                    backup = file,
                    onTried = { table, rows ->
                        tried += rows.size
                        done += mapOf(table to rows).counts().copy(workouts = workouts.complete(table, rows))
                        onProgress(RestoreProgress(percent = tried * 100 / total, done = done))
                    },
                    mayReplace = mayReplace,
                )
            if (result == RestoreResult.Done) withContext(NonCancellable) { finishRestoring(file) }
            result
        }

    /** The data is already back, so a failure here must not look like a failed restore. */
    private suspend fun finishRestoring(file: BackupResult.Good) {
        try {
            settings.edit { current ->
                current[LastBackup] = file.manifest.createdAt
                file.settings?.let(current::restoreFrom)
            }
        } catch (_: IOException) {
            // The settings and the date of the last backup stay as they were.
        }
        try {
            updateExercises()
        } catch (_: SQLException) {
            // The exercises are tried again when they are read.
        }
    }

    override suspend fun deleteEverything(): Boolean =
        withContext(dispatcher + NonCancellable) {
            try {
                database.deleteEverything()
                settings.edit { it.clear() }
                updateExercises()
                true
            } catch (_: SQLException) {
                false
            } catch (_: IOException) {
                false
            }
        }

    /** Some places report a full disk only by losing the end of the file. */
    private suspend fun writeAndCheck(destination: String): BackupResult.Good? =
        try {
            val manifest = writer.write(documents.write(destination), settings.readable.first().forBackup())
            val result = BackupReader(ZorliftDatabase.VERSION).read(documents.read(destination))
            (result as? BackupResult.Good)?.takeIf { it.manifest == manifest }
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            // The place is no longer there, for example after its app was removed.
            null
        } catch (_: SQLException) {
            null
        }

    private companion object {
        val LastBackup = longPreferencesKey("last_backup")
    }
}

private class CheckedContent(
    val file: BackupResult.Good,
) : BackupContent

/** A workout comes before its sets in a backup. It only counts once all of them are there. */
private class WorkoutCounter(
    tables: BackupTables,
) {
    private val workoutOf = tables["session_exercise"].orEmpty().associate { it["id"] to it["session_id"] }
    private val setsLeft =
        tables["set_entry"]
            .orEmpty()
            .groupingBy(::workout)
            .eachCount()
            .toMutableMap()
    private val finished =
        tables["workout_session"]
            .orEmpty()
            .filter { it["ended_at"] != JsonNull }
            .map { it["id"] }
            .toSet()

    /** How many workouts these rows complete. */
    fun complete(
        table: String,
        rows: List<JsonObject>,
    ): Int =
        when (table) {
            "workout_session" -> rows.count { it["id"] in finished && it["id"] !in setsLeft }
            "set_entry" -> rows.count { setsLeft.merge(workout(it), -1, Int::plus) == 0 && workout(it) in finished }
            else -> 0
        }

    private fun workout(set: JsonObject) = workoutOf[set["session_exercise_id"]]
}

/** An old backup may not have every table yet. */
private fun BackupTables.counts() =
    BackupCounts(
        workouts = this["workout_session"].orEmpty().count { it["ended_at"] != JsonNull },
        routines = this["routine"].orEmpty().count { it["archived_at"] == JsonNull },
        weighIns = this["body_measurement"].orEmpty().count { it["kind"] == JsonPrimitive("WEIGHT") },
    )

private class PickedDocuments(
    private val resolver: ContentResolver,
) : Documents {
    /** Cuts off what is left of a longer file with the same name. */
    override fun write(uri: String): OutputStream =
        resolver.openOutputStream(Uri.parse(uri), "wt") ?: throw IOException("Cannot write $uri")

    override fun read(uri: String): InputStream =
        resolver.openInputStream(Uri.parse(uri)) ?: throw IOException("Cannot read $uri")

    override fun delete(uri: String) {
        try {
            DocumentsContract.deleteDocument(resolver, Uri.parse(uri))
        } catch (_: Exception) {
            // Not every place can delete. The user has already been told that there is no backup.
        }
    }
}
