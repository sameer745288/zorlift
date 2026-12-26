package io.github.sameer745288.zorlift.data.database

import androidx.room3.Dao
import androidx.room3.Query

/** Reads whole tables the way the app does, to find values that it could not show. */
@Dao
internal interface EveryRowDao {
    @Query("SELECT * FROM exercise")
    suspend fun exercises(): List<ExerciseEntity>

    @Query("SELECT * FROM exercise_muscle")
    suspend fun exerciseMuscles(): List<ExerciseMuscleEntity>

    @Query("SELECT * FROM exercise_need")
    suspend fun exerciseNeeds(): List<ExerciseNeedEntity>

    @Query("SELECT * FROM owned_equipment")
    suspend fun ownedEquipment(): List<OwnedEquipmentEntity>

    @Query("SELECT * FROM routine")
    suspend fun routines(): List<RoutineEntity>

    @Query("SELECT * FROM routine_exercise")
    suspend fun routineExercises(): List<RoutineExerciseEntity>

    @Query("SELECT * FROM workout_session")
    suspend fun sessions(): List<WorkoutSessionEntity>

    @Query("SELECT * FROM session_exercise")
    suspend fun sessionExercises(): List<SessionExerciseEntity>

    @Query("SELECT * FROM set_entry")
    suspend fun sets(): List<SetEntryEntity>

    @Query("SELECT * FROM body_measurement")
    suspend fun measurements(): List<BodyMeasurementEntity>
}
