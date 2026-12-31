package io.github.sameer745288.zorlift.domain.backup

import kotlinx.coroutines.flow.Flow
import java.time.Instant

/** What a person would miss, on this phone or in a backup. */
data class BackupCounts(
    /** Finished ones. */
    val workouts: Int = 0,
    val routines: Int = 0,
    val weighIns: Int = 0,
) {
    val isEmpty: Boolean get() = workouts == 0 && routines == 0 && weighIns == 0

    operator fun plus(other: BackupCounts) =
        BackupCounts(workouts + other.workouts, routines + other.routines, weighIns + other.weighIns)
}

/** The checked content of a backup file. */
interface BackupContent

sealed interface OpenedBackup {
    data class Ready(
        val createdAt: Instant,
        val counts: BackupCounts,
        val content: BackupContent,
    ) : OpenedBackup

    /** Made by a newer Zorlift. The app has to be updated first. */
    data object TooNew : OpenedBackup

    data object Damaged : OpenedBackup

    data object NotABackup : OpenedBackup

    /** The place it is in did not give it, for example because the phone is offline. */
    data object CannotOpen : OpenedBackup
}

data class RestoreProgress(
    val percent: Int,
    /** Written, not only tried out. */
    val done: BackupCounts,
)

/** Only after [Done] is anything on the phone different. */
enum class RestoreResult { Done, Cancelled, Damaged, CouldNotSave }

interface BackupRepository {
    /** Null when there has never been one. */
    val lastBackup: Flow<Instant?>

    /** What is on this phone now. */
    suspend fun counts(): BackupCounts

    /**
     * Writes everything to [destination], which the user picked, and reads it back to be sure that it can be restored.
     * Returns null when that did not work. No half-written file stays behind then.
     */
    suspend fun save(destination: String): BackupCounts?

    /** Reads and checks a file that the user picked. Changes nothing. */
    suspend fun open(source: String): OpenedBackup

    /**
     * Tries [backup] out first, which is when it can be cancelled.
     * Then it asks [mayReplace] once and replaces everything in one step. Each of the two is half of the way.
     */
    suspend fun restore(
        backup: OpenedBackup.Ready,
        onProgress: (RestoreProgress) -> Unit,
        mayReplace: () -> Boolean,
    ): RestoreResult

    /**
     * Leaves the app as it was on the first day. Files that the user saved elsewhere stay.
     * Returns false when something is still there. It can be tried again then.
     */
    suspend fun deleteEverything(): Boolean
}
