package io.github.sameer745288.zorlift.data.training

import android.database.SQLException
import androidx.room3.withReadTransaction
import androidx.room3.withWriteTransaction
import io.github.sameer745288.zorlift.data.database.RoutineEntity
import io.github.sameer745288.zorlift.data.database.RoutineExerciseEntity
import io.github.sameer745288.zorlift.data.database.RoutineExerciseWithName
import io.github.sameer745288.zorlift.data.database.RoutineSummaryRow
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.training.EquipmentGroup
import io.github.sameer745288.zorlift.domain.training.LastDone
import io.github.sameer745288.zorlift.domain.training.LoadType
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.Progression
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.RoutineExercise
import io.github.sameer745288.zorlift.domain.training.RoutineRepository
import io.github.sameer745288.zorlift.domain.training.RoutineSummary
import io.github.sameer745288.zorlift.domain.training.Targets
import io.github.sameer745288.zorlift.domain.training.progressionsFor
import io.github.sameer745288.zorlift.domain.training.usesWeight
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant

class RoomRoutineRepository(
    private val database: ZorliftDatabase,
    private val clock: Clock,
) : RoutineRepository {
    private val routines = database.routines()

    override val all: Flow<List<RoutineSummary>> =
        database.invalidationTracker
            .createFlow("routine", "routine_exercise", "workout_session")
            .map { routines.summaries().map(RoutineSummaryRow::toSummary) }
            .distinctUntilChanged()

    override val withExercises: Flow<List<Routine>> =
        database.invalidationTracker
            .createFlow("routine", "routine_exercise", "exercise")
            .map { database.withReadTransaction { routines.summaries().map { read(it.id, it.name) } } }
            .distinctUntilChanged()

    override suspend fun byId(id: String): Routine? =
        database.withReadTransaction { routines.byId(id)?.let { read(it.id, it.name) } }

    private suspend fun read(
        id: String,
        name: String,
    ) = Routine(id, name, routines.exercisesWithNames(id).map { it.toExercise() })

    override suspend fun save(routine: Routine): Boolean =
        try {
            database.withWriteTransaction {
                val now = clock.instant()
                val old = routines.byId(routine.id)
                routines.save(
                    old?.copy(name = routine.name, updatedAt = now)
                        ?: RoutineEntity(
                            id = routine.id,
                            name = routine.name,
                            position = routines.nextPosition(),
                            archivedAt = null,
                            createdAt = now,
                            updatedAt = now,
                        ),
                )
                val before = routines.exercises(routine.id).associateBy { it.id }
                routines.deleteExercisesExcept(routine.id, keep = routine.exercises.map { it.id })
                routines.save(
                    routine.exercises.mapIndexed { position, exercise ->
                        exercise.toEntity(routine.id, position, before[exercise.id], now)
                    },
                )
            }
            true
        } catch (_: SQLException) {
            false
        }

    override suspend fun remove(id: String) = routines.archive(id, clock.instant())

    override suspend fun reorder(ids: List<String>) =
        database.withWriteTransaction {
            val now = clock.instant()
            ids.forEachIndexed { position, id -> routines.move(id, position, now) }
        }
}

private fun RoutineSummaryRow.toSummary(): RoutineSummary {
    val startedAt = lastStartedAt
    val date = lastDate
    return RoutineSummary(
        id = id,
        name = name,
        exercises = exercises,
        sets = sets,
        lastDone = if (startedAt != null && date != null) LastDone(startedAt, date) else null,
    )
}

private fun RoutineExerciseWithName.toExercise(): RoutineExercise {
    val needsWeight = loadType == LoadType.EXTERNAL
    return RoutineExercise(
        id = target.id,
        exerciseId = target.exerciseId,
        name = name,
        logType = logType,
        usesBarbell = equipmentGroup == EquipmentGroup.BARBELL,
        usesWeight = usesWeight(logType, loadType),
        muscleGroup = muscleGroup,
        targets =
            target.toTargets().let {
                if (it.progression in
                    progressionsFor(logType, needsWeight)
                ) {
                    it
                } else {
                    it.copy(progression = Progression.MANUAL)
                }
            },
        supersetGroup = target.supersetGroup,
        hasDemo = demoId != null,
        needsWeight = needsWeight,
    )
}

private fun RoutineExercise.toEntity(
    routineId: String,
    position: Int,
    old: RoutineExerciseEntity?,
    now: Instant,
) = RoutineExerciseEntity(
    id = id,
    routineId = routineId,
    exerciseId = exerciseId,
    position = position,
    sets = targets.sets,
    repsMin = targets.repsMin.takeIf { logType != LogType.TIME },
    repsMax = targets.repsMax.takeIf { logType != LogType.TIME },
    secondsTarget = targets.seconds.takeIf { logType == LogType.TIME },
    restSeconds = targets.restSeconds,
    startWeightGrams = targets.startWeightGrams,
    supersetGroup = supersetGroup,
    progression = targets.progression,
    weightStepGrams = targets.weightStepGrams,
    createdAt = old?.createdAt ?: now,
    updatedAt = now,
)

internal fun RoutineExerciseEntity.toTargets(): Targets {
    val usual = Targets()
    return Targets(
        sets = sets,
        repsMin = repsMin ?: usual.repsMin,
        repsMax = repsMax ?: usual.repsMax,
        seconds = secondsTarget ?: usual.seconds,
        restSeconds = restSeconds,
        startWeightGrams = startWeightGrams,
        progression = progression,
        weightStepGrams = weightStepGrams,
    )
}
