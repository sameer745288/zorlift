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
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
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
    suspend fun write(output: OutputStream): BackupManifest {
        var databaseVersion = 0
        val tables =
            database.useReaderConnection { connection ->
                connection.withTransaction(Transactor.SQLiteTransactionType.DEFERRED) {
                    databaseVersion = databaseVersion()
                    tableNames().associateWith { rows(it) }
                }
            }
        val contents = tables.map { (table, rows) -> "training/$table.json" to rows.toString().toByteArray() }
        val manifest =
            BackupManifest(
                formatVersion = BACKUP_FORMAT_VERSION,
                databaseVersion = databaseVersion,
                appVersion = appVersion,
                createdAt = clock.millis(),
                files =
                    contents.zip(tables.values) { (path, bytes), rows ->
                        BackupFile(path = path, rows = rows.size, sha256 = bytes.sha256())
                    },
            )

        ZipOutputStream(output).use { zip ->
            zip.add(MANIFEST_PATH, BackupJson.encodeToString(manifest).toByteArray())
            contents.forEach { (path, bytes) -> zip.add(path, bytes) }
        }
        return manifest
    }

    private fun ZipOutputStream.add(
        path: String,
        bytes: ByteArray,
    ) {
        putNextEntry(ZipEntry(path))
        write(bytes)
        closeEntry()
    }
}

/** Asked from the database itself, so that a new table can never be forgotten. */
private suspend fun PooledConnection.tableNames(): List<String> =
    usePrepared(
        """
        SELECT name FROM sqlite_master
        WHERE type = 'table' AND name NOT LIKE 'sqlite\_%' ESCAPE '\'
            AND name NOT IN ('room_master_table', 'android_metadata')
        ORDER BY name
        """,
    ) { statement ->
        buildList { while (statement.step()) add(statement.getText(0)) }
    }

private suspend fun PooledConnection.rows(table: String): JsonArray =
    usePrepared("SELECT * FROM `$table`") { statement ->
        val columns = statement.getColumnNames()
        JsonArray(
            buildList {
                while (statement.step()) {
                    add(JsonObject(columns.withIndex().associate { (index, name) -> name to statement.json(index) }))
                }
            },
        )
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
