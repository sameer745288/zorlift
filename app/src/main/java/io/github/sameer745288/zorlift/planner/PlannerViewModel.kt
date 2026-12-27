package io.github.sameer745288.zorlift.planner

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.planning.PlanRepository
import io.github.sameer745288.zorlift.domain.planning.PlannedStatus
import io.github.sameer745288.zorlift.domain.planning.PlannedWorkout
import io.github.sameer745288.zorlift.domain.planning.Schedule
import io.github.sameer745288.zorlift.domain.planning.comingUp
import io.github.sameer745288.zorlift.domain.planning.freeDay
import io.github.sameer745288.zorlift.domain.planning.week
import io.github.sameer745288.zorlift.domain.reminders.ReminderRepository
import io.github.sameer745288.zorlift.domain.training.FinishedWorkout
import io.github.sameer745288.zorlift.domain.training.HistoryRepository
import io.github.sameer745288.zorlift.domain.training.weekStart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.Serializable
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject

private const val COMING_UP = 3

sealed interface PlannerState {
    data object NoPlan : PlannerState

    data class Week(
        val today: LocalDate,
        /** The plan of today, or else the one that starts later. */
        val planId: String,
        /** Null once a plan has started. */
        val startsOn: LocalDate?,
        /** The plan that takes over from the one of today. */
        val next: ComingPlan?,
        val rows: List<PlannerRow>,
        val done: Int,
        /** Without workouts that the user let go. */
        val total: Int,
        /** The first planned workout that did not happen. Null when there is none. */
        val missed: MissedWorkout?,
        val lastChange: LastChange?,
        val saveFailed: Boolean,
    ) : PlannerState

    /** The month of [today]. */
    data class Month(
        val today: LocalDate,
        /** Workouts, not days. */
        val done: Int,
        /** Every day of the month. */
        val days: List<MonthDay>,
        /** The next few planned workouts, which can be in the next month. */
        val comingUp: List<ComingWorkout>,
    ) : PlannerState
}

data class ComingPlan(
    val name: String,
    val startsOn: LocalDate,
)

data class MonthDay(
    val date: LocalDate,
    val kind: Kind,
) {
    /** A planned workout that did not happen is not marked. */
    enum class Kind { TRAINED, PLANNED, NONE }
}

data class ComingWorkout(
    val date: LocalDate,
    val name: String,
)

data class PlannerRow(
    val date: LocalDate,
    val kind: Kind,
    /** Null on a day without a workout. */
    val name: String? = null,
    /** Null until it is done. */
    val minutes: Int? = null,
    /** Only when it was done on another day than the planned one. */
    val doneOn: LocalDate? = null,
) {
    enum class Kind { DONE, NOT_DONE, LET_GO, TODAY, COMING, REST, BEFORE_PLAN, AFTER_PLAN }
}

data class MissedWorkout(
    val name: String,
    val originalDate: LocalDate,
    /** Null when every day of the coming week has a workout. */
    val freeDay: LocalDate?,
)

/** What the user just decided, so that it can be taken back. */
data class LastChange(
    val name: String,
    val originalDate: LocalDate,
    /** Null when the workout was let go. */
    val newDate: LocalDate?,
) : Serializable

@HiltViewModel
class PlannerViewModel
    @Inject
    constructor(
        private val plans: PlanRepository,
        history: HistoryRepository,
        reminders: ReminderRepository,
        private val clock: Clock,
        private val saved: SavedStateHandle,
    ) : ViewModel() {
        private val saveFailed = MutableStateFlow(false)
        private var planId: String? = null
        private var isSaving = false

        /** Null until the plan has been read. */
        val state: StateFlow<PlannerState?> =
            combine(
                plans.schedule,
                history.workouts,
                saved.getStateFlow<LastChange?>(LAST_CHANGE, null),
                saveFailed,
                saved.getStateFlow(SHOWS_MONTH, false),
            ) { schedule, workouts, lastChange, failed, showsMonth ->
                val today = clock.instant().atZone(ZoneId.systemDefault()).toLocalDate()
                planId = schedule.now(today)?.id
                if (schedule.now(today) == null && schedule.next(today) == null) {
                    PlannerState.NoPlan
                } else if (showsMonth) {
                    schedule.toMonth(workouts, today)
                } else {
                    schedule.toWeek(workouts, today).copy(lastChange = lastChange, saveFailed = failed)
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        /** Only once, and only when there is a plan to remind of. */
        val asksAboutReminders: StateFlow<Boolean> =
            combine(plans.schedule, reminders.hasAsked, reminders.choices) { schedule, hasAsked, choices ->
                val today = clock.instant().atZone(ZoneId.systemDefault()).toLocalDate()
                !hasAsked && choices.on.isEmpty() && (schedule.now(today) ?: schedule.next(today)) != null
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

        fun showMonth(isShown: Boolean) {
            saved[SHOWS_MONTH] = isShown
        }

        fun letGo() {
            val missed = missed() ?: return
            decide(
                LastChange(missed.name, missed.originalDate, newDate = null),
            ) { plans.letGo(it, missed.originalDate) }
        }

        fun move() {
            val missed = missed() ?: return
            val day = missed.freeDay ?: return
            decide(LastChange(missed.name, missed.originalDate, day)) { plans.move(it, missed.originalDate, day) }
        }

        fun undo() {
            val change = saved.get<LastChange>(LAST_CHANGE) ?: return
            decide(null) { plans.undoChange(it, change.originalDate) }
        }

        private fun missed() = (state.value as? PlannerState.Week)?.missed

        private fun decide(
            change: LastChange?,
            write: suspend (planId: String) -> Boolean,
        ) {
            val id = planId ?: return
            if (isSaving) return
            isSaving = true
            viewModelScope.launch {
                val isSaved = write(id)
                if (isSaved) saved[LAST_CHANGE] = change
                saveFailed.value = !isSaved
                isSaving = false
            }
        }

        private companion object {
            const val LAST_CHANGE = "last_change"
            const val SHOWS_MONTH = "shows_month"
        }
    }

private fun Schedule.toWeek(
    workouts: List<FinishedWorkout>,
    today: LocalDate,
): PlannerState.Week {
    val monday = today.weekStart()
    val planned = week(monday, workouts, today)
    val missed = planned.firstOrNull { it.status == PlannedStatus.NOT_DONE }
    return PlannerState.Week(
        today = today,
        planId = checkNotNull(now(today) ?: next(today)).id,
        startsOn = if (now(today) == null) next(today)?.startDate else null,
        next = next(today)?.takeIf { now(today) != null }?.let { ComingPlan(it.name, it.startDate) },
        rows = (0L..6L).flatMap { rows(monday.plusDays(it), planned, workouts, today) },
        done = planned.count { it.status == PlannedStatus.DONE },
        total = planned.count { it.status != PlannedStatus.LET_GO },
        missed = missed?.let { MissedWorkout(it.routine.name, it.originalDate, freeDay(workouts, today)) },
        lastChange = null,
        saveFailed = false,
    )
}

private fun Schedule.toMonth(
    workouts: List<FinishedWorkout>,
    today: LocalDate,
): PlannerState.Month {
    val month = YearMonth.from(today)
    val dates = (1..month.lengthOfMonth()).map(month::atDay)
    val done = workouts.filter { YearMonth.from(it.date) == month }
    val trained = done.map { it.date }.toSet()
    val planned =
        dates
            .map { it.weekStart() }
            .distinct()
            .flatMap { week(it, workouts, today) }
            .filter { it.status == PlannedStatus.TODAY || it.status == PlannedStatus.COMING }
            .map { it.date }
            .toSet()
    return PlannerState.Month(
        today = today,
        done = done.size,
        days =
            dates.map {
                val kind =
                    when (it) {
                        in trained -> MonthDay.Kind.TRAINED
                        in planned -> MonthDay.Kind.PLANNED
                        else -> MonthDay.Kind.NONE
                    }
                MonthDay(it, kind)
            },
        comingUp = comingUp(workouts, today, COMING_UP).map { ComingWorkout(it.date, it.routine.name) },
    )
}

/** Everything that was planned or done on one day. A day without either still gets a row. */
private fun Schedule.rows(
    date: LocalDate,
    planned: List<PlannedWorkout>,
    workouts: List<FinishedWorkout>,
    today: LocalDate,
): List<PlannerRow> {
    val counted = planned.mapNotNull { it.workout?.id }.toSet()
    val others =
        workouts.filter { it.date == date && it.id !in counted }.map {
            PlannerRow(date, PlannerRow.Kind.DONE, it.routineName, it.minutes)
        }
    val rows = planned.filter { it.date == date }.map { it.toRow() } + others
    val followed = listOfNotNull(now(today), next(today))
    val empty =
        when {
            followed.any { it.covers(date) } -> PlannerRow.Kind.REST
            date < followed.first().startDate -> PlannerRow.Kind.BEFORE_PLAN
            else -> PlannerRow.Kind.AFTER_PLAN
        }
    return rows.ifEmpty { listOf(PlannerRow(date, empty)) }
}

private fun PlannedWorkout.toRow() =
    PlannerRow(
        date = date,
        kind =
            when (status) {
                PlannedStatus.DONE -> PlannerRow.Kind.DONE
                PlannedStatus.NOT_DONE -> PlannerRow.Kind.NOT_DONE
                PlannedStatus.LET_GO -> PlannerRow.Kind.LET_GO
                PlannedStatus.TODAY -> PlannerRow.Kind.TODAY
                PlannedStatus.COMING -> PlannerRow.Kind.COMING
            },
        name = routine.name,
        minutes = workout?.minutes,
        doneOn = workout?.date?.takeIf { it != date },
    )
