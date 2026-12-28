package io.github.sameer745288.zorlift.planner

import io.github.sameer745288.zorlift.domain.planning.Plan
import io.github.sameer745288.zorlift.domain.planning.PlanChange
import io.github.sameer745288.zorlift.domain.planning.PlanRepository
import io.github.sameer745288.zorlift.domain.planning.Schedule
import io.github.sameer745288.zorlift.domain.training.Routine
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalDate

class FakePlanRepository(
    plan: Plan? = null,
) : PlanRepository {
    var isFull = false
    var saves = 0

    /** Made together with the plan. */
    var newRoutines = emptyList<Routine>()

    override val schedule = MutableStateFlow(Schedule(listOfNotNull(plan)))

    /** The only plan, for tests that do not need a second one. */
    var plan: Plan?
        get() = schedule.value.plans.singleOrNull()
        set(value) {
            schedule.value = Schedule(listOfNotNull(value))
        }

    override suspend fun start(
        plan: Plan,
        newRoutines: List<Routine>,
    ): Boolean {
        if (!isFull) {
            saves++
            this.newRoutines = newRoutines
            schedule.value = Schedule(listOf(plan))
        }
        return !isFull
    }

    override suspend fun save(plan: Plan): Boolean {
        if (!isFull) {
            saves++
            change(plan.id) { plan }
        }
        return !isFull
    }

    override suspend fun move(
        planId: String,
        originalDate: LocalDate,
        newDate: LocalDate,
    ) = decide(planId, originalDate, PlanChange(originalDate, newDate))

    override suspend fun letGo(
        planId: String,
        originalDate: LocalDate,
    ) = decide(planId, originalDate, PlanChange(originalDate, newDate = null))

    override suspend fun undoChange(
        planId: String,
        originalDate: LocalDate,
    ) = decide(planId, originalDate, new = null)

    private fun decide(
        planId: String,
        originalDate: LocalDate,
        new: PlanChange?,
    ): Boolean {
        if (!isFull) {
            change(planId) { plan ->
                plan.copy(changes = plan.changes.filter { it.originalDate != originalDate } + listOfNotNull(new))
            }
        }
        return !isFull
    }

    private fun change(
        id: String,
        change: (Plan) -> Plan,
    ) {
        schedule.value = Schedule(schedule.value.plans.map { if (it.id == id) change(it) else it })
    }
}
