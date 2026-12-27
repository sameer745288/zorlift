package io.github.sameer745288.zorlift.domain.planning

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface PlanRepository {
    /** Null without a plan. A routine that was removed leaves a rest day. */
    val active: Flow<Plan?>

    /**
     * Adds the plan or replaces its days, and ends the plan before it. Past workouts stay as they are.
     * Only its days, name and dates are written, and [Plan.changedOn] becomes today. Returns false when it could not be written.
     */
    suspend fun save(plan: Plan): Boolean

    /** Moves the workout of [originalDate], also when it has been moved before. False when not written. */
    suspend fun move(
        planId: String,
        originalDate: LocalDate,
        newDate: LocalDate,
    ): Boolean

    /** False when not written. */
    suspend fun letGo(
        planId: String,
        originalDate: LocalDate,
    ): Boolean

    /** Takes a [move] or [letGo] back. False when not written. */
    suspend fun undoChange(
        planId: String,
        originalDate: LocalDate,
    ): Boolean
}
