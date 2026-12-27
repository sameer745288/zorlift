package io.github.sameer745288.zorlift.data.training

import android.database.SQLException
import androidx.room3.withReadTransaction
import androidx.room3.withWriteTransaction
import io.github.sameer745288.zorlift.data.database.RoutineExerciseEntity
import io.github.sameer745288.zorlift.data.database.SessionExerciseEntity
import io.github.sameer745288.zorlift.data.database.SessionExerciseWithName
import io.github.sameer745288.zorlift.data.database.SetEntryEntity
import io.github.sameer745288.zorlift.data.database.WorkoutSessionEntity
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.training.EquipmentGroup
import io.github.sameer745288.zorlift.domain.training.LiveExercise
import io.github.sameer745288.zorlift.domain.training.LiveWorkout
import io.github.sameer745288.zorlift.domain.training.LoadType
import io.github.sameer745288.zorlift.domain.training.LogResult
import io.github.sameer745288.zorlift.domain.training.LoggedSet
import io.github.sameer745288.zorlift.domain.training.RecordedExercise
import io.github.sameer745288.zorlift.domain.training.RecordedSet
import io.github.sameer745288.zorlift.domain.training.WorkoutRecord
import io.github.sameer745288.zorlift.domain.training.WorkoutRepository
import io.github.sameer745288.zorlift.domain.training.WorkoutSummary
import io.github.sameer745288.zorlift.domain.training.summary
import io.github.sameer745288.zorlift.domain.training.usesWeight
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

class RoomWorkoutRepository(
    private val database: ZorliftDatabase,
    private val clock: Clock,
    /** Asked each time, because the user may travel while the app is running. */
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) : WorkoutRepository {
    private val workouts = database.workouts()

    /** Read in one transaction, so that a new set and its rest always arrive together. */
    override val live: Flow<LiveWorkout?> =
        database.invalidationTracker
            .createFlow("workout_session", "session_exercise", "set_entry", "exercise")
            .map { database.withReadTransaction { readLive() } }
            .distinctUntilChanged()

    override suspend fun start(routineId: String): Boolean =
        try {
            database.withWriteTransaction { if (workouts.openSession() == null) startNew(routineId) }
            true
        } catch (_: SQLException) {
            false
        }

    private suspend fun startNew(routineId: String) {
        val routine = requireNotNull(database.routines().byId(routineId)) { "No routine $routineId" }
        val now = clock.instant()
        val session =
            WorkoutSessionEntity(
                id = newId(),
                routineId = routine.id,
                routineName = routine.name,
                startedAt = now,
                endedAt = null,
                localDate = now.atZone(zone()).toLocalDate(),
                restEndsAt = null,
                note = null,
                updatedAt = now,
            )
        workouts.insert(session)
        database.routines().exercises(routineId).forEach { workouts.insert(it.copyInto(session.id)) }
    }

    override suspend fun log(
        exerciseId: String,
        position: Int,
        set: LoggedSet,
        restSeconds: Int?,
    ): LogResult =
        try {
            database.withWriteTransaction {
                val now = clock.instant()
                val entry =
                    SetEntryEntity(
                        id = newId(),
                        sessionExerciseId = exerciseId,
                        position = position,
                        type = set.type,
                        weightGrams = set.weightGrams,
                        reps = set.reps,
                        seconds = set.seconds,
                        repsLeft = set.repsLeft,
                        bodyweightGrams = workouts.latestBodyweight(),
                        confirmedAt = now,
                        updatedAt = now,
                    )
                if (workouts.insertIfNew(entry) == -1L) return@withWriteTransaction LogResult.AlreadyLogged
                workouts.changeRestEnd(end = restSeconds?.let { now.plusSeconds(it.toLong()) }, now = now)
                LogResult.Logged
            }
        } catch (_: SQLException) {
            LogResult.NotSaved
        }

    override suspend fun changeRestEnd(end: Instant?) = workouts.changeRestEnd(end, clock.instant())

    override suspend fun summary(): WorkoutSummary? =
        database.withReadTransaction {
            val session = workouts.openSession() ?: return@withReadTransaction null
            val last = session.routineId?.let { workouts.lastFinished(it) }
            session.toRecord().summary(last?.toRecord())
        }

    override suspend fun finish(): Boolean =
        try {
            database.withWriteTransaction {
                val session = workouts.openSession() ?: return@withWriteTransaction
                val lastSetAt = workouts.lastSetAt(session.id)
                if (lastSetAt == null) {
                    workouts.delete(session.id)
                } else {
                    workouts.finish(session.id, end = lastSetAt, now = clock.instant())
                }
            }
            true
        } catch (_: SQLException) {
            false
        }

    private suspend fun WorkoutSessionEntity.toRecord() =
        WorkoutRecord(
            startedAt = startedAt,
            date = localDate,
            lastSetAt = workouts.lastSetAt(id) ?: startedAt,
            exercises = workouts.exercises(id).map { it.toRecord(workouts.sets(it.target.id)) },
        )

    private suspend fun readLive(): LiveWorkout? {
        val session = workouts.openSession() ?: return null
        return LiveWorkout(
            id = session.id,
            routineName = session.routineName,
            changedAt = session.updatedAt,
            restEndsAt = session.restEndsAt,
            lastLoggedId = workouts.lastLogged(session.id),
            exercises =
                workouts.exercises(session.id).map { exercise ->
                    exercise.toLive(
                        logged = workouts.sets(exercise.target.id),
                        lastTime = workouts.lastTime(exercise.target.exerciseId),
                    )
                },
        )
    }

    private fun newId() = UUID.randomUUID().toString()

    private fun RoutineExerciseEntity.copyInto(sessionId: String) =
        SessionExerciseEntity(
            id = newId(),
            sessionId = sessionId,
            exerciseId = exerciseId,
            position = position,
            sets = sets,
            repsMin = repsMin,
            repsMax = repsMax,
            secondsTarget = secondsTarget,
            restSeconds = restSeconds,
            startWeightGrams = startWeightGrams,
            supersetGroup = supersetGroup,
            swappedFromId = null,
        )
}

private fun SessionExerciseWithName.toLive(
    logged: List<SetEntryEntity>,
    lastTime: List<SetEntryEntity>,
) = LiveExercise(
    id = target.id,
    exerciseId = target.exerciseId,
    name = name,
    logType = logType,
    usesBarbell = equipmentGroup == EquipmentGroup.BARBELL,
    usesWeight = usesWeight(logType, loadType),
    perHand = perHand,
    needsWeight = loadType == LoadType.EXTERNAL,
    plannedSets = target.sets,
    repsMax = target.repsMax,
    secondsTarget = target.secondsTarget,
    restSeconds = target.restSeconds,
    startWeightGrams = target.startWeightGrams,
    supersetGroup = target.supersetGroup,
    logged = logged.map { it.toLogged() },
    lastTime = lastTime.map { it.toLogged() },
)

private fun SessionExerciseWithName.toRecord(sets: List<SetEntryEntity>) =
    RecordedExercise(
        exerciseId = target.exerciseId,
        name = name,
        logType = logType,
        loadType = loadType,
        perHand = perHand,
        sets = sets.map { RecordedSet(it.type, it.weightGrams, it.reps, it.bodyweightGrams, it.seconds) },
    )

private fun SetEntryEntity.toLogged() = LoggedSet(type, weightGrams, reps, repsLeft, seconds)
