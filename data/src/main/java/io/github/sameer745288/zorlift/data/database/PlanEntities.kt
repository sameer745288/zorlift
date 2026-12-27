package io.github.sameer745288.zorlift.data.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

enum class PlanAction { MOVED, LET_GO }

@Entity(tableName = "plan")
data class PlanEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo("start_date") val startDate: LocalDate,
    /** Null means until the user changes it. */
    val weeks: Int?,
    /** Chosen by the user. Of those that have started, only the latest one counts. */
    @ColumnInfo("is_active") val isActive: Boolean,
    @ColumnInfo("archived_at") val archivedAt: Instant?,
    @ColumnInfo("created_at") val createdAt: Instant,
    @ColumnInfo("updated_at") val updatedAt: Instant,
)

/** A training day. A day without a row is a rest day. */
@Entity(
    tableName = "plan_day",
    primaryKeys = ["plan_id", "weekday"],
    foreignKeys = [
        ForeignKey(
            entity = PlanEntity::class,
            parentColumns = ["id"],
            childColumns = ["plan_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = RoutineEntity::class,
            parentColumns = ["id"],
            childColumns = ["routine_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("routine_id")],
)
data class PlanDayEntity(
    @ColumnInfo("plan_id") val planId: String,
    val weekday: DayOfWeek,
    @ColumnInfo("routine_id") val routineId: String,
)

/** What happened to a single workout, so that the weekly plan itself stays the same. */
@Entity(
    tableName = "plan_change",
    foreignKeys = [
        ForeignKey(
            entity = PlanEntity::class,
            parentColumns = ["id"],
            childColumns = ["plan_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("plan_id", "original_date", unique = true)],
)
data class PlanChangeEntity(
    @PrimaryKey val id: String,
    @ColumnInfo("plan_id") val planId: String,
    @ColumnInfo("original_date") val originalDate: LocalDate,
    val action: PlanAction,
    /** Only for a workout that was moved. */
    @ColumnInfo("new_date") val newDate: LocalDate?,
    @ColumnInfo("updated_at") val updatedAt: Instant,
)
