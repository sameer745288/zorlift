package io.github.sameer745288.zorlift.planner

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.planning.Plan
import io.github.sameer745288.zorlift.domain.planning.PlanRepository
import io.github.sameer745288.zorlift.domain.planning.PlannedRoutine
import io.github.sameer745288.zorlift.domain.training.RoutineRepository
import io.github.sameer745288.zorlift.domain.training.RoutineSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.Serializable
import java.time.Clock
import java.time.DayOfWeek
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject

data class EditPlanState(
    /** Every day from Monday. Null is a rest day. */
    val days: Map<DayOfWeek, RoutineSummary?>,
    val routines: List<RoutineSummary>,
    /** The day that is being asked about. */
    val choosing: DayOfWeek?,
    val isChanged: Boolean,
    /** A new plan needs a workout. An old one can be emptied, which ends it. */
    val canSave: Boolean,
    val saveFailed: Boolean,
    /** Saved, so the screen can close. */
    val isDone: Boolean,
)

@HiltViewModel
class EditPlanViewModel
    @Inject
    constructor(
        private val plans: PlanRepository,
        routines: RoutineRepository,
        private val clock: Clock,
        private val savedState: SavedStateHandle,
    ) : ViewModel() {
        private val draft = savedState.getStateFlow<Draft?>(DRAFT, null)
        private val result = MutableStateFlow(Result.NONE)
        private var isSaving = false

        /** Null until the plan has been read. */
        val state: StateFlow<EditPlanState?> =
            combine(draft.filterNotNull(), routines.all, result) { draft, routines, result ->
                val byId = routines.associateBy { it.id }
                val days = DayOfWeek.entries.associateWith { byId[draft.days[it]] }
                EditPlanState(
                    days = days,
                    routines = routines,
                    choosing = draft.choosing,
                    isChanged = draft.days != draft.saved.orEmpty(),
                    canSave = draft.saved != null || days.values.any { it != null },
                    saveFailed = result == Result.FAILED,
                    isDone = result == Result.DONE,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        init {
            viewModelScope.launch {
                if (draft.value == null) {
                    val days = current()?.days?.mapValues { it.value.id }
                    savedState[DRAFT] = Draft(days = days.orEmpty(), saved = days)
                }
                // A routine that was just made for a day goes to that day.
                routines.all.collect { all ->
                    val wanted = draft.value?.wanted ?: return@collect
                    val made = all.firstOrNull { it.id !in wanted.known } ?: return@collect
                    edit { it.copy(days = it.days + (wanted.day to made.id), wanted = null) }
                }
            }
        }

        /** Null closes the question again. */
        fun ask(day: DayOfWeek?) = edit { it.copy(choosing = day, wanted = null) }

        /** Null makes it a rest day. */
        fun choose(routineId: String?) =
            edit {
                val day = it.choosing ?: return@edit it
                val days = if (routineId == null) it.days - day else it.days + (day to routineId)
                it.copy(days = days, choosing = null)
            }

        /** The day waits for the routine that the user makes now. */
        fun waitForNewRoutine() {
            val known = state.value?.routines ?: return
            edit {
                val day = it.choosing ?: return@edit it
                it.copy(choosing = null, wanted = Wanted(day, known.map(RoutineSummary::id).toSet()))
            }
        }

        fun save(name: String) {
            val now = state.value ?: return
            if (isSaving || !now.canSave || now.isDone) return
            // Writing it again would count as an edit.
            if (!now.isChanged) {
                result.value = Result.DONE
                return
            }
            isSaving = true
            viewModelScope.launch {
                val days =
                    now.days
                        .mapNotNull { (day, routine) ->
                            routine?.let { day to PlannedRoutine(it.id, it.name) }
                        }.toMap()
                val plan =
                    current()?.copy(days = days)
                        ?: Plan(UUID.randomUUID().toString(), name, startDate = today(), weeks = null, days = days)
                result.value = if (plans.save(plan)) Result.DONE else Result.FAILED
                isSaving = false
            }
        }

        private suspend fun current(): Plan? = plans.active.first()?.takeIf { it.isInUse(today()) }

        private fun today() = clock.instant().atZone(ZoneId.systemDefault()).toLocalDate()

        private fun edit(change: (Draft) -> Draft) {
            draft.value?.let { savedState[DRAFT] = change(it) }
        }

        private enum class Result { NONE, FAILED, DONE }

        private companion object {
            const val DRAFT = "draft"
        }
    }

/** Survives Android closing the app. */
private data class Draft(
    /** Routines by id. */
    val days: Map<DayOfWeek, String>,
    /** As they are in the database. Null for a new plan. */
    val saved: Map<DayOfWeek, String>?,
    val choosing: DayOfWeek? = null,
    val wanted: Wanted? = null,
) : Serializable

private data class Wanted(
    val day: DayOfWeek,
    /** The routines there were before. */
    val known: Set<String>,
) : Serializable
