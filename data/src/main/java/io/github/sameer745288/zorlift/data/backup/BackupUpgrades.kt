package io.github.sameer745288.zorlift.data.backup

import kotlinx.serialization.json.JsonObject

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
    )
