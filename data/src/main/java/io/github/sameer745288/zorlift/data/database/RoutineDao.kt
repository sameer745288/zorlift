package io.github.sameer745288.zorlift.data.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query

@Dao
interface RoutineDao {
    @Insert
    suspend fun insert(routine: RoutineEntity)

    @Insert
    suspend fun insert(exercise: RoutineExerciseEntity)

    @Query("SELECT * FROM routine WHERE id = :id")
    suspend fun byId(id: String): RoutineEntity?

    @Query("SELECT * FROM routine_exercise WHERE routine_id = :routineId ORDER BY position")
    suspend fun exercises(routineId: String): List<RoutineExerciseEntity>
}
