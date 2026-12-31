package io.github.sameer745288.zorlift.data.backup

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipInputStream

sealed interface BackupResult {
    /** Every checksum and row count matches the manifest. */
    data class Good(
        val manifest: BackupManifest,
        val tables: BackupTables,
        /** Null in a backup from before there were settings. */
        val settings: JsonObject? = null,
    ) : BackupResult

    /** Made by a newer Zorlift. The app has to be updated first. */
    data object TooNew : BackupResult

    data object Damaged : BackupResult

    data object NotABackup : BackupResult
}

/**
 * Reads and checks a whole backup without touching the database.
 * The file may come from anywhere, so nothing in it is trusted: not its size, its paths or its counts.
 */
class BackupReader(
    private val databaseVersion: Int,
    private val maxBytes: Int = 128 * 1024 * 1024,
) {
    fun read(input: InputStream): BackupResult {
        val files =
            try {
                unzip(input)
            } catch (_: IOException) {
                return BackupResult.Damaged
            } catch (_: IllegalArgumentException) {
                // ZipInputStream throws this for a name that is not valid text.
                return BackupResult.Damaged
            }
        val manifest = files[MANIFEST_PATH] ?: return BackupResult.NotABackup
        return try {
            check(BackupJson.decodeFromString<BackupManifest>(manifest.readText()), files)
        } catch (_: SerializationException) {
            BackupResult.Damaged
        }
    }

    private fun check(
        manifest: BackupManifest,
        files: Map<String, PackedFile>,
    ): BackupResult {
        if (manifest.formatVersion > BACKUP_FORMAT_VERSION || manifest.databaseVersion > databaseVersion) {
            return BackupResult.TooNew
        }
        val tables =
            manifest.files.associate { file ->
                val table = TablePath.matchEntire(file.path)?.groupValues?.get(1) ?: return BackupResult.Damaged
                val packed = files[file.path] ?: return BackupResult.Damaged
                if (packed.sha256 != file.sha256) return BackupResult.Damaged
                if (packed.rows().asSequence().count() != file.rows) return BackupResult.Damaged
                table to PackedRows(packed, file.rows)
            }
        val settings =
            manifest.settingsSha256?.let { sha256 ->
                val packed = files[SETTINGS_PATH] ?: return BackupResult.Damaged
                if (packed.sha256 != sha256) return BackupResult.Damaged
                BackupJson.decodeFromString<JsonObject>(packed.readText())
            }
        return BackupResult.Good(manifest, tables, settings)
    }

    /** Keeps the files in memory, so a path inside the ZIP can never point to a place on the phone. */
    private fun unzip(input: InputStream): Map<String, PackedFile> {
        var room = maxBytes
        return buildMap {
            ZipInputStream(input).use { zip ->
                generateSequence { zip.nextEntry }.forEach { entry ->
                    if (size == MAX_FILES || entry.name in this) throw IOException("Not a file that Zorlift wrote")
                    put(entry.name, packFile { room -= zip.copyAtMost(room, it) })
                }
            }
        }
    }

    /** Returns how many bytes there were. */
    private fun InputStream.copyAtMost(
        limit: Int,
        out: OutputStream,
    ): Int {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var copied = 0
        while (true) {
            val count = read(buffer)
            if (count < 0) return copied
            copied += count
            if (copied > limit) throw IOException("The backup is larger than $maxBytes bytes")
            out.write(buffer, 0, count)
        }
    }

    private companion object {
        const val MAX_FILES = 100
        val TablePath = Regex("training/([a-z_]+)\\.json")
    }
}
