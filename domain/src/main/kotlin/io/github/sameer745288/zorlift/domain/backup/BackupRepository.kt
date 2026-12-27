package io.github.sameer745288.zorlift.domain.backup

import kotlinx.coroutines.flow.Flow
import java.time.Instant

data class SavedBackup(
    val workouts: Int,
    val weighIns: Int,
)

interface BackupRepository {
    /** Null when there has never been one. */
    val lastBackup: Flow<Instant?>

    /**
     * Writes everything to [destination], which the user picked, and reads it back to be sure that it can be restored.
     * Returns null when that did not work. No half-written file stays behind then.
     */
    suspend fun save(destination: String): SavedBackup?
}
