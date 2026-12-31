package io.github.sameer745288.zorlift.data.database

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Embedded
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Update
import androidx.room3.Upsert
import io.github.sameer745288.zorlift.domain.training.EquipmentGroup
import io.github.sameer745288.zorlift.domain.training.LoadType
import io.github.sameer745288.zorlift.domain.training.LogType
import java.time.Instant
import java.time.LocalDate

data class SessionExerciseWithName(
    @Embedded val target: SessionExerciseEntity,
    val name: String,
    @ColumnInfo("equipment_group") val equipmentGroup: EquipmentGroup,
    @ColumnInfo("per_hand") val perHand: Boolean,
    @ColumnInfo("log_type") val logType: LogType,
    @ColumnInfo("load_type") val loadType: LoadType,
    @ColumnInfo("demo_id") val demoId: String?,
)

data class FinishedWorkoutRow(
    val id: String,
    @ColumnInfo("routine_id") val routineId: String?,
    @ColumnInfo("routine_name") val routineName: String,
    @ColumnInfo("local_date") val localDate: LocalDate,
    @ColumnInfo("started_at") val startedAt: Instant,
    @ColumnInfo("ended_at") val endedAt: Instant,
    val sets: Int,
)

data class ExerciseName(
    val id: String,
    val name: String,
    @ColumnInfo("log_type") val logType: LogType,
    @ColumnInfo("load_type") val loadType: LoadType,
)

/** An exercise in one workout. */
data class DoneExerciseRow(
    val place: Long,
    @ColumnInfo("exercise_id") val exerciseId: String,
    @ColumnInfo("session_id") val sessionId: String,
    @ColumnInfo("local_date") val localDate: LocalDate,
)

/** Only numbers, because the sets of many years are read at once. */
data class WorkingSetRow(
    /** The [DoneExerciseRow] it belongs to. */
    val place: Long,
    @ColumnInfo("weight_g") val weightGrams: Int?,
    val reps: Int?,
    val seconds: Int?,
    @ColumnInfo("bodyweight_g") val bodyweightGrams: Int?,
)

data class ExportRow(
    @ColumnInfo("local_date") val localDate: LocalDate,
    @ColumnInfo("routine_name") val routineName: String,
    val name: String,
    @ColumnInfo("per_hand") val perHand: Boolean,
    @Embedded val set: SetEntryEntity,
)

@Dao
interface WorkoutDao {
    @Insert
    suspend fun insert(session: WorkoutSessionEntity)

    @Insert
    suspend fun insert(exercise: SessionExerciseEntity)

    @Insert
    suspend fun insert(set: SetEntryEntity)

    /** Returns -1 when this position is already taken. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfNew(set: SetEntryEntity): Long

    @Upsert
    suspend fun save(exercises: List<SessionExerciseEntity>)

    /** Its sets go with it, so only for one without any. */
    @Query("DELETE FROM session_exercise WHERE id = :id")
    suspend fun deleteExercise(id: String)

    @Query("UPDATE workout_session SET updated_at = :now WHERE ended_at IS NULL")
    suspend fun touch(now: Instant)

    @Query("SELECT * FROM workout_session WHERE id = :id")
    suspend fun session(id: String): WorkoutSessionEntity?

    @Query("SELECT * FROM workout_session WHERE ended_at IS NULL ORDER BY started_at DESC LIMIT 1")
    suspend fun openSession(): WorkoutSessionEntity?

    @Query(
        """
        SELECT * FROM workout_session WHERE routine_id = :routineId AND ended_at IS NOT NULL
        ORDER BY started_at DESC LIMIT 1
        """,
    )
    suspend fun lastFinished(routineId: String): WorkoutSessionEntity?

    @Query(
        """
        SELECT id, routine_id, routine_name, local_date, started_at, ended_at, (
            SELECT COUNT(*) FROM set_entry
            JOIN session_exercise ON session_exercise.id = set_entry.session_exercise_id
            WHERE session_exercise.session_id = workout_session.id AND set_entry.type = 'WORKING'
        ) AS sets
        FROM workout_session WHERE ended_at IS NOT NULL
        ORDER BY local_date DESC, started_at DESC
        """,
    )
    suspend fun finished(): List<FinishedWorkoutRow>

    @Query(
        """
        SELECT session_exercise.*, exercise.name, exercise.equipment_group, exercise.per_hand, exercise.log_type,
            exercise.load_type, exercise.demo_id
        FROM session_exercise JOIN exercise ON exercise.id = session_exercise.exercise_id
        WHERE session_id = :sessionId ORDER BY position
        """,
    )
    suspend fun exercises(sessionId: String): List<SessionExerciseWithName>

    @Query("SELECT * FROM session_exercise WHERE exercise_id = :exerciseId")
    suspend fun uses(exerciseId: String): List<SessionExerciseEntity>

    @Query("SELECT * FROM set_entry WHERE session_exercise_id = :sessionExerciseId ORDER BY position")
    suspend fun sets(sessionExerciseId: String): List<SetEntryEntity>

    @Query("SELECT * FROM set_entry WHERE id = :id")
    suspend fun set(id: String): SetEntryEntity?

    @Update
    suspend fun update(set: SetEntryEntity)

    @Query("DELETE FROM set_entry WHERE id = :id")
    suspend fun deleteSet(id: String)

    /** The workout that a set belongs to. */
    @Query(
        """
        SELECT workout_session.* FROM workout_session
        JOIN session_exercise ON session_exercise.session_id = workout_session.id
        WHERE session_exercise.id = :sessionExerciseId
        """,
    )
    suspend fun sessionOf(sessionExerciseId: String): WorkoutSessionEntity?

    /** The working sets of the latest finished workout with this exercise, from any routine. */
    @Query(
        """
        SELECT * FROM set_entry WHERE type = 'WORKING' AND session_exercise_id = (
            SELECT session_exercise.id FROM session_exercise
            JOIN workout_session ON workout_session.id = session_exercise.session_id
            WHERE session_exercise.exercise_id = :exerciseId AND workout_session.ended_at IS NOT NULL
                AND EXISTS (
                    SELECT 1 FROM set_entry
                    WHERE set_entry.session_exercise_id = session_exercise.id AND set_entry.type = 'WORKING'
                )
            ORDER BY workout_session.started_at DESC, session_exercise.position DESC LIMIT 1
        )
        ORDER BY position
        """,
    )
    suspend fun lastTime(exerciseId: String): List<SetEntryEntity>

    /** The latest workout with a working set of this exercise. From any routine when [routineId] is null. */
    @Query(
        """
        SELECT session_exercise.* FROM session_exercise
        JOIN workout_session ON workout_session.id = session_exercise.session_id
        WHERE session_exercise.exercise_id = :exerciseId AND (workout_session.ended_at IS NOT NULL OR :withOpen)
            AND (:routineId IS NULL OR workout_session.routine_id = :routineId)
            AND EXISTS (
                SELECT 1 FROM set_entry
                WHERE set_entry.session_exercise_id = session_exercise.id AND set_entry.type = 'WORKING'
            )
        ORDER BY workout_session.started_at DESC, session_exercise.position DESC LIMIT 1
        """,
    )
    suspend fun latest(
        exerciseId: String,
        routineId: String? = null,
        withOpen: Boolean = false,
    ): SessionExerciseEntity?

    @Query("SELECT id, name, log_type, load_type FROM exercise")
    suspend fun exerciseNames(): List<ExerciseName>

    /** The oldest first. For every exercise when [exerciseId] is null. */
    @Query(
        """
        SELECT session_exercise.rowid AS place, session_exercise.exercise_id, session_exercise.session_id,
            workout_session.local_date
        FROM session_exercise
        JOIN workout_session ON workout_session.id = session_exercise.session_id
        WHERE (workout_session.ended_at IS NOT NULL OR :withOpen)
            AND (:exerciseId IS NULL OR session_exercise.exercise_id = :exerciseId)
        ORDER BY workout_session.local_date, workout_session.started_at, session_exercise.position
        """,
    )
    suspend fun doneExercises(
        exerciseId: String?,
        withOpen: Boolean,
    ): List<DoneExerciseRow>

    /**
     * Also those of an open workout. For every exercise when [exerciseId] is null.
     * The CROSS JOIN makes SQLite go through the exercises first, where the sets are already in order.
     */
    @Query(
        """
        SELECT session_exercise.rowid AS place, set_entry.weight_g, set_entry.reps, set_entry.seconds,
            set_entry.bodyweight_g
        FROM session_exercise
        CROSS JOIN set_entry ON set_entry.session_exercise_id = session_exercise.id
        WHERE set_entry.type = 'WORKING' AND (:exerciseId IS NULL OR session_exercise.exercise_id = :exerciseId)
        ORDER BY session_exercise.rowid, set_entry.position
        """,
    )
    suspend fun workingSets(exerciseId: String?): List<WorkingSetRow>

    /** From finished workouts, in the order they were done. */
    @Query(
        """
        SELECT workout_session.local_date, workout_session.routine_name, exercise.name, exercise.per_hand, set_entry.*
        FROM set_entry
        JOIN session_exercise ON session_exercise.id = set_entry.session_exercise_id
        JOIN workout_session ON workout_session.id = session_exercise.session_id
        JOIN exercise ON exercise.id = session_exercise.exercise_id
        WHERE workout_session.ended_at IS NOT NULL
        ORDER BY workout_session.local_date, workout_session.started_at, session_exercise.position, set_entry.position
        """,
    )
    suspend fun everySet(): List<ExportRow>

    @Query("UPDATE workout_session SET rest_ends_at = :end, updated_at = :now WHERE ended_at IS NULL")
    suspend fun changeRestEnd(
        end: Instant?,
        now: Instant,
    )

    @Query("UPDATE workout_session SET ended_at = :end, rest_ends_at = NULL, updated_at = :now WHERE id = :id")
    suspend fun finish(
        id: String,
        end: Instant,
        now: Instant,
    )

    @Query(
        """
        SELECT MAX(confirmed_at) FROM set_entry
        JOIN session_exercise ON session_exercise.id = set_entry.session_exercise_id
        WHERE session_id = :sessionId
        """,
    )
    suspend fun lastSetAt(sessionId: String): Instant?

    @Query(
        """
        SELECT session_exercise_id FROM set_entry
        JOIN session_exercise ON session_exercise.id = set_entry.session_exercise_id
        WHERE session_id = :sessionId ORDER BY confirmed_at DESC, set_entry.rowid DESC LIMIT 1
        """,
    )
    suspend fun lastLogged(sessionId: String): String?

    @Query("DELETE FROM workout_session WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT value FROM body_measurement WHERE kind = 'WEIGHT' ORDER BY measured_at DESC LIMIT 1")
    suspend fun latestBodyweight(): Int?
}
