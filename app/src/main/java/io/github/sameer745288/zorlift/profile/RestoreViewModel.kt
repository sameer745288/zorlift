package io.github.sameer745288.zorlift.profile

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.backup.BackupCounts
import io.github.sameer745288.zorlift.domain.backup.BackupRepository
import io.github.sameer745288.zorlift.domain.backup.OpenedBackup
import io.github.sameer745288.zorlift.domain.backup.RestoreProgress
import io.github.sameer745288.zorlift.domain.backup.RestoreResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicReference

sealed interface RestoreState {
    data object Opening : RestoreState

    data class Restoring(
        val createdAt: LocalDate,
        val today: LocalDate,
        val total: BackupCounts,
        val progress: RestoreProgress,
        /** False during the last step, which swaps the data in one go. */
        val canCancel: Boolean,
    ) : RestoreState

    data class Restored(
        val counts: BackupCounts,
    ) : RestoreState

    data class NotRestored(
        val problem: RestoreProblem,
    ) : RestoreState
}

enum class RestoreProblem { NOT_A_BACKUP, DAMAGED, TOO_NEW, CANNOT_OPEN, NOT_SAVED }

@HiltViewModel(assistedFactory = RestoreViewModel.Factory::class)
class RestoreViewModel
    @AssistedInject
    constructor(
        @Assisted private val source: String,
        private val backups: BackupRepository,
        private val clock: Clock,
        private val saved: SavedStateHandle,
    ) : ViewModel() {
        private enum class Step { CAN_CANCEL, CANCELLED, REPLACING }

        /** Cancelling and the last step can come at the same moment. Only one of them wins. */
        private val step = AtomicReference(Step.CAN_CANCEL)
        private val mutableState = MutableStateFlow<RestoreState>(RestoreState.Opening)
        private var job: Job? = null

        val state: StateFlow<RestoreState> = mutableState.asStateFlow()

        init {
            // Android may close the app behind this screen. That must not restore a second time.
            val done = saved.get<IntArray>(DONE)
            if (done == null) {
                job = viewModelScope.launch { restore() }
            } else {
                mutableState.value = RestoreState.Restored(BackupCounts(done[0], done[1], done[2]))
            }
        }

        /** Returns false when it is too late, because the data is being swapped. */
        fun cancel(): Boolean {
            if (mutableState.value !is RestoreState.Restoring) return true
            if (!step.compareAndSet(Step.CAN_CANCEL, Step.CANCELLED)) return false
            job?.cancel()
            return true
        }

        private suspend fun restore() {
            when (val backup = backups.open(source)) {
                is OpenedBackup.Ready -> restore(backup)
                OpenedBackup.NotABackup -> fail(RestoreProblem.NOT_A_BACKUP)
                OpenedBackup.Damaged -> fail(RestoreProblem.DAMAGED)
                OpenedBackup.TooNew -> fail(RestoreProblem.TOO_NEW)
                OpenedBackup.CannotOpen -> fail(RestoreProblem.CANNOT_OPEN)
            }
        }

        private suspend fun restore(backup: OpenedBackup.Ready) {
            var restoring =
                RestoreState.Restoring(
                    createdAt = backup.createdAt.localDate(),
                    today = clock.instant().localDate(),
                    total = backup.counts,
                    progress = RestoreProgress(percent = 0, done = BackupCounts()),
                    canCancel = true,
                )
            mutableState.value = restoring
            val result =
                backups.restore(
                    backup = backup,
                    onProgress = {
                        restoring = restoring.copy(progress = it)
                        mutableState.value = restoring
                    },
                    mayReplace = {
                        val mayReplace = step.compareAndSet(Step.CAN_CANCEL, Step.REPLACING)
                        if (mayReplace) {
                            restoring = restoring.copy(canCancel = false)
                            mutableState.value = restoring
                        }
                        mayReplace
                    },
                )
            when (result) {
                RestoreResult.Done -> {
                    saved[DONE] = backup.counts.run { intArrayOf(workouts, routines, weighIns) }
                    mutableState.value = RestoreState.Restored(backup.counts)
                }

                RestoreResult.Damaged -> {
                    fail(RestoreProblem.DAMAGED)
                }

                RestoreResult.CouldNotSave -> {
                    fail(RestoreProblem.NOT_SAVED)
                }

                // The screen is already closed.
                RestoreResult.Cancelled -> {}
            }
        }

        private fun fail(problem: RestoreProblem) {
            mutableState.value = RestoreState.NotRestored(problem)
        }

        @AssistedFactory
        interface Factory {
            fun create(source: String): RestoreViewModel
        }

        private companion object {
            const val DONE = "done"
        }
    }
