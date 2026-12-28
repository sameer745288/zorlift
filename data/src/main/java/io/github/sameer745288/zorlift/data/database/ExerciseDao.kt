package io.github.sameer745288.zorlift.data.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Upsert

@Dao
interface ExerciseDao {
    @Insert
    suspend fun insert(exercise: ExerciseEntity)

    @Upsert
    suspend fun save(exercise: ExerciseEntity)

    @Query("SELECT * FROM exercise WHERE id = :id")
    suspend fun byId(id: String): ExerciseEntity?

    @Query("SELECT * FROM exercise WHERE archived_at IS NULL ORDER BY is_built_in DESC, position, name")
    suspend fun library(): List<ExerciseEntity>

    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM set_entry JOIN session_exercise ON session_exercise.id = set_entry.session_exercise_id
            WHERE session_exercise.exercise_id = :id
        )
        """,
    )
    suspend fun hasSets(id: String): Boolean

    @Query("SELECT * FROM exercise_muscle ORDER BY exercise_id, position")
    suspend fun muscles(): List<ExerciseMuscleEntity>

    @Query("SELECT * FROM exercise_muscle WHERE exercise_id = :exerciseId ORDER BY position")
    suspend fun muscles(exerciseId: String): List<ExerciseMuscleEntity>

    @Insert
    suspend fun insertMuscles(muscles: List<ExerciseMuscleEntity>)

    @Query("DELETE FROM exercise_muscle WHERE exercise_id = :exerciseId")
    suspend fun deleteMuscles(exerciseId: String)

    @Query("SELECT * FROM exercise_need WHERE exercise_id = :exerciseId ORDER BY item")
    suspend fun needs(exerciseId: String): List<ExerciseNeedEntity>

    @Query("SELECT * FROM exercise_need")
    suspend fun needs(): List<ExerciseNeedEntity>

    @Insert
    suspend fun insertNeeds(needs: List<ExerciseNeedEntity>)

    @Query("DELETE FROM exercise_need WHERE exercise_id = :exerciseId")
    suspend fun deleteNeeds(exerciseId: String)

    @Query("SELECT item FROM owned_equipment")
    suspend fun ownedEquipment(): List<String>

    @Insert
    suspend fun insertOwnedEquipment(equipment: List<OwnedEquipmentEntity>)

    @Query("DELETE FROM owned_equipment")
    suspend fun deleteOwnedEquipment()
}
