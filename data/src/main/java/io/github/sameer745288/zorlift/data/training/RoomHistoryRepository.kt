package io.github.sameer745288.zorlift.data.training

import android.database.SQLException
import androidx.room3.withReadTransaction
import androidx.room3.withWriteTransaction
import io.github.sameer745288.zorlift.data.database.DoneExerciseRow
import io.github.sameer745288.zorlift.data.database.ExerciseName
import io.github.sameer745288.zorlift.data.database.FinishedWorkoutRow
import io.github.sameer745288.zorlift.data.database.SessionExerciseEntity
import io.github.sameer745288.zorlift.data.database.SessionExerciseWithName
import io.github.sameer745288.zorlift.data.database.SetEntryEntity
import io.github.sameer745288.zorlift.data.database.WorkingSetRow
import io.github.sameer745288.zorlift.data.database.WorkoutSessionEntity
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.training.DeletedSet
import io.github.sameer745288.zorlift.domain.training.ExerciseHistory
import io.github.sameer745288.zorlift.domain.training.ExerciseWorkout
import io.github.sameer745288.zorlift.domain.training.FinishedWorkout
import io.github.sameer745288.zorlift.domain.training.HistoryRepository
import io.github.sameer745288.zorlift.domain.training.LoadType
import io.github.sameer745288.zorlift.domain.training.LoggedSet
import io.github.sameer745288.zorlift.domain.training.PastExercise
import io.github.sameer745288.zorlift.domain.training.PastSet
import io.github.sameer745288.zorlift.domain.training.PastWorkout
import io.github.sameer745288.zorlift.domain.training.RecordedSet
import io.github.sameer745288.zorlift.domain.training.SetType
import io.github.sameer745288.zorlift.domain.training.minutesBetween
import io.github.sameer745288.zorlift.domain.training.usesWeight
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.time.Clock

class RoomHistoryRepository(
    private val database: ZorliftDatabase,
    private val clock: Clock,
    /** With many years of sets this is too much for the main thread, which draws the screen. */
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : HistoryRepository {
    private val dao = database.workouts()

    override val workouts: Flow<List<FinishedWorkout>> =
        database.invalidationTracker
            .createFlow("workout_session", "session_exercise", "set_entry")
            .map { dao.finished().map(FinishedWorkoutRow::toWorkout) }
            .distinctUntilChanged()
            .flowOn(dispatcher)

    override fun workout(id: String): Flow<PastWorkout?> =
        database.invalidationTracker
            .createFlow("workout_session", "session_exercise", "set_entry", "exercise")
            .map { database.withReadTransaction { read(id) } }
            .distinctUntilChanged()

    override val exercises: Flow<List<ExerciseHistory>> = histories(exerciseId = null)

    override fun exercise(
        id: String,
        withOpenWorkout: Boolean,
    ): Flow<ExerciseHistory?> = histories(id, withOpenWorkout).map { it.firstOrNull() }

    private fun histories(
        exerciseId: String?,
        withOpen: Boolean = false,
    ): Flow<List<ExerciseHistory>> =
        database.invalidationTracker
            .createFlow("workout_session", "session_exercise", "set_entry", "exercise")
            .map { database.withReadTransaction { readHistories(exerciseId, withOpen) } }
            .distinctUntilChanged()
            .flowOn(dispatcher)

    /** In three steps, because repeating the name and the date for each set takes several times as long. */
    private suspend fun readHistories(
        exerciseId: String?,
        withOpen: Boolean,
    ): List<ExerciseHistory> {
        val sets = dao.workingSets(exerciseId).groupBy({ it.place }, WorkingSetRow::toRecorded)
        val exercises = dao.exerciseNames().associateBy { it.id }
        return dao
            .doneExercises(exerciseId, withOpen)
            .filter { it.place in sets }
            .groupBy { it.exerciseId }
            .map { (id, done) -> exercises.getValue(id).toHistory(done, sets) }
    }

    private suspend fun read(id: String): PastWorkout? {
        val session = dao.session(id) ?: return null
        val end = session.endedAt ?: return null
        val exercises = dao.exercises(id).map { it.toPast(dao.sets(it.target.id)) }.filter { it.sets.isNotEmpty() }
        return PastWorkout(
            summary =
                FinishedWorkout(
                    id = id,
                    routineName = session.routineName,
                    date = session.localDate,
                    minutes = minutesBetween(session.startedAt, end),
                    sets = exercises.sumOf { exercise -> exercise.sets.count { it.number != null } },
                    routineId = session.routineId,
                ),
            exercises = exercises,
        )
    }

    override suspend fun correct(
        setId: String,
        set: LoggedSet,
    ): Boolean =
        try {
            database.withWriteTransaction {
                val old = dao.set(setId) ?: return@withWriteTransaction false
                dao.update(
                    old.copy(
                        type = set.type,
                        weightGrams = set.weightGrams,
                        reps = set.reps,
                        seconds = set.seconds,
                        repsLeft = set.repsLeft,
                        updatedAt = clock.instant(),
                    ),
                )
                true
            }
        } catch (_: SQLException) {
            false
        }

    override suspend fun delete(setId: String): DeletedSet? =
        try {
            database.withWriteTransaction {
                val set = dao.set(setId) ?: return@withWriteTransaction null
                val session = dao.sessionOf(set.sessionExerciseId) ?: return@withWriteTransaction null
                val exercises = dao.exercises(session.id).map { it.target }
                dao.deleteSet(setId)
                if (exercises.any { dao.sets(it.id).isNotEmpty() }) {
                    DeletedRows(set)
                } else {
                    dao.delete(session.id)
                    DeletedRows(set, session, exercises)
                }
            }
        } catch (_: SQLException) {
            null
        }

    override suspend fun putBack(deleted: DeletedSet): Boolean {
        val rows = deleted as DeletedRows
        return try {
            database.withWriteTransaction {
                rows.session?.let { dao.insert(it) }
                rows.exercises.forEach { dao.insert(it) }
                dao.insert(rows.set)
            }
            true
        } catch (_: SQLException) {
            false
        }
    }
}

/** The same exercise can be in a workout twice. */
private fun ExerciseName.toHistory(
    done: List<DoneExerciseRow>,
    sets: Map<Long, List<RecordedSet>>,
) = ExerciseHistory(
    exerciseId = id,
    name = name,
    logType = logType,
    loadType = loadType,
    workouts =
        done.groupBy { it.sessionId }.map { (workoutId, places) ->
            ExerciseWorkout(workoutId, places.first().localDate, places.flatMap { sets.getValue(it.place) })
        },
)

private fun WorkingSetRow.toRecorded() = RecordedSet(SetType.WORKING, weightGrams, reps, bodyweightGrams, seconds)

private data class DeletedRows(
    val set: SetEntryEntity,
    /** Only when the workout went with it. */
    val session: WorkoutSessionEntity? = null,
    val exercises: List<SessionExerciseEntity> = emptyList(),
) : DeletedSet

private fun FinishedWorkoutRow.toWorkout() =
    FinishedWorkout(
        id = id,
        routineName = routineName,
        date = localDate,
        minutes = minutesBetween(startedAt, endedAt),
        sets = sets,
        routineId = routineId,
    )

private fun SessionExerciseWithName.toPast(sets: List<SetEntryEntity>): PastExercise {
    var number = 0
    return PastExercise(
        id = target.id,
        name = name,
        logType = logType,
        usesWeight = usesWeight(logType, loadType),
        needsWeight = loadType == LoadType.EXTERNAL,
        sets = sets.map { PastSet(it.id, if (it.type == SetType.WORKING) ++number else null, it.toLogged()) },
    )
}
