package io.github.sameer745288.zorlift.data.backup

import android.content.Context
import android.database.SQLException
import androidx.room3.PooledConnection
import androidx.room3.Transactor
import androidx.room3.executeSQL
import androidx.room3.useReaderConnection
import androidx.room3.useWriterConnection
import io.github.sameer745288.zorlift.data.database.EveryRowDao
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import java.time.DateTimeException

enum class RestoreResult {
    Done,

    /** The backup holds something the app cannot use. Nothing was changed. */
    Damaged,

    /** The phone could not save it, for example because it is full. Nothing was changed. */
    CouldNotSave,
}

class BackupRestorer(
    private val context: Context,
    private val database: ZorliftDatabase,
) {
    /**
     * Replaces everything in the database with [backup], or changes nothing at all.
     * The backup is tried out in a separate database first.
     */
    suspend fun restore(backup: BackupResult.Good): RestoreResult {
        val tables = backup.tables.upgradedFrom(backup.manifest.databaseVersion)
        if (!canBeUsed(tables)) return RestoreResult.Damaged
        try {
            database.replaceEverythingWith(tables)
        } catch (_: SQLException) {
            return RestoreResult.CouldNotSave
        }
        database.invalidationTracker.refreshAsync()
        return RestoreResult.Done
    }

    private suspend fun canBeUsed(tables: BackupTables): Boolean {
        val trial = ZorliftDatabase.inMemory(context)
        return try {
            val names = trial.useReaderConnection { it.tableNames() }
            if (tables.keys != names.toSet()) return false
            trial.replaceEverythingWith(tables)
            names.forEach { ReadTable.getValue(it)(trial.everyRow()) }
            trial.everyRow().makesSense()
        } catch (_: SQLException) {
            false
        } catch (_: IllegalArgumentException) {
            // A row that does not fit its table, or a name that the app does not know.
            false
        } catch (_: DateTimeException) {
            false
        } finally {
            trial.close()
        }
    }
}

/** One transaction, so that a crash or a full disk in the middle leaves the old data in place. */
private suspend fun ZorliftDatabase.replaceEverythingWith(tables: BackupTables) =
    useWriterConnection { connection ->
        connection.withTransaction(Transactor.SQLiteTransactionType.IMMEDIATE) { replaceEverythingWith(tables) }
    }

private suspend fun PooledConnection.replaceEverythingWith(tables: BackupTables) {
    val order = tablesParentsFirst()
    // An exercise can be a copy of one further down the list. This checks such links at the end.
    executeSQL("PRAGMA defer_foreign_keys = ON")
    order.reversed().forEach { executeSQL("DELETE FROM `$it`") }
    order.forEach { insertAll(it, tables.getValue(it)) }
}

/** Reading fails on an unknown name or a date that does not exist. A new table has to be added here. */
private val ReadTable: Map<String, suspend (EveryRowDao) -> Unit> =
    mapOf(
        "body_measurement" to { it.measurements() },
        "exercise" to { it.exercises() },
        "exercise_muscle" to { it.exerciseMuscles() },
        "exercise_need" to { it.exerciseNeeds() },
        "owned_equipment" to { it.ownedEquipment() },
        "routine" to { it.routines() },
        "routine_exercise" to { it.routineExercises() },
        "session_exercise" to { it.sessionExercises() },
        "set_entry" to { it.sets() },
        "workout_session" to { it.sessions() },
    )

/** Only what can never be true. A backup that Zorlift made must always pass. */
private suspend fun EveryRowDao.makesSense(): Boolean {
    val sets =
        sets().all { set ->
            listOf(set.weightGrams, set.reps, set.seconds, set.bodyweightGrams).all { it == null || it >= 0 } &&
                (set.repsLeft == null || set.repsLeft in 0..3)
        }
    val targets =
        routineExercises().all { it.sets >= 0 && it.restSeconds >= 0 } &&
            sessionExercises().all { it.sets >= 0 && it.restSeconds >= 0 }
    return sets && targets && measurements().all { it.value >= 0 }
}
