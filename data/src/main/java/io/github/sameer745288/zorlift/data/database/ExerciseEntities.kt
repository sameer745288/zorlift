package io.github.sameer745288.zorlift.data.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import java.time.Instant

// The names below are stored in the database. Renaming one needs a migration.

enum class EquipmentGroup { NO_EQUIPMENT, BARBELL, DUMBBELLS, CABLE, MACHINES, KETTLEBELLS, BANDS, BARS, OTHER }

enum class MuscleGroup { CHEST, BACK, LEGS, SHOULDERS, ARMS, CORE }

enum class LogType { WEIGHT_REPS, REPS, TIME }

enum class LoadType { EXTERNAL, BODYWEIGHT_PLUS, ASSISTED, NONE }

enum class MuscleRole { MAIN, HELPING }

/** Archived, never deleted, so that past workouts keep their exercise. */
@Entity(
    tableName = "exercise",
    foreignKeys = [
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["copied_from_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("copied_from_id")],
)
data class ExerciseEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo("equipment_group") val equipmentGroup: EquipmentGroup,
    @ColumnInfo("muscle_group") val muscleGroup: MuscleGroup,
    @ColumnInfo("log_type") val logType: LogType,
    @ColumnInfo("load_type") val loadType: LoadType,
    /** The logged weight is for one hand, so it counts twice in the volume. */
    @ColumnInfo("per_hand") val perHand: Boolean,
    /** One step on each line. */
    val steps: String,
    val tip: String?,
    @ColumnInfo("demo_id") val demoId: String?,
    @ColumnInfo("is_built_in") val isBuiltIn: Boolean,
    @ColumnInfo("copied_from_id") val copiedFromId: String?,
    @ColumnInfo("archived_at") val archivedAt: Instant?,
    @ColumnInfo("created_at") val createdAt: Instant,
    @ColumnInfo("updated_at") val updatedAt: Instant,
)

@Entity(
    tableName = "exercise_muscle",
    primaryKeys = ["exercise_id", "muscle"],
    foreignKeys = [
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exercise_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class ExerciseMuscleEntity(
    @ColumnInfo("exercise_id") val exerciseId: String,
    val muscle: String,
    val role: MuscleRole,
)

/** Something the exercise cannot be done without, such as a bench or a rack. */
@Entity(
    tableName = "exercise_need",
    primaryKeys = ["exercise_id", "item"],
    foreignKeys = [
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exercise_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class ExerciseNeedEntity(
    @ColumnInfo("exercise_id") val exerciseId: String,
    val item: String,
)

@Entity(tableName = "owned_equipment")
data class OwnedEquipmentEntity(
    @PrimaryKey val item: String,
)
