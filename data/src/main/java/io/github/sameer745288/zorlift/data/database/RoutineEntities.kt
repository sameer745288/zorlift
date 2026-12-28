package io.github.sameer745288.zorlift.data.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import io.github.sameer745288.zorlift.domain.training.Progression
import java.time.Instant

@Entity(tableName = "routine")
data class RoutineEntity(
    @PrimaryKey val id: String,
    val name: String,
    val position: Int,
    @ColumnInfo("archived_at") val archivedAt: Instant?,
    @ColumnInfo("created_at") val createdAt: Instant,
    @ColumnInfo("updated_at") val updatedAt: Instant,
)

/** One exercise in a routine, with one set of targets for all its sets. */
@Entity(
    tableName = "routine_exercise",
    foreignKeys = [
        ForeignKey(
            entity = RoutineEntity::class,
            parentColumns = ["id"],
            childColumns = ["routine_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exercise_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("routine_id"), Index("exercise_id")],
)
data class RoutineExerciseEntity(
    @PrimaryKey val id: String,
    @ColumnInfo("routine_id") val routineId: String,
    @ColumnInfo("exercise_id") val exerciseId: String,
    val position: Int,
    val sets: Int,
    @ColumnInfo("reps_min") val repsMin: Int?,
    @ColumnInfo("reps_max") val repsMax: Int?,
    @ColumnInfo("seconds_target") val secondsTarget: Int?,
    @ColumnInfo("rest_seconds") val restSeconds: Int,
    @ColumnInfo("start_weight_g") val startWeightGrams: Int?,
    /** Exercises with the same number are done as a superset. */
    @ColumnInfo("superset_group") val supersetGroup: Int?,
    val progression: Progression,
    /** Null is the usual step of the unit that the user sees. */
    @ColumnInfo("weight_step_g") val weightStepGrams: Int?,
    @ColumnInfo("created_at") val createdAt: Instant,
    @ColumnInfo("updated_at") val updatedAt: Instant,
)
