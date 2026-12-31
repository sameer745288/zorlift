package io.github.sameer745288.zorlift.insights

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.planning.ENOUGH_WEEKLY_SETS
import io.github.sameer745288.zorlift.domain.planning.Plan
import io.github.sameer745288.zorlift.domain.planning.PlanRepository
import io.github.sameer745288.zorlift.domain.planning.check
import io.github.sameer745288.zorlift.domain.planning.dayWithMost
import io.github.sameer745288.zorlift.domain.training.HistoryRepository
import io.github.sameer745288.zorlift.domain.training.LiftNews
import io.github.sameer745288.zorlift.domain.training.MuscleGroup
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.RoutineRepository
import io.github.sameer745288.zorlift.domain.training.liftNews
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.ZoneId
import javax.inject.Inject

data class InsightsState(
    /** Null without a plan. */
    val week: PlannedSets?,
    val lifts: LiftNews,
)

/** What a week of the plan trains. */
data class PlannedSets(
    val planId: String,
    /** The most first. */
    val groups: List<GroupSets>,
    /** The groups with the fewest sets. Empty when every group gets enough. */
    val least: List<MuscleGroup>,
    /** How many sets the first of [least] needs to have enough. */
    val missing: Int,
    /** The routine that trains the first of [least] the most. Null when none does. */
    val routineId: String?,
)

data class GroupSets(
    val group: MuscleGroup,
    val sets: Int,
) {
    val isLow: Boolean get() = sets < ENOUGH_WEEKLY_SETS
}

@HiltViewModel
class InsightsViewModel
    @Inject
    constructor(
        plans: PlanRepository,
        routines: RoutineRepository,
        history: HistoryRepository,
        clock: Clock,
        work: CoroutineDispatcher,
    ) : ViewModel() {
        /** Null until everything has been read. */
        val state: StateFlow<InsightsState?> =
            combine(plans.schedule, routines.withExercises, history.exercises) { schedule, all, exercises ->
                val today = clock.instant().atZone(ZoneId.systemDefault()).toLocalDate()
                InsightsState(
                    week = (schedule.now(today) ?: schedule.next(today))?.plannedSets(all),
                    lifts = exercises.liftNews(today),
                )
            }.flowOn(work).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    }

private fun Plan.plannedSets(routines: List<Routine>): PlannedSets {
    val byId = routines.associateBy { it.id }
    val week = days.mapNotNull { (day, routine) -> byId[routine.id]?.let { day to it } }.toMap()
    val check = week.check()
    val first = check.least.firstOrNull()
    return PlannedSets(
        planId = id,
        groups = check.weeklySets.map { (group, sets) -> GroupSets(group, sets) }.sortedByDescending { it.sets },
        least = check.least,
        missing = first?.let { ENOUGH_WEEKLY_SETS - check.weeklySets.getValue(it) } ?: 0,
        routineId = first?.let(week::dayWithMost)?.let { week.getValue(it).id },
    )
}
