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
import io.github.sameer745288.zorlift.domain.training.DEFAULT_SECONDS
import io.github.sameer745288.zorlift.domain.training.EquipmentGroup
import io.github.sameer745288.zorlift.domain.training.LiveExercise
import io.github.sameer745288.zorlift.domain.training.LiveWorkout
import io.github.sameer745288.zorlift.domain.training.LoadType
import io.github.sameer745288.zorlift.domain.training.LogResult
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.LoggedSet
import io.github.sameer745288.zorlift.domain.training.RecordedExercise
import io.github.sameer745288.zorlift.domain.training.RecordedSet
import io.github.sameer745288.zorlift.domain.training.SetType
import io.github.sameer745288.zorlift.domain.training.Targets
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
        write {
            if (workouts.openSession() == null) {
                val routine = requireNotNull(database.routines().byId(routineId)) { "No routine $routineId" }
                val session = startNew(routine.id, routine.name)
                database.routines().exercises(routineId).forEach { workouts.insert(it.copyInto(session)) }
            }
        }

    override suspend fun startWith(
        exerciseId: String,
        name: String,
    ): Boolean =
        write {
            if (workouts.openSession() ==
                null
            ) {
                insertOpenEnded(startNew(routineId = null, name), exerciseId, position = 0)
            }
        }

    override suspend fun add(exerciseId: String): Boolean =
        write {
            val session = workouts.openSession() ?: return@write
            val all = workouts.exercises(session.id).map { it.target }
            val earlier = all.firstOrNull { it.exerciseId == exerciseId }
            if (earlier == null) {
                insertOpenEnded(session.id, exerciseId, position = (all.maxOfOrNull { it.position } ?: -1) + 1)
            } else {
                workouts.save(listOf(earlier.copy(sets = OPEN_ENDED)))
            }
            workouts.touch(clock.instant())
        }

    override suspend fun stop(id: String): Boolean =
        write {
            openExercise(id)?.let { close(it) }
            workouts.touch(clock.instant())
        }

    private suspend fun close(exercise: SessionExerciseEntity) {
        val logged = workouts.sets(exercise.id)
        if (logged.isEmpty()) {
            workouts.deleteExercise(exercise.id)
        } else {
            workouts.save(listOf(exercise.copy(sets = logged.count { it.type == SetType.WORKING })))
        }
    }

    override suspend fun goOn(id: String): Boolean =
        write {
            openExercise(id)?.let { workouts.save(listOf(it.copy(sets = OPEN_ENDED))) }
            workouts.touch(clock.instant())
        }

    private suspend fun openExercise(id: String): SessionExerciseEntity? =
        workouts.openSession()?.let { session ->
            workouts.exercises(session.id).map { it.target }.firstOrNull { it.id == id }
        }

    /** All of it or nothing. Returns false when it could not be written. */
    private suspend fun write(change: suspend () -> Unit): Boolean =
        try {
            database.withWriteTransaction { change() }
            true
        } catch (_: SQLException) {
            false
        }

    private suspend fun insertOpenEnded(
        sessionId: String,
        exerciseId: String,
        position: Int,
    ) {
        val logType = checkNotNull(database.exercises().byId(exerciseId)) { "No exercise $exerciseId" }.logType
        val usual = Targets()
        workouts.insert(
            SessionExerciseEntity(
                id = newId(),
                sessionId = sessionId,
                exerciseId = exerciseId,
                position = position,
                sets = OPEN_ENDED,
                repsMin = repsFor(logType, null, usual.repsMin),
                repsMax = repsFor(logType, null, usual.repsMax),
                secondsTarget = secondsFor(logType, null),
                restSeconds = usual.restSeconds,
                startWeightGrams = null,
                supersetGroup = null,
                swappedFromId = null,
                stepAnswer = null,
            ),
        )
    }

    /** Returns the id of the new workout. */
    private suspend fun startNew(
        routineId: String?,
        name: String,
    ): String {
        val now = clock.instant()
        val session =
            WorkoutSessionEntity(
                id = newId(),
                routineId = routineId,
                routineName = name,
                startedAt = now,
                endedAt = null,
                localDate = now.atZone(zone()).toLocalDate(),
                restEndsAt = null,
                note = null,
                updatedAt = now,
            )
        workouts.insert(session)
        return session.id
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

    override suspend fun swap(
        exerciseId: String,
        newExerciseId: String,
        inRoutine: Boolean,
    ): Boolean = write { swapNow(exerciseId, newExerciseId, inRoutine) }

    private suspend fun swapNow(
        id: String,
        newExerciseId: String,
        inRoutine: Boolean,
    ) {
        val session = workouts.openSession() ?: return
        val all = workouts.exercises(session.id).map { it.target }
        val old = all.firstOrNull { it.id == id } ?: return
        val logged = workouts.sets(id)
        val done = logged.count { it.type == SetType.WORKING }
        val logType = checkNotNull(database.exercises().byId(newExerciseId)) { "No exercise $newExerciseId" }.logType

        // Swapping back to an exercise that has sets goes on with those.
        val earlier =
            all.firstOrNull {
                it.id != id && it.exerciseId == newExerciseId && it.plannedExerciseId == old.plannedExerciseId
            }
        val doneEarlier = earlier?.let { workouts.sets(it.id) }.orEmpty().count { it.type == SetType.WORKING }
        val new =
            (earlier ?: old.copy(id = newId(), startWeightGrams = null)).copy(
                exerciseId = newExerciseId,
                sets = if (old.sets == OPEN_ENDED) OPEN_ENDED else doneEarlier + old.sets - done,
                repsMin = repsFor(logType, old.repsMin, Targets().repsMin),
                repsMax = repsFor(logType, old.repsMax, Targets().repsMax),
                secondsTarget = secondsFor(logType, old.secondsTarget),
                supersetGroup = old.supersetGroup,
                swappedFromId = old.plannedExerciseId.takeIf { it != newExerciseId },
                stepAnswer = null,
            )

        val order = all.toMutableList()
        order[order.indexOf(old)] = new
        if (earlier != null) order.remove(earlier)
        if (logged.isEmpty()) {
            workouts.deleteExercise(id)
        } else {
            // In front of the whole superset, so that its exercises stay next to each other.
            val start = order.indexOfFirst { it.id == new.id || sharesSuperset(it, new) }
            order.add(start, old.copy(sets = done, supersetGroup = null))
        }
        workouts.save(order.mapIndexed { position, exercise -> exercise.copy(position = position) })
        workouts.touch(clock.instant())
        if (inRoutine) session.routineId?.let { swapInRoutine(it, old, newExerciseId, logType) }
    }

    /** The routine has the exercise on screen after an earlier swap for good, and otherwise the planned one. */
    private suspend fun swapInRoutine(
        routineId: String,
        old: SessionExerciseEntity,
        newExerciseId: String,
        logType: LogType,
    ) {
        val exercises = database.routines().exercises(routineId)
        val target =
            exercises.firstOrNull { it.exerciseId == old.exerciseId }
                ?: exercises.firstOrNull { it.exerciseId == old.plannedExerciseId }
                ?: return
        val swapped =
            target.copy(
                exerciseId = newExerciseId,
                repsMin = repsFor(logType, target.repsMin, Targets().repsMin),
                repsMax = repsFor(logType, target.repsMax, Targets().repsMax),
                secondsTarget = secondsFor(logType, target.secondsTarget),
                startWeightGrams = null,
                weightStepGrams = null,
                updatedAt = clock.instant(),
            )
        database.routines().save(listOf(swapped))
    }

    override suspend fun lastTime(exerciseId: String): List<LoggedSet> =
        workouts.lastTime(exerciseId).map { it.toLogged() }

    override suspend fun summary(): WorkoutSummary? =
        database.withReadTransaction {
            val session = workouts.openSession() ?: return@withReadTransaction null
            val last = session.routineId?.let { workouts.lastFinished(it) }
            session.toRecord().summary(last?.toRecord())
        }

    override suspend fun finish(): Boolean =
        write {
            val session = workouts.openSession() ?: return@write
            val lastSetAt = workouts.lastSetAt(session.id)
            if (lastSetAt == null) {
                workouts.delete(session.id)
            } else {
                workouts
                    .exercises(session.id)
                    .map { it.target }
                    .filter { it.sets == OPEN_ENDED }
                    .forEach { close(it) }
                workouts.finish(session.id, end = lastSetAt, now = clock.instant())
            }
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
            routineId = session.routineId,
            routineName = session.routineName,
            startedAt = session.startedAt,
            changedAt = session.updatedAt,
            restEndsAt = session.restEndsAt,
            lastLoggedId = workouts.lastLogged(session.id),
            exercises =
                workouts.exercises(session.id).map { exercise ->
                    exercise.toLive(
                        logged = workouts.sets(exercise.target.id),
                        lastTime = workouts.lastTime(exercise.target.exerciseId),
                        hasNewStart =
                            workouts.isNewStart(
                                exercise.target.startWeightGrams,
                                session.routineId,
                                exercise.target.exerciseId,
                            ),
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
            stepAnswer = null,
        )
}

/**
 * Stands for "as many sets as the user likes" in an open workout. A routine never has this many.
 * Not a negative number, because a restore refuses those.
 */
private const val OPEN_ENDED = 1_000

private val SessionExerciseEntity.plannedExerciseId: String get() = swappedFromId ?: exerciseId

private fun sharesSuperset(
    a: SessionExerciseEntity,
    b: SessionExerciseEntity,
) = a.supersetGroup != null && a.supersetGroup == b.supersetGroup

internal fun repsFor(
    logType: LogType,
    reps: Int?,
    usual: Int,
): Int? = if (logType == LogType.TIME) null else reps ?: usual

internal fun secondsFor(
    logType: LogType,
    seconds: Int?,
): Int? = if (logType == LogType.TIME) seconds ?: DEFAULT_SECONDS else null

private fun SessionExerciseWithName.toLive(
    logged: List<SetEntryEntity>,
    lastTime: List<SetEntryEntity>,
    hasNewStart: Boolean,
) = LiveExercise(
    id = target.id,
    exerciseId = target.exerciseId,
    name = name,
    logType = logType,
    usesBarbell = equipmentGroup == EquipmentGroup.BARBELL,
    usesWeight = usesWeight(logType, loadType),
    perHand = perHand,
    needsWeight = loadType == LoadType.EXTERNAL,
    plannedSets = target.sets.takeIf { it != OPEN_ENDED },
    repsMax = target.repsMax,
    secondsTarget = target.secondsTarget,
    restSeconds = target.restSeconds,
    startWeightGrams = target.startWeightGrams,
    supersetGroup = target.supersetGroup,
    logged = logged.map { it.toLogged() },
    lastTime = lastTime.map { it.toLogged() },
    plannedExerciseId = target.plannedExerciseId,
    hasDemo = demoId != null,
    repsMin = target.repsMin,
    hasNewStart = hasNewStart,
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

internal fun SetEntryEntity.toLogged() = LoggedSet(type, weightGrams, reps, repsLeft, seconds)
