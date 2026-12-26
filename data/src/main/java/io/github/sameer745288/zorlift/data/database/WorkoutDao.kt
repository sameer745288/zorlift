package io.github.sameer745288.zorlift.data.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query

@Dao
interface WorkoutDao {
    @Insert
    suspend fun insert(session: WorkoutSessionEntity)

    @Insert
    suspend fun insert(exercise: SessionExerciseEntity)

    @Insert
    suspend fun insert(set: SetEntryEntity)

    @Query("SELECT * FROM workout_session WHERE id = :id")
    suspend fun session(id: String): WorkoutSessionEntity?

    @Query("SELECT * FROM set_entry WHERE session_exercise_id = :sessionExerciseId ORDER BY position")
    suspend fun sets(sessionExerciseId: String): List<SetEntryEntity>
}
