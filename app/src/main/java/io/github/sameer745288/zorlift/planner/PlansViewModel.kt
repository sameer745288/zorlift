package io.github.sameer745288.zorlift.planner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.planning.Plan
import io.github.sameer745288.zorlift.domain.planning.PlanRepository
import io.github.sameer745288.zorlift.domain.planning.ReadyPlan
import io.github.sameer745288.zorlift.domain.planning.ReadyPlanRepository
import io.github.sameer745288.zorlift.domain.planning.inOrderFor
import io.github.sameer745288.zorlift.domain.planning.wishes
import io.github.sameer745288.zorlift.domain.settings.SettingsRepository
import io.github.sameer745288.zorlift.domain.training.Equipment
import io.github.sameer745288.zorlift.domain.training.EquipmentRepository
import io.github.sameer745288.zorlift.domain.training.RoutineRepository
import io.github.sameer745288.zorlift.domain.training.RoutineSummary
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject

data class PlansState(
    val today: LocalDate,
    val now: PlanSummary?,
    /** The plan that takes over later. */
    val next: PlanSummary?,
    /** What suits the user best comes first. */
    val ready: List<ReadyPlanSummary>,
)

data class PlanSummary(
    val id: String,
    val name: String,
    val startsOn: LocalDate,
    /** Counted from the first day of the plan, starting at 1. */
    val week: Int,
    /** Null means until the user changes it. */
    val weeks: Int?,
    val trainingDays: Int,
    val sets: Int,
)

data class ReadyPlanSummary(
    val id: String,
    val name: String,
    val remark: String?,
    val days: Set<DayOfWeek>,
    /** What it needs and the user does not have. Empty when they did not say. */
    val missing: List<Equipment>,
)

@HiltViewModel
class PlansViewModel
    @Inject
    constructor(
        plans: PlanRepository,
        routines: RoutineRepository,
        readyPlans: ReadyPlanRepository,
        settings: SettingsRepository,
        equipment: EquipmentRepository,
        clock: Clock,
    ) : ViewModel() {
        /** Null until the plans have been read. */
        val state: StateFlow<PlansState?> =
            combine(
                plans.schedule,
                routines.all,
                flow { emit(readyPlans.all()) },
                wishes(settings, equipment),
            ) { schedule, routines, ready, wishes ->
                val today = clock.instant().atZone(ZoneId.systemDefault()).toLocalDate()
                PlansState(
                    today = today,
                    now = schedule.now(today)?.summary(routines, today),
                    next = schedule.next(today)?.summary(routines, today),
                    ready = ready.inOrderFor(wishes).map { it.summary(wishes.owned) },
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    }

private fun Plan.summary(
    routines: List<RoutineSummary>,
    today: LocalDate,
): PlanSummary {
    val sets = routines.associate { it.id to it.sets }
    return PlanSummary(
        id = id,
        name = name,
        startsOn = startDate,
        week = ChronoUnit.WEEKS.between(startDate, today).toInt() + 1,
        weeks = weeks,
        trainingDays = days.size,
        sets = days.values.sumOf { sets[it.id] ?: 0 },
    )
}

private fun ReadyPlan.summary(owned: Set<Equipment>?) =
    ReadyPlanSummary(
        id = id,
        name = name,
        remark = remark,
        days = days.keys.toSortedSet(),
        missing = if (owned == null) emptyList() else (requires - owned).sorted(),
    )
