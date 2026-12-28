package io.github.sameer745288.zorlift.data.training

import android.database.SQLException
import androidx.room3.withReadTransaction
import androidx.room3.withWriteTransaction
import io.github.sameer745288.zorlift.data.database.RoutineExerciseEntity
import io.github.sameer745288.zorlift.data.database.SessionExerciseWithName
import io.github.sameer745288.zorlift.data.database.WorkoutDao
import io.github.sameer745288.zorlift.data.database.WorkoutSessionEntity
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.settings.Units
import io.github.sameer745288.zorlift.domain.settings.WeightUnit
import io.github.sameer745288.zorlift.domain.training.DoneExercise
import io.github.sameer745288.zorlift.domain.training.LoadType
import io.github.sameer745288.zorlift.domain.training.NextStep
import io.github.sameer745288.zorlift.domain.training.NextStepRepository
import io.github.sameer745288.zorlift.domain.training.SetType
import io.github.sameer745288.zorlift.domain.training.StepAnswer
import io.github.sameer745288.zorlift.domain.training.nextStep
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.Clock

class RoomNextStepRepository(
    private val database: ZorliftDatabase,
    private val clock: Clock,
    private val units: Flow<Units>,
) : NextStepRepository {
    private val workouts = database.workouts()
    private val routines = database.routines()

    override val afterOpenWorkout: Flow<List<NextStep>?> =
        observe { unit ->
            workouts.openSession()?.let { session ->
                workouts.exercises(session.id).mapNotNull { it.nextStep(session, unit) }
            }
        }

    override fun after(
        exerciseId: String,
        withOpenWorkout: Boolean,
    ): Flow<NextStep?> =
        observe { unit ->
            workouts.latest(exerciseId, withOpen = withOpenWorkout)?.let { latest ->
                workouts.session(latest.sessionId)?.let { session ->
                    workouts.exercises(session.id).firstOrNull { it.target.id == latest.id }?.nextStep(session, unit)
                }
            }
        }

    private fun <T> observe(read: suspend (WeightUnit) -> T): Flow<T> =
        database.invalidationTracker
            .createFlow("workout_session", "session_exercise", "set_entry", "exercise", "routine", "routine_exercise")
            .combine(units) { _, units -> database.withReadTransaction { read(units.weights) } }
            .distinctUntilChanged()

    private suspend fun SessionExerciseWithName.nextStep(
        session: WorkoutSessionEntity,
        unit: WeightUnit,
    ): NextStep? {
        val routine = session.routineId?.let { routines.byId(it) }?.takeIf { it.archivedAt == null } ?: return null
        val now = place(routine.id, target.exerciseId) ?: return null
        return toDone().nextStep(now.toTargets(), unit)
    }

    /** Null when the routine has the exercise twice, because the workout does not say which of the two it was. */
    private suspend fun place(
        routineId: String,
        exerciseId: String,
    ): RoutineExerciseEntity? = routines.exercises(routineId).singleOrNull { it.exerciseId == exerciseId }

    private suspend fun SessionExerciseWithName.toDone() =
        DoneExercise(
            id = target.id,
            exerciseId = target.exerciseId,
            name = name,
            logType = logType,
            needsWeight = loadType == LoadType.EXTERNAL,
            sets = target.sets,
            repsMin = target.repsMin,
            repsMax = target.repsMax,
            startWeightGrams = target.startWeightGrams,
            done = workouts.sets(target.id).filter { it.type == SetType.WORKING }.map { it.toLogged() },
            answer = target.stepAnswer,
        )

    override suspend fun answer(
        step: NextStep,
        answer: StepAnswer,
    ): Boolean =
        try {
            database.withWriteTransaction {
                val session = workouts.sessionOf(step.id)
                val done = session?.let { workouts.exercises(it.id) }?.firstOrNull { it.target.id == step.id }?.target
                val place = session?.routineId?.let { place(it, step.exerciseId) }
                if (done == null || place == null) return@withWriteTransaction false
                workouts.save(listOf(done.copy(stepAnswer = answer)))
                routines.save(
                    listOf(
                        place.copy(
                            sets = step.setsAfter(answer),
                            startWeightGrams = step.weightAfter(answer) ?: place.startWeightGrams,
                            updatedAt = clock.instant(),
                        ),
                    ),
                )
                true
            }
        } catch (_: SQLException) {
            false
        }

    override suspend fun startWeight(
        routineId: String,
        exerciseId: String,
    ): Int? =
        database.withReadTransaction {
            val start = place(routineId, exerciseId)?.startWeightGrams
            val last = workouts.lastTime(exerciseId).firstOrNull()?.weightGrams
            if (workouts.isNewStart(start, routineId, exerciseId)) start else last ?: start
        }
}

/** Whether the user chose this weight after the last workout with the routine, so that it counts more than last time. */
internal suspend fun WorkoutDao.isNewStart(
    startWeightGrams: Int?,
    routineId: String?,
    exerciseId: String,
): Boolean {
    if (startWeightGrams == null || routineId == null) return false
    val last = latest(exerciseId, routineId) ?: return false
    return last.stepAnswer != null || last.startWeightGrams != startWeightGrams
}
