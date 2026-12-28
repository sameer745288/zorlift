package io.github.sameer745288.zorlift.data.planning

import android.database.SQLException
import androidx.room3.withReadTransaction
import androidx.room3.withWriteTransaction
import io.github.sameer745288.zorlift.data.database.PlanAction
import io.github.sameer745288.zorlift.data.database.PlanChangeEntity
import io.github.sameer745288.zorlift.data.database.PlanDayEntity
import io.github.sameer745288.zorlift.data.database.PlanEntity
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.data.training.write
import io.github.sameer745288.zorlift.domain.planning.Plan
import io.github.sameer745288.zorlift.domain.planning.PlanChange
import io.github.sameer745288.zorlift.domain.planning.PlanRepository
import io.github.sameer745288.zorlift.domain.planning.PlannedRoutine
import io.github.sameer745288.zorlift.domain.planning.Schedule
import io.github.sameer745288.zorlift.domain.training.Routine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/** Earlier and later than any plan. Dates are compared as text, so they have four digits for the year. */
private val LongAgo: LocalDate = LocalDate.of(1970, 1, 1)
private val FarAway: LocalDate = LocalDate.of(9999, 12, 31)

class RoomPlanRepository(
    private val database: ZorliftDatabase,
    private val clock: Clock,
    /** Asked each time, because the user may travel while the app is running. */
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) : PlanRepository {
    private val plans = database.plans()

    override val schedule: Flow<Schedule> =
        database.invalidationTracker
            .createFlow("plan", "plan_day", "plan_change", "routine")
            .map { database.withReadTransaction { Schedule(plans.active().map { read(it) }) } }
            .distinctUntilChanged()

    private suspend fun read(plan: PlanEntity) =
        Plan(
            id = plan.id,
            name = plan.name,
            startDate = plan.startDate,
            weeks = plan.weeks,
            days = plans.days(plan.id).associate { it.weekday to PlannedRoutine(it.routineId, it.name) },
            changes = plans.changes(plan.id).map { PlanChange(it.originalDate, it.newDate) },
            changedOn = plan.updatedAt.atZone(zone()).toLocalDate(),
        )

    override suspend fun start(
        plan: Plan,
        newRoutines: List<Routine>,
    ): Boolean =
        write {
            val now = clock.instant()
            newRoutines.forEach { database.routines().write(it, now) }
            val today = now.atZone(zone()).toLocalDate()
            val first = if (plan.startDate <= today) LongAgo else today.plusDays(1)
            plans.endOthers(plan.id, first, last = FarAway, now)
            plans.save(plan.toEntity(createdAt = now, updatedAt = now))
            saveDays(plan)
        }

    override suspend fun save(plan: Plan): Boolean =
        write {
            val now = clock.instant()
            val old = checkNotNull(plans.byId(plan.id)) { "This plan was never started" }
            // An older plan would come back if this one ends.
            if (plan.startDate <= now.atZone(zone()).toLocalDate()) {
                plans.endOthers(plan.id, first = LongAgo, last = plan.startDate, now)
            }
            // A new name says nothing about the days, see Plan.changedOn.
            val hasNewDays =
                plans.days(plan.id).associate { it.weekday to it.routineId } != plan.days.mapValues { it.value.id }
            plans.save(plan.toEntity(old.createdAt, updatedAt = if (hasNewDays) now else old.updatedAt))
            saveDays(plan)
        }

    private fun Plan.toEntity(
        createdAt: Instant,
        updatedAt: Instant,
    ) = PlanEntity(
        id = id,
        name = name,
        startDate = startDate,
        weeks = weeks,
        isActive = days.isNotEmpty(),
        archivedAt = null,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    private suspend fun saveDays(plan: Plan) {
        plans.deleteDays(plan.id)
        plans.insert(plan.days.map { (weekday, routine) -> PlanDayEntity(plan.id, weekday, routine.id) })
    }

    override suspend fun move(
        planId: String,
        originalDate: LocalDate,
        newDate: LocalDate,
    ): Boolean = change(planId, originalDate, PlanAction.MOVED, newDate)

    override suspend fun letGo(
        planId: String,
        originalDate: LocalDate,
    ): Boolean = change(planId, originalDate, PlanAction.LET_GO, newDate = null)

    override suspend fun undoChange(
        planId: String,
        originalDate: LocalDate,
    ): Boolean = write { plans.deleteChange(planId, originalDate) }

    private suspend fun change(
        planId: String,
        originalDate: LocalDate,
        action: PlanAction,
        newDate: LocalDate?,
    ) = write {
        val id = UUID.randomUUID().toString()
        plans.save(PlanChangeEntity(id, planId, originalDate, action, newDate, updatedAt = clock.instant()))
    }

    private suspend fun write(change: suspend () -> Unit): Boolean =
        try {
            database.withWriteTransaction { change() }
            true
        } catch (_: SQLException) {
            false
        }
}
