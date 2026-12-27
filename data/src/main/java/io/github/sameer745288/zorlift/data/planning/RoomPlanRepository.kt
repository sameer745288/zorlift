package io.github.sameer745288.zorlift.data.planning

import android.database.SQLException
import androidx.room3.withReadTransaction
import androidx.room3.withWriteTransaction
import io.github.sameer745288.zorlift.data.database.PlanAction
import io.github.sameer745288.zorlift.data.database.PlanChangeEntity
import io.github.sameer745288.zorlift.data.database.PlanDayEntity
import io.github.sameer745288.zorlift.data.database.PlanEntity
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.planning.Plan
import io.github.sameer745288.zorlift.domain.planning.PlanChange
import io.github.sameer745288.zorlift.domain.planning.PlanRepository
import io.github.sameer745288.zorlift.domain.planning.PlannedRoutine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

class RoomPlanRepository(
    private val database: ZorliftDatabase,
    private val clock: Clock,
    /** Asked each time, because the user may travel while the app is running. */
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) : PlanRepository {
    private val plans = database.plans()

    override val active: Flow<Plan?> =
        database.invalidationTracker
            .createFlow("plan", "plan_day", "plan_change", "routine")
            .map { database.withReadTransaction { plans.active()?.let { read(it) } } }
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

    override suspend fun save(plan: Plan): Boolean =
        write {
            val now = clock.instant()
            plans.endOthers(plan.id, now)
            plans.save(
                PlanEntity(
                    id = plan.id,
                    name = plan.name,
                    startDate = plan.startDate,
                    weeks = plan.weeks,
                    isActive = true,
                    archivedAt = null,
                    createdAt = plans.byId(plan.id)?.createdAt ?: now,
                    updatedAt = now,
                ),
            )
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
