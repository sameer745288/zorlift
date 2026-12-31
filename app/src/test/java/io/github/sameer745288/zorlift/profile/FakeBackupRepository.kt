package io.github.sameer745288.zorlift.profile

import io.github.sameer745288.zorlift.domain.backup.BackupContent
import io.github.sameer745288.zorlift.domain.backup.BackupCounts
import io.github.sameer745288.zorlift.domain.backup.BackupRepository
import io.github.sameer745288.zorlift.domain.backup.OpenedBackup
import io.github.sameer745288.zorlift.domain.backup.RestoreProgress
import io.github.sameer745288.zorlift.domain.backup.RestoreResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.Instant

/** Saving and restoring wait until the test completes them. */
class FakeBackupRepository : BackupRepository {
    override val lastBackup = MutableStateFlow<Instant?>(null)

    var onPhone = BackupCounts()
    var file: OpenedBackup = OpenedBackup.NotABackup
    val destinations = mutableListOf<String>()
    var saving = CompletableDeferred<BackupCounts?>()

    /** The work before anything is replaced. */
    var trying = CompletableDeferred<Unit>()
    var replacing = CompletableDeferred<Unit>()
    var result = RestoreResult.Done
    var restores = 0

    override suspend fun counts() = onPhone

    override suspend fun save(destination: String): BackupCounts? {
        destinations += destination
        return saving.await()
    }

    override suspend fun open(source: String) = file

    override suspend fun restore(
        backup: OpenedBackup.Ready,
        onProgress: (RestoreProgress) -> Unit,
        mayReplace: () -> Boolean,
    ): RestoreResult {
        restores++
        onProgress(RestoreProgress(percent = 50, done = BackupCounts()))
        trying.await()
        if (!mayReplace()) return RestoreResult.Cancelled
        onProgress(RestoreProgress(percent = 75, done = BackupCounts(workouts = 1)))
        replacing.await()
        if (result == RestoreResult.Done) onPhone = backup.counts
        return result
    }

    var deleting = CompletableDeferred<Boolean>()

    override suspend fun deleteEverything(): Boolean = deleting.await().also { if (it) onPhone = BackupCounts() }

    companion object {
        val Backup =
            OpenedBackup.Ready(
                createdAt = Instant.parse("2026-12-20T12:00:00Z"),
                counts = BackupCounts(workouts = 38, routines = 3, weighIns = 30),
                content = object : BackupContent {},
            )
    }
}
