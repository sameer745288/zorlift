package io.github.sameer745288.zorlift.body

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.body.BodyEntry
import io.github.sameer745288.zorlift.domain.body.BodyRepository
import io.github.sameer745288.zorlift.domain.body.MeasurementChange
import io.github.sameer745288.zorlift.domain.body.MeasurementKind
import io.github.sameer745288.zorlift.domain.body.WeightTrend
import io.github.sameer745288.zorlift.domain.body.measurementChanges
import io.github.sameer745288.zorlift.domain.body.weightTrend
import io.github.sameer745288.zorlift.domain.settings.Units
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.Serializable
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class BodyState(
    val weight: WeightTrend?,
    val measurements: List<MeasurementChange>,
    val today: LocalDate,
    /** Null while everything is shown. */
    val adding: Adding?,
    /** What can still be put back. */
    val deleted: BodyEntry?,
    val saveFailed: Boolean,
)

data class Adding(
    val draft: EntryDraft,
    /** Null when nothing was ever saved, and the user did not choose a number yet. */
    val value: Int?,
    /** The latest of this kind before the chosen day. */
    val before: BodyEntry?,
    /** What the chosen day already has. Saving replaces it. */
    val sameDay: BodyEntry?,
) {
    val canSave: Boolean get() = value != null && value > 0
}

/** What is on screen and not saved yet. It survives the app being closed by Android. */
data class EntryDraft(
    val kind: MeasurementKind,
    val date: LocalDate,
    /** Null until the user changes the number. */
    val value: Int? = null,
) : Serializable

@HiltViewModel
class BodyViewModel
    @Inject
    constructor(
        private val body: BodyRepository,
        private val clock: Clock,
        private val saved: SavedStateHandle,
    ) : ViewModel() {
        private val deleted = MutableStateFlow<BodyEntry?>(null)
        private val saveFailed = MutableStateFlow(false)
        private var isSaving = false

        /** Null until the entries have been read. */
        val state: StateFlow<BodyState?> =
            combine(
                body.entries,
                saved.getStateFlow<EntryDraft?>(DRAFT, null),
                deleted,
                saveFailed,
            ) { entries, draft, deleted, failed ->
                val today = today()
                BodyState(
                    weight = entries.weightTrend(today),
                    measurements = entries.measurementChanges(),
                    today = today,
                    adding = draft?.let(entries::adding),
                    deleted = deleted,
                    saveFailed = failed,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        fun add() {
            saveFailed.value = false
            saved[DRAFT] = EntryDraft(MeasurementKind.WEIGHT, today())
        }

        /** The number belongs to the kind, so another kind starts with its own. */
        fun changeKind(kind: MeasurementKind) = edit { if (it.kind == kind) it else it.copy(kind = kind, value = null) }

        fun changeDate(date: LocalDate) = edit { it.copy(date = minOf(date, today())) }

        fun changeValue(value: Int) = edit { it.copy(value = value.coerceIn(0, it.kind.limit)) }

        /** Without a number yet, the first step goes to an ordinary one that is quick to correct from. */
        fun step(
            up: Boolean,
            units: Units,
        ) {
            val adding = state.value?.adding ?: return
            val sign = if (up) 1 else -1
            val value = adding.value
            changeValue(
                when {
                    value == null -> {
                        adding.draft.kind.start
                    }

                    adding.draft.kind == MeasurementKind.WEIGHT -> {
                        units.weights.add(
                            sign * units.weights.bodyStep,
                            value,
                        )
                    }

                    else -> {
                        units.lengths.add(sign * units.lengths.step, value)
                    }
                },
            )
        }

        fun stopAdding() {
            saveFailed.value = false
            saved[DRAFT] = null
        }

        fun save() {
            val adding = state.value?.adding?.takeIf { it.canSave } ?: return
            val entry = BodyEntry(adding.draft.kind, checkNotNull(adding.value), adding.draft.date)
            change { body.save(entry).also { if (it) deleted.value = null } }
        }

        fun delete() {
            val entry =
                state.value
                    ?.adding
                    ?.sameDay ?: return
            change { body.delete(entry).also { if (it) deleted.value = entry } }
        }

        fun undo() {
            val entry = deleted.value ?: return
            viewModelScope.launch {
                saveFailed.value = !body.save(entry)
                if (!saveFailed.value) deleted.value = null
            }
        }

        fun forgetDeleted() {
            deleted.value = null
        }

        /** Closes the form, but only once the change is in the database. */
        private fun change(save: suspend () -> Boolean) {
            if (isSaving) return
            isSaving = true
            viewModelScope.launch {
                val isSaved = save()
                if (isSaved) saved[DRAFT] = null
                saveFailed.value = !isSaved
                isSaving = false
            }
        }

        private fun edit(change: (EntryDraft) -> EntryDraft) {
            saved[DRAFT] = change(saved.get<EntryDraft>(DRAFT) ?: return)
        }

        private fun today() = clock.instant().atZone(ZoneId.systemDefault()).toLocalDate()

        private companion object {
            const val DRAFT = "draft"
        }
    }

private fun List<BodyEntry>.adding(draft: EntryDraft): Adding {
    val sameKind = filter { it.kind == draft.kind }
    val before = sameKind.lastOrNull { it.date < draft.date }
    val sameDay = sameKind.lastOrNull { it.date == draft.date }
    return Adding(draft, value = draft.value ?: (sameDay ?: before)?.value, before = before, sameDay = sameDay)
}

/** Grams for weight and millimetres for the rest, as in the database. */
private val MeasurementKind.limit: Int get() = if (this == MeasurementKind.WEIGHT) 500_000 else 3_000

private val MeasurementKind.start: Int
    get() =
        when (this) {
            MeasurementKind.WEIGHT -> 70_000
            MeasurementKind.CHEST -> 950
            MeasurementKind.WAIST -> 850
            MeasurementKind.UPPER_ARM -> 320
            MeasurementKind.THIGH -> 550
        }
