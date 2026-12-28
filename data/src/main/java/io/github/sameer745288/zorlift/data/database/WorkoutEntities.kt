package io.github.sameer745288.zorlift.data.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import io.github.sameer745288.zorlift.domain.training.SetType
import io.github.sameer745288.zorlift.domain.training.StepAnswer
import java.time.Instant
import java.time.LocalDate

@Entity(
    tableName = "workout_session",
    foreignKeys = [
        ForeignKey(
            entity = RoutineEntity::class,
            parentColumns = ["id"],
            childColumns = ["routine_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("routine_id"), Index("local_date")],
)
data class WorkoutSessionEntity(
    @PrimaryKey val id: String,
    @ColumnInfo("routine_id") val routineId: String?,
    /** Copied, so that renaming the routine does not rename past workouts. */
    @ColumnInfo("routine_name") val routineName: String,
    @ColumnInfo("started_at") val startedAt: Instant,
    /** Null while the workout is still open. */
    @ColumnInfo("ended_at") val endedAt: Instant?,
    /** The date the user saw. It stays the same after a change of time zone. */
    @ColumnInfo("local_date") val localDate: LocalDate,
    /** The rest timer counts down to this moment, so closing the app loses nothing. */
    @ColumnInfo("rest_ends_at") val restEndsAt: Instant?,
    val note: String?,
    @ColumnInfo("updated_at") val updatedAt: Instant,
)

/** The targets are copied from the routine, so that editing the routine changes no past workout. */
@Entity(
    tableName = "session_exercise",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["session_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exercise_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["swapped_from_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("session_id"), Index("exercise_id"), Index("swapped_from_id")],
)
data class SessionExerciseEntity(
    @PrimaryKey val id: String,
    @ColumnInfo("session_id") val sessionId: String,
    @ColumnInfo("exercise_id") val exerciseId: String,
    val position: Int,
    val sets: Int,
    @ColumnInfo("reps_min") val repsMin: Int?,
    @ColumnInfo("reps_max") val repsMax: Int?,
    @ColumnInfo("seconds_target") val secondsTarget: Int?,
    @ColumnInfo("rest_seconds") val restSeconds: Int,
    @ColumnInfo("start_weight_g") val startWeightGrams: Int?,
    @ColumnInfo("superset_group") val supersetGroup: Int?,
    /** What the routine had here, also after a second swap. Null when that is what was done. */
    @ColumnInfo("swapped_from_id") val swappedFromId: String?,
    /** What the user said when this workout showed that more is possible. */
    @ColumnInfo("step_answer") val stepAnswer: StepAnswer?,
)

/** One logged set. The unique position means that two quick taps cannot log the same set twice. */
@Entity(
    tableName = "set_entry",
    foreignKeys = [
        ForeignKey(
            entity = SessionExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["session_exercise_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("session_exercise_id", "position", unique = true)],
)
data class SetEntryEntity(
    @PrimaryKey val id: String,
    @ColumnInfo("session_exercise_id") val sessionExerciseId: String,
    val position: Int,
    val type: SetType,
    @ColumnInfo("weight_g") val weightGrams: Int?,
    val reps: Int?,
    val seconds: Int?,
    /** 0 to 3, where 3 means three or more. */
    @ColumnInfo("reps_left") val repsLeft: Int?,
    /** The latest weigh-in when the set was logged. */
    @ColumnInfo("bodyweight_g") val bodyweightGrams: Int?,
    @ColumnInfo("confirmed_at") val confirmedAt: Instant,
    @ColumnInfo("updated_at") val updatedAt: Instant,
)
