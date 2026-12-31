package io.github.sameer745288.zorlift.data.backup

import androidx.room3.PooledConnection
import androidx.room3.Transactor
import androidx.room3.useReaderConnection
import androidx.sqlite.SQLITE_DATA_FLOAT
import androidx.sqlite.SQLITE_DATA_INTEGER
import androidx.sqlite.SQLITE_DATA_NULL
import androidx.sqlite.SQLITE_DATA_TEXT
import androidx.sqlite.SQLiteStatement
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.InputStream
import java.io.OutputStream
import java.time.Clock
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupWriter(
    private val database: ZorliftDatabase,
    private val appVersion: String,
    private val clock: Clock,
) {
    /** Writes every table to [output] as one moment in time, then closes it. */
    suspend fun write(
        output: OutputStream,
        settings: JsonObject,
    ): BackupManifest {
        var databaseVersion = 0
        val tables =
            database.useReaderConnection { connection ->
                connection.withTransaction(Transactor.SQLiteTransactionType.DEFERRED) {
                    databaseVersion = databaseVersion()
                    tableNames().associateWith { pack(it) }
                }
            }
        val settingsBytes = settings.toString().toByteArray()
        val manifest =
            BackupManifest(
                formatVersion = BACKUP_FORMAT_VERSION,
                databaseVersion = databaseVersion,
                appVersion = appVersion,
                createdAt = clock.millis(),
                files =
                    tables.map { (table, packed) ->
                        BackupFile(path = table.path, rows = packed.rows, sha256 = packed.file.sha256)
                    },
                settingsSha256 = settingsBytes.sha256(),
            )

        ZipOutputStream(output).use { zip ->
            zip.add(MANIFEST_PATH, BackupJson.encodeToString(manifest).toByteArray().inputStream())
            zip.add(SETTINGS_PATH, settingsBytes.inputStream())
            tables.forEach { (table, packed) -> zip.add(table.path, packed.file.open()) }
        }
        return manifest
    }

    private fun ZipOutputStream.add(
        path: String,
        content: InputStream,
    ) {
        putNextEntry(ZipEntry(path))
        content.use { it.copyTo(this) }
        closeEntry()
    }
}

private val String.path: String get() = "training/$this.json"

private class PackedTable(
    val file: PackedFile,
    val rows: Int,
)

/** Goes from the database into the packed file row by row, because a whole table can be too much for the memory. */
private suspend fun PooledConnection.pack(table: String): PackedTable =
    usePrepared("SELECT * FROM `$table`") { statement ->
        val columns = statement.getColumnNames()
        var rows = 0
        val file =
            packFile { out ->
                out.write("[".toByteArray())
                while (statement.step()) {
                    val row =
                        JsonObject(
                            columns.withIndex().associate { (index, name) ->
                                name to statement.json(index)
                            },
                        )
                    if (rows > 0) out.write(",".toByteArray())
                    out.write(row.toString().toByteArray())
                    rows++
                }
                out.write("]".toByteArray())
            }
        PackedTable(file, rows)
    }

private fun SQLiteStatement.json(column: Int): JsonElement =
    when (val type = getColumnType(column)) {
        SQLITE_DATA_NULL -> JsonNull
        SQLITE_DATA_INTEGER -> JsonPrimitive(getLong(column))
        SQLITE_DATA_FLOAT -> JsonPrimitive(getDouble(column))
        SQLITE_DATA_TEXT -> JsonPrimitive(getText(column))
        else -> error("Column ${getColumnName(column)} has type $type, which a backup cannot hold")
    }

private suspend fun PooledConnection.databaseVersion(): Int =
    usePrepared("PRAGMA user_version") { statement ->
        check(statement.step()) { "The database has no version" }
        statement.getLong(0).toInt()
    }
