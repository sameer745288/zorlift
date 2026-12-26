package io.github.sameer745288.zorlift.data.backup

import androidx.room3.PooledConnection
import androidx.sqlite.SQLiteStatement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

/** Asked from the database itself, so that a new table can never be forgotten. */
internal suspend fun PooledConnection.tableNames(): List<String> =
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

/** A table comes after every table that it points to. Insert in this order and delete in reverse. */
internal suspend fun PooledConnection.tablesParentsFirst(): List<String> {
    val parents = tableNames().associateWith { parentsOf(it) }
    val ordered = linkedSetOf<String>()

    fun add(table: String) {
        if (table in ordered) return
        parents.getValue(table).forEach(::add)
        ordered += table
    }
    parents.keys.forEach(::add)
    return ordered.toList()
}

private suspend fun PooledConnection.parentsOf(table: String): Set<String> =
    usePrepared("SELECT DISTINCT \"table\" FROM pragma_foreign_key_list('$table')") { statement ->
        buildSet { while (statement.step()) add(statement.getText(0)) } - table
    }

/** Column names with their declared type, such as INTEGER or TEXT. */
private suspend fun PooledConnection.columnsOf(table: String): Map<String, String> =
    usePrepared("SELECT name, type FROM pragma_table_info('$table')") { statement ->
        buildMap { while (statement.step()) put(statement.getText(0), statement.getText(1)) }
    }

/** Throws [IllegalArgumentException] if a row does not fit the table exactly. */
internal suspend fun PooledConnection.insertAll(
    table: String,
    rows: List<JsonObject>,
) {
    if (rows.isEmpty()) return
    val columns = columnsOf(table)
    val names = columns.keys.joinToString { "`$it`" }
    val places = columns.keys.joinToString { "?" }
    usePrepared("INSERT INTO `$table` ($names) VALUES ($places)") { statement ->
        rows.forEach { row ->
            require(row.keys == columns.keys) { "A row of $table has other columns" }
            columns.entries.forEachIndexed { index, (name, type) ->
                val value = row.getValue(name)
                require(value is JsonPrimitive) { "$table.$name is not a single value" }
                statement.bind(index + 1, value, type)
            }
            statement.step()
            statement.reset()
        }
    }
}

private fun SQLiteStatement.bind(
    index: Int,
    value: JsonPrimitive,
    type: String,
) {
    val number = value.longOrNull
    when {
        value is JsonNull -> bindNull(index)
        type == "TEXT" && value.isString -> bindText(index, value.content)
        type == "INTEGER" && !value.isString && number != null -> bindLong(index, number)
        else -> throw IllegalArgumentException("Column $index does not hold $type")
    }
}
