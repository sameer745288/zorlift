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
import io.github.sameer745288.zorlift.domain.planning.Schedule
import io.github.sameer745288.zorlift.domain.planning.WeekCheck
import io.github.sameer745288.zorlift.domain.planning.check
import io.github.sameer745288.zorlift.domain.settings.SettingsRepository
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.RoutineRepository
import io.github.sameer745288.zorlift.domain.training.weekStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.Serializable
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.UUID

/** The usual length of a plan that ends by itself. */
private const val USUAL_WEEKS = 8

data class PlanBuilderState(
    val name: String,
    /** Every day from Monday. Null is a rest day. */
    val days: Map<DayOfWeek, Routine?>,
    val routines: List<Routine>,
    /** The day that is open below the week. */
    val day: DayOfWeek,
    val check: WeekCheck,
    /** What the user has for one workout. Null when they did not say. */
    val minutes: Int?,
    val isReviewing: Boolean,
    val timing: PlanTiming,
    val isNew: Boolean,
    val isChanged: Boolean,
    val saveFailed: Boolean,
    /** Saved, so the screen can close. */
    val isDone: Boolean,
) {
    /** A new plan needs a workout. An old one can be emptied, which ends it. */
    val canSave: Boolean get() = check.trainingDays > 0 || !isNew
}

data class PlanTiming(
    val today: LocalDate,
    val startsOn: LocalDate,
    /** False for a plan that has started. */
    val canMoveStart: Boolean,
    /** Null means until the user changes it. */
    val weeks: Int?,
    /** What the plan gets when the user wants it to end. More than [offeredFromNow] when it has already started. */
    val offeredWeeks: Int,
    val offeredFromNow: Int,
    /** The plan of today, which gives way to this one. */
    val ends: String?,
    /** A plan that has not started and never will. */
    val replaces: String?,
) {
    /** Null when it is today, because today can be chosen on its own. */
    val nextMonday: LocalDate? get() = today.weekStart().plusWeeks(1).takeIf { today.dayOfWeek != DayOfWeek.MONDAY }

    val lastDay: LocalDate? get() = weeks?.let { startsOn.plusWeeks(it.toLong()).minusDays(1) }
}

/**
 * Builds a plan from routines. Nothing is saved before the end, except the routines that the user makes or changes on
 * the way. A copy of a ready plan stays in the draft until then, so a look at one leaves nothing behind.
 */
@HiltViewModel(assistedFactory = PlanBuilderViewModel.Factory::class)
class PlanBuilderViewModel
    @AssistedInject
    constructor(
        /** Null makes a new plan. */
        @Assisted("plan") private val planId: String?,
        /** What a new plan starts as. Null starts with an empty week. */
        @Assisted("ready") private val readyPlanId: String?,
        private val plans: PlanRepository,
        private val routines: RoutineRepository,
        settings: SettingsRepository,
        private val copyReadyPlan: CopyReadyPlan,
        private val clock: Clock,
        private val savedState: SavedStateHandle,
    ) : ViewModel() {
        private val draft = savedState.getStateFlow<PlanDraft?>(DRAFT, null)
        private val result = MutableStateFlow(Result.NONE)
        private var isSaving = false

        /** Null until the plan has been read. */
        val state: StateFlow<PlanBuilderState?> =
            combine(
                draft.filterNotNull(),
                routines.withExercises,
                plans.schedule,
                settings.trainingTime,
                result,
            ) { draft, saved, schedule, time, result ->
                val all = saved.after(draft.copies) { it.id }
                val byId = all.associateBy { it.id }
                val days = DayOfWeek.entries.associateWith { byId[draft.days[it]] }
                PlanBuilderState(
                    name = draft.name,
                    days = days,
                    routines = all,
                    day = draft.day,
                    check = days.training().check(time.minutes),
                    minutes = time.minutes,
                    isReviewing = draft.isReviewing,
                    timing = draft.timing(schedule, today()),
                    isNew = draft.saved == null,
                    isChanged = draft.isChanged || draft.copies.any { byId[it.id] != it },
                    saveFailed = result == Result.FAILED,
                    isDone = result == Result.DONE,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        init {
            viewModelScope.launch {
                if (draft.value == null) savedState[DRAFT] = newDraft()
                // A routine that was just made for a day goes to that day.
                routines.all.collect { all ->
                    val wanted = draft.value?.wanted ?: return@collect
                    val made = wanted.madeIn(all.map { it.id }) ?: return@collect
                    edit { it.copy(days = it.days + (wanted.day to made), wanted = null) }
                }
            }
        }

        private suspend fun newDraft(): PlanDraft {
            val today = today()
            val saved =
                planId?.let { id ->
                    plans.schedule
                        .first()
                        .plans
                        .firstOrNull { it.id == id }
                }
            if (saved == null) {
                val monday = today.weekStart().let { if (it == today) it else it.plusWeeks(1) }
                val copy = readyPlanId?.let { copyReadyPlan(it) }
                return PlanDraft(
                    name = copy?.name.orEmpty(),
                    days = copy?.days.orEmpty(),
                    day = copy?.days?.keys?.min() ?: today.dayOfWeek,
                    startsOn = monday,
                    weeks = null,
                    copy = copy,
                )
            }
            val content = SavedPlan(saved.name, saved.days.mapValues { it.value.id }, saved.startDate, saved.weeks)
            return PlanDraft(saved.name, content.days, today.dayOfWeek, saved.startDate, saved.weeks, content)
        }

        fun rename(name: String) = edit { it.copy(name = name) }

        fun open(day: DayOfWeek) = edit { it.copy(day = day, isReviewing = false, wanted = null) }

        /** Null makes it a rest day. */
        fun choose(routineId: String?) =
            edit {
                val days = if (routineId == null) it.days - it.day else it.days + (it.day to routineId)
                it.copy(days = days, wanted = null)
            }

        /** The open day waits for the routine that the user makes now. */
        fun waitForNewRoutine() {
            val known = state.value?.routines ?: return
            edit { it.copy(wanted = WantedRoutine(it.day, known.map(Routine::id).toSet())) }
        }

        /** The routine editor only knows what is saved. False when this could not be saved. */
        suspend fun saveCopy(routineId: String): Boolean {
            val copy = draft.value?.copies?.firstOrNull { it.id == routineId } ?: return true
            val isSaved = routines.byId(routineId) != null || routines.save(copy)
            result.value = if (isSaved) Result.NONE else Result.FAILED
            return isSaved
        }

        /** For when the user does not want the plan after all. Nothing else uses its routines yet. */
        fun discardCopies() {
            val copies = draft.value?.copies.orEmpty()
            // The screen closes at once, which must not stop this.
            viewModelScope.launch { withContext(NonCancellable) { copies.forEach { routines.remove(it.id) } } }
        }

        fun review(isReviewing: Boolean) = edit { it.copy(isReviewing = isReviewing) }

        fun startOn(date: LocalDate) = edit { it.copy(startsOn = date) }

        /** Null keeps it going until the user changes it. */
        fun keepGoing(weeks: Int?) = edit { it.copy(weeks = weeks) }

        fun save(nameWhenEmpty: String) {
            val now = state.value ?: return
            if (isSaving || !now.canSave || now.isDone) return
            if (!now.isNew && !now.isChanged) {
                result.value = Result.DONE
                return
            }
            isSaving = true
            viewModelScope.launch {
                val old =
                    plans.schedule
                        .first()
                        .plans
                        .firstOrNull { it.id == planId }
                val plan =
                    Plan(
                        id = old?.id ?: UUID.randomUUID().toString(),
                        name = now.name.trim().ifEmpty { nameWhenEmpty },
                        startDate = now.timing.startsOn,
                        weeks = now.timing.weeks,
                        days =
                            now.days.training().mapValues { (_, routine) ->
                                PlannedRoutine(routine.id, routine.name)
                            },
                    )
                val used = plan.days.values.map { it.id }
                val new =
                    draft.value
                        ?.copies
                        .orEmpty()
                        .filter { it.id in used && routines.byId(it.id) == null }
                val isSaved = if (old == null) plans.start(plan, new) else plans.save(plan)
                result.value = if (isSaved) Result.DONE else Result.FAILED
                isSaving = false
            }
        }

        private fun today() = clock.instant().atZone(ZoneId.systemDefault()).toLocalDate()

        private fun edit(change: (PlanDraft) -> PlanDraft) {
            draft.value?.let { savedState[DRAFT] = change(it) }
        }

        private enum class Result { NONE, FAILED, DONE }

        @AssistedFactory
        interface Factory {
            fun create(
                @Assisted("plan") planId: String?,
                @Assisted("ready") readyPlanId: String?,
            ): PlanBuilderViewModel
        }

        private companion object {
            const val DRAFT = "draft"
        }
    }

internal fun Map<DayOfWeek, Routine?>.training(): Map<DayOfWeek, Routine> =
    entries.mapNotNull { (day, routine) -> routine?.let { day to it } }.toMap()

/** Survives Android closing the app. */
private data class PlanDraft(
    val name: String,
    /** Routines by id. */
    val days: Map<DayOfWeek, String>,
    val day: DayOfWeek,
    val startsOn: LocalDate,
    val weeks: Int?,
    /** As it is in the database. Null for a new plan. */
    val saved: SavedPlan? = null,
    val isReviewing: Boolean = false,
    val wanted: WantedRoutine? = null,
    /** The ready plan that this one started as. */
    val copy: PlanCopy? = null,
) : Serializable {
    val copies: List<Routine> get() = copy?.routines.orEmpty()

    val isChanged: Boolean
        get() =
            if (saved == null) {
                name.trim() != copy?.name.orEmpty() || days != copy?.days.orEmpty()
            } else {
                saved != SavedPlan(name, days, startsOn, weeks)
            }

    fun timing(
        schedule: Schedule,
        today: LocalDate,
    ): PlanTiming {
        val hasStarted = saved != null && saved.startsOn <= today
        val weeksDone = if (hasStarted) ChronoUnit.WEEKS.between(startsOn, today).toInt() else 0
        val offered = saved?.weeks ?: (weeksDone + USUAL_WEEKS)
        return PlanTiming(
            today = today,
            // A draft can be older than today.
            startsOn = if (hasStarted) startsOn else maxOf(startsOn, today),
            canMoveStart = !hasStarted,
            weeks = weeks,
            offeredWeeks = offered,
            offeredFromNow = if (saved?.weeks == null) USUAL_WEEKS else offered,
            ends = schedule.now(today)?.name?.takeIf { !hasStarted },
            replaces = schedule.next(today)?.name?.takeIf { saved == null },
        )
    }
}

private data class SavedPlan(
    val name: String,
    val days: Map<DayOfWeek, String>,
    val startsOn: LocalDate,
    val weeks: Int?,
) : Serializable
