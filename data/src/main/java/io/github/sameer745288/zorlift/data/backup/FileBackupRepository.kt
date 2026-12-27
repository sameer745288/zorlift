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
import androidx.datastore.preferences.preferencesDataStore
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.backup.BackupRepository
import io.github.sameer745288.zorlift.domain.backup.SavedBackup
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant

private val Context.settings by preferencesDataStore("settings")

/** The places where a backup can be kept, such as the files on the phone. */
internal interface Documents {
    @Throws(IOException::class)
    fun write(uri: String): OutputStream

    @Throws(IOException::class)
    fun read(uri: String): InputStream

    fun delete(uri: String)
}

class FileBackupRepository internal constructor(
    private val writer: BackupWriter,
    private val documents: Documents,
    private val settings: DataStore<Preferences>,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : BackupRepository {
    constructor(context: Context, writer: BackupWriter) : this(
        writer = writer,
        documents = PickedDocuments(context.contentResolver),
        settings = context.settings,
    )

    override val lastBackup: Flow<Instant?> = settings.data.map { it[LastBackup]?.let(Instant::ofEpochMilli) }

    override suspend fun save(destination: String): SavedBackup? =
        withContext(dispatcher) {
            val backup = writeAndCheck(destination)
            if (backup == null) {
                documents.delete(destination)
            } else {
                settings.edit { it[LastBackup] = backup.manifest.createdAt }
            }
            backup?.toSaved()
        }

    /** Some places report a full disk only by losing the end of the file. */
    private suspend fun writeAndCheck(destination: String): BackupResult.Good? =
        try {
            val manifest = writer.write(documents.write(destination))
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

private fun BackupResult.Good.toSaved() =
    SavedBackup(
        workouts = tables.getValue("workout_session").count { it["ended_at"] != JsonNull },
        weighIns = tables.getValue("body_measurement").count { it["kind"] == JsonPrimitive("WEIGHT") },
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
