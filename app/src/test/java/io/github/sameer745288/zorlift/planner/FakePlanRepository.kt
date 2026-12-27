package io.github.sameer745288.zorlift.planner

import io.github.sameer745288.zorlift.domain.planning.Plan
import io.github.sameer745288.zorlift.domain.planning.PlanChange
import io.github.sameer745288.zorlift.domain.planning.PlanRepository
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalDate

class FakePlanRepository(
    plan: Plan? = null,
) : PlanRepository {
    var isFull = false
    var saves = 0

    override val active = MutableStateFlow(plan)

    override suspend fun save(plan: Plan): Boolean {
        if (!isFull) {
            saves++
            active.value = plan
        }
        return !isFull
    }

    override suspend fun move(
        planId: String,
        originalDate: LocalDate,
        newDate: LocalDate,
    ) = change(originalDate, PlanChange(originalDate, newDate))

    override suspend fun letGo(
        planId: String,
        originalDate: LocalDate,
    ) = change(originalDate, PlanChange(originalDate, newDate = null))

    override suspend fun undoChange(
        planId: String,
        originalDate: LocalDate,
    ) = change(originalDate, new = null)

    private fun change(
        originalDate: LocalDate,
        new: PlanChange?,
    ): Boolean {
        if (!isFull) {
            active.value =
                active.value?.let { plan ->
                    plan.copy(changes = plan.changes.filter { it.originalDate != originalDate } + listOfNotNull(new))
                }
        }
        return !isFull
    }
}
