package io.github.sameer745288.zorlift.data.database

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Embedded
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Upsert
import io.github.sameer745288.zorlift.domain.training.EquipmentGroup
import io.github.sameer745288.zorlift.domain.training.LoadType
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.MuscleGroup
import java.time.Instant
import java.time.LocalDate

data class RoutineSummaryRow(
    val id: String,
    val name: String,
    val exercises: Int,
    val sets: Int,
    @ColumnInfo("last_started_at") val lastStartedAt: Instant?,
    @ColumnInfo("last_date") val lastDate: LocalDate?,
)

data class RoutineExerciseWithName(
    @Embedded val target: RoutineExerciseEntity,
    val name: String,
    @ColumnInfo("muscle_group") val muscleGroup: MuscleGroup,
    @ColumnInfo("equipment_group") val equipmentGroup: EquipmentGroup,
    @ColumnInfo("log_type") val logType: LogType,
    @ColumnInfo("load_type") val loadType: LoadType,
    @ColumnInfo("demo_id") val demoId: String?,
)

@Dao
interface RoutineDao {
    @Insert
    suspend fun insert(routine: RoutineEntity)

    @Insert
    suspend fun insert(exercise: RoutineExerciseEntity)

    @Upsert
    suspend fun save(routine: RoutineEntity)

    @Upsert
    suspend fun save(exercises: List<RoutineExerciseEntity>)

    @Query("SELECT * FROM routine WHERE id = :id")
    suspend fun byId(id: String): RoutineEntity?

    @Query("SELECT * FROM routine_exercise WHERE routine_id = :routineId ORDER BY position")
    suspend fun exercises(routineId: String): List<RoutineExerciseEntity>

    @Query(
        """
        SELECT routine_exercise.*, exercise.name, exercise.muscle_group, exercise.equipment_group,
            exercise.log_type, exercise.load_type, exercise.demo_id
        FROM routine_exercise JOIN exercise ON exercise.id = routine_exercise.exercise_id
        WHERE routine_id = :routineId ORDER BY routine_exercise.position
        """,
    )
    suspend fun exercisesWithNames(routineId: String): List<RoutineExerciseWithName>

    @Query("SELECT * FROM routine_exercise WHERE exercise_id = :exerciseId")
    suspend fun uses(exerciseId: String): List<RoutineExerciseEntity>

    @Query("DELETE FROM routine_exercise WHERE routine_id = :routineId AND id NOT IN (:keep)")
    suspend fun deleteExercisesExcept(
        routineId: String,
        keep: List<String>,
    )

    @Query(
        """
        SELECT routine.id, routine.name, COUNT(routine_exercise.id) AS exercises,
            COALESCE(SUM(routine_exercise.sets), 0) AS sets,
            (SELECT started_at FROM workout_session WHERE routine_id = routine.id AND ended_at IS NOT NULL
                ORDER BY started_at DESC LIMIT 1) AS last_started_at,
            (SELECT local_date FROM workout_session WHERE routine_id = routine.id AND ended_at IS NOT NULL
                ORDER BY started_at DESC LIMIT 1) AS last_date
        FROM routine LEFT JOIN routine_exercise ON routine_exercise.routine_id = routine.id
        WHERE routine.archived_at IS NULL
        GROUP BY routine.id
        ORDER BY routine.position, routine.created_at
        """,
    )
    suspend fun summaries(): List<RoutineSummaryRow>

    @Query("SELECT COALESCE(MAX(position) + 1, 0) FROM routine")
    suspend fun nextPosition(): Int

    @Query("UPDATE routine SET position = :position, updated_at = :now WHERE id = :id AND position != :position")
    suspend fun move(
        id: String,
        position: Int,
        now: Instant,
    )

    @Query("UPDATE routine SET archived_at = :now, updated_at = :now WHERE id = :id")
    suspend fun archive(
        id: String,
        now: Instant,
    )
}
