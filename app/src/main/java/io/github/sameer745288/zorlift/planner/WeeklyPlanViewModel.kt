package io.github.sameer745288.zorlift.planner

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.planning.Plan
import io.github.sameer745288.zorlift.domain.planning.PlanCopy
import io.github.sameer745288.zorlift.domain.planning.PlanRepository
import io.github.sameer745288.zorlift.domain.planning.PlannedRoutine
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.RoutineRepository
import io.github.sameer745288.zorlift.domain.training.RoutineSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.Serializable
import java.time.Clock
import java.time.DayOfWeek
import java.time.ZoneId
import java.util.UUID

data class WeeklyPlanState(
    /** Every day from Monday. Null is a rest day. */
    val days: Map<DayOfWeek, RoutineSummary?>,
    val routines: List<RoutineSummary>,
    /** The day that is being asked about. */
    val choosing: DayOfWeek?,
    /** A plan needs a workout. */
    val canSave: Boolean,
    val isChanged: Boolean,
    val saveFailed: Boolean,
    /** Saved, so the screen can close. */
    val isDone: Boolean,
)

@HiltViewModel(assistedFactory = WeeklyPlanViewModel.Factory::class)
class WeeklyPlanViewModel
    @AssistedInject
    constructor(
        /** What the week starts as. Null starts with only rest days. */
        @Assisted private val readyPlanId: String?,
        private val plans: PlanRepository,
        routines: RoutineRepository,
        private val copyReadyPlan: CopyReadyPlan,
        private val clock: Clock,
        private val savedState: SavedStateHandle,
    ) : ViewModel() {
        private val draft = savedState.getStateFlow<Draft?>(DRAFT, null)
        private val result = MutableStateFlow(Result.NONE)
        private var isSaving = false

        /** Null until the routines have been read. */
        val state: StateFlow<WeeklyPlanState?> =
            combine(draft.filterNotNull(), routines.all, result) { draft, saved, result ->
                val routines = saved.after(draft.copies.map { it.toSummary() }) { it.id }
                val byId = routines.associateBy { it.id }
                val days = DayOfWeek.entries.associateWith { byId[draft.days[it]] }
                WeeklyPlanState(
                    days = days,
                    routines = routines,
                    choosing = draft.choosing,
                    canSave = days.values.any { it != null },
                    isChanged = draft.days != draft.copy?.days.orEmpty(),
                    saveFailed = result == Result.FAILED,
                    isDone = result == Result.DONE,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        init {
            viewModelScope.launch {
                if (draft.value == null) {
                    val copy = readyPlanId?.let { copyReadyPlan(it) }
                    savedState[DRAFT] = Draft(days = copy?.days.orEmpty(), copy = copy)
                }
                // A routine that was just made for a day goes to that day.
                routines.all.collect { all ->
                    val wanted = draft.value?.wanted ?: return@collect
                    val made = wanted.madeIn(all.map { it.id }) ?: return@collect
                    edit { it.copy(days = it.days + (wanted.day to made), wanted = null) }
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
                it.copy(choosing = null, wanted = WantedRoutine(day, known.map(RoutineSummary::id).toSet()))
            }
        }

        fun save(nameWhenNew: String) {
            val now = state.value ?: return
            if (isSaving || !now.canSave || now.isDone) return
            isSaving = true
            viewModelScope.launch {
                val days =
                    now.days
                        .mapNotNull { (day, routine) ->
                            routine?.let { day to PlannedRoutine(it.id, it.name) }
                        }.toMap()
                val today = clock.instant().atZone(ZoneId.systemDefault()).toLocalDate()
                val copy = draft.value?.copy
                val name = copy?.name ?: nameWhenNew
                val plan = Plan(UUID.randomUUID().toString(), name, startDate = today, weeks = null, days = days)
                val used = days.values.map { it.id }
                val new = copy?.routines.orEmpty().filter { it.id in used }
                result.value = if (plans.start(plan, new)) Result.DONE else Result.FAILED
                isSaving = false
            }
        }

        private fun edit(change: (Draft) -> Draft) {
            draft.value?.let { savedState[DRAFT] = change(it) }
        }

        private enum class Result { NONE, FAILED, DONE }

        @AssistedFactory
        interface Factory {
            fun create(readyPlanId: String?): WeeklyPlanViewModel
        }

        private companion object {
            const val DRAFT = "draft"
        }
    }

/** Survives Android closing the app. */
private data class Draft(
    /** Routines by id. */
    val days: Map<DayOfWeek, String> = emptyMap(),
    val choosing: DayOfWeek? = null,
    val wanted: WantedRoutine? = null,
    /** The ready plan that the week started as. Its routines are saved together with the plan. */
    val copy: PlanCopy? = null,
) : Serializable {
    val copies: List<Routine> get() = copy?.routines.orEmpty()
}

private fun Routine.toSummary() = RoutineSummary(id, name, exercises.size, sets, lastDone = null)
