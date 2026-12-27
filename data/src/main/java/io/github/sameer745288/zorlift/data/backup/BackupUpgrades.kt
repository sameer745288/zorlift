package io.github.sameer745288.zorlift.data.backup

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal typealias BackupTables = Map<String, List<JsonObject>>

/**
 * Turns the tables of an older backup into those of the current database, one version at a time.
 * Every database migration needs its step here.
 */
internal fun BackupTables.upgradedFrom(version: Int): BackupTables =
    Upgrades
        .filterKeys { it >= version }
        .toSortedMap()
        .values
        .fold(this) { tables, upgrade -> upgrade(tables) }

/** The key is the version that the step starts from. */
internal val Upgrades: Map<Int, (BackupTables) -> BackupTables> =
    mapOf(
        1 to
            { tables ->
                tables +
                    listOf("workout_session", "session_exercise", "set_entry").associateWith { emptyList() }
            },
        2 to
            { tables ->
                tables
                    .withColumns("exercise", "needs_text" to JsonNull, "position" to JsonPrimitive(0))
                    .withColumns("exercise_muscle", "position" to JsonPrimitive(0))
            },
        3 to { tables -> tables + listOf("plan", "plan_day", "plan_change").associateWith { emptyList() } },
    )

private fun BackupTables.withColumns(
    table: String,
    vararg columns: Pair<String, JsonElement>,
): BackupTables = this + (table to getValue(table).map { JsonObject(it + columns) })
