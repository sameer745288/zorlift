package io.github.sameer745288.zorlift.domain.planning

import io.github.sameer745288.zorlift.domain.training.Routine
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface PlanRepository {
    /** The plans that run now or start later. A routine that was removed leaves a rest day. */
    val schedule: Flow<Schedule>

    /**
     * Adds a plan, and first the routines that were made for it. One that starts today or earlier ends the others. One
     * that starts later only takes the place of other later ones, so the plan of today goes on until then. Past
     * workouts stay as they are. Returns false when it could not be written, and then nothing was.
     */
    suspend fun start(
        plan: Plan,
        newRoutines: List<Routine> = emptyList(),
    ): Boolean

    /**
     * Writes the name, dates and days of a plan that was started before. When the days are different,
     * [Plan.changedOn] becomes today. A plan without days ends. Returns false when it could not be written.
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
