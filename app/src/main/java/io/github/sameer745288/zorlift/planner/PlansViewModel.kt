package io.github.sameer745288.zorlift.planner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.planning.Plan
import io.github.sameer745288.zorlift.domain.planning.PlanRepository
import io.github.sameer745288.zorlift.domain.training.RoutineRepository
import io.github.sameer745288.zorlift.domain.training.RoutineSummary
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject

data class PlansState(
    val today: LocalDate,
    val now: PlanSummary?,
    /** The plan that takes over later. */
    val next: PlanSummary?,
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

@HiltViewModel
class PlansViewModel
    @Inject
    constructor(
        plans: PlanRepository,
        routines: RoutineRepository,
        clock: Clock,
    ) : ViewModel() {
        /** Null until the plans have been read. */
        val state: StateFlow<PlansState?> =
            combine(plans.schedule, routines.all) { schedule, routines ->
                val today = clock.instant().atZone(ZoneId.systemDefault()).toLocalDate()
                PlansState(
                    today = today,
                    now = schedule.now(today)?.summary(routines, today),
                    next = schedule.next(today)?.summary(routines, today),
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
