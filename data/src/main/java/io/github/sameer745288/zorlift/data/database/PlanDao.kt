package io.github.sameer745288.zorlift.data.database

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Upsert
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

data class PlanDayWithRoutine(
    val weekday: DayOfWeek,
    @ColumnInfo("routine_id") val routineId: String,
    val name: String,
)

@Dao
interface PlanDao {
    @Upsert
    suspend fun save(plan: PlanEntity)

    @Insert
    suspend fun insert(days: List<PlanDayEntity>)

    /** One workout has one change, so a newer one takes the place of the older one. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(change: PlanChangeEntity)

    @Query("SELECT * FROM `plan` WHERE id = :id")
    suspend fun byId(id: String): PlanEntity?

    @Query("SELECT * FROM `plan` WHERE is_active = 1 AND archived_at IS NULL ORDER BY start_date, created_at")
    suspend fun active(): List<PlanEntity>

    /** Without routines that were removed. */
    @Query(
        """
        SELECT plan_day.weekday, plan_day.routine_id, routine.name
        FROM plan_day JOIN routine ON routine.id = plan_day.routine_id
        WHERE plan_day.plan_id = :planId AND routine.archived_at IS NULL
        """,
    )
    suspend fun days(planId: String): List<PlanDayWithRoutine>

    @Query("SELECT * FROM plan_change WHERE plan_id = :planId ORDER BY original_date")
    suspend fun changes(planId: String): List<PlanChangeEntity>

    /** Ends every other plan that starts from [first] to [last]. */
    @Query(
        """
        UPDATE `plan` SET is_active = 0, updated_at = :now
        WHERE is_active = 1 AND id != :id AND start_date BETWEEN :first AND :last
        """,
    )
    suspend fun endOthers(
        id: String,
        first: LocalDate,
        last: LocalDate,
        now: Instant,
    )

    @Query("DELETE FROM plan_day WHERE plan_id = :planId")
    suspend fun deleteDays(planId: String)

    @Query("DELETE FROM plan_change WHERE plan_id = :planId AND original_date = :originalDate")
    suspend fun deleteChange(
        planId: String,
        originalDate: LocalDate,
    )
}
