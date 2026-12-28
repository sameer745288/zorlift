package io.github.sameer745288.zorlift.data.training

import android.content.Context
import android.database.SQLException
import androidx.room3.withReadTransaction
import androidx.room3.withWriteTransaction
import io.github.sameer745288.zorlift.data.catalogue.CatalogueImporter
import io.github.sameer745288.zorlift.data.database.ExerciseEntity
import io.github.sameer745288.zorlift.data.database.ExerciseMuscleEntity
import io.github.sameer745288.zorlift.data.database.ExerciseNeedEntity
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.training.Exercise
import io.github.sameer745288.zorlift.domain.training.ExerciseRepository
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.NewExercise
import io.github.sameer745288.zorlift.domain.training.Swap
import io.github.sameer745288.zorlift.domain.training.Targets
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant
import java.util.UUID

/** Updates the built-in exercises before the first read. */
class RoomExerciseRepository internal constructor(
    private val database: ZorliftDatabase,
    private val clock: Clock,
    private val catalogue: CatalogueImporter,
) : ExerciseRepository {
    constructor(context: Context, database: ZorliftDatabase, clock: Clock) : this(
        database = database,
        clock = clock,
        catalogue =
            CatalogueImporter(database, clock) {
                context.assets.open(CATALOGUE_FILE).use { it.readBytes().decodeToString() }
            },
    )

    private val exercises = database.exercises()

    override val all: Flow<List<Exercise>> =
        observe {
            val muscles = exercises.muscles().groupBy { it.exerciseId }
            val needs = exercises.needs().groupBy { it.exerciseId }
            exercises.library().map {
                it.toExercise(muscles[it.id].orEmpty(), needs[it.id].orEmpty(), catalogue.swaps[it.id].orEmpty())
            }
        }

    override fun byId(id: String): Flow<Exercise?> =
        observe {
            exercises.byId(id)?.toExercise(exercises.muscles(id), exercises.needs(id), catalogue.swaps[id].orEmpty())
        }

    override suspend fun create(exercise: NewExercise): Boolean =
        write { exercises.insert(exercise.toEntity(clock.instant())) }

    override suspend fun change(
        id: String,
        exercise: NewExercise,
    ): Boolean =
        write {
            val old = own(id)
            val new =
                old.copy(
                    name = exercise.name,
                    equipmentGroup = exercise.equipment,
                    muscleGroup = exercise.muscleGroup,
                    updatedAt = clock.instant(),
                )
            if (exercises.hasSets(id)) {
                exercises.save(new)
            } else {
                exercises.save(
                    new.copy(logType = exercise.logType, loadType = exercise.loadType, perHand = exercise.perHand),
                )
                if (exercise.logType != old.logType) changeTargets(id, exercise.logType)
            }
        }

    /** Routines and the open workout aim for reps or for seconds. */
    private suspend fun changeTargets(
        id: String,
        logType: LogType,
    ) {
        val usual = Targets()
        val routines = database.routines()
        routines.save(
            routines.uses(id).map {
                it.copy(
                    repsMin = repsFor(logType, it.repsMin, usual.repsMin),
                    repsMax = repsFor(logType, it.repsMax, usual.repsMax),
                    secondsTarget = secondsFor(logType, it.secondsTarget),
                    updatedAt = clock.instant(),
                )
            },
        )
        val workouts = database.workouts()
        workouts.save(
            workouts.uses(id).map {
                it.copy(
                    repsMin = repsFor(logType, it.repsMin, usual.repsMin),
                    repsMax = repsFor(logType, it.repsMax, usual.repsMax),
                    secondsTarget = secondsFor(logType, it.secondsTarget),
                )
            },
        )
    }

    override suspend fun remove(id: String): Boolean =
        write { clock.instant().let { exercises.save(own(id).copy(archivedAt = it, updatedAt = it)) } }

    override suspend fun hasSets(id: String): Boolean = exercises.hasSets(id)

    /** The next update would bring a built-in one back. */
    private suspend fun own(id: String): ExerciseEntity =
        requireNotNull(exercises.byId(id)?.takeIf { !it.isBuiltIn }) { "No exercise of the user $id" }

    /** All of it or nothing. Returns false when it could not be written. */
    private suspend fun write(change: suspend () -> Unit): Boolean =
        try {
            database.withWriteTransaction { change() }
            true
        } catch (_: SQLException) {
            false
        }

    /** After a restore, because a backup brings the exercises of its own time. */
    suspend fun updateAgain() = catalogue.updateAgain()

    private fun <T> observe(read: suspend () -> T): Flow<T> =
        flow {
            catalogue.update()
            emitAll(
                database.invalidationTracker
                    .createFlow("exercise", "exercise_muscle", "exercise_need")
                    .map { database.withReadTransaction { read() } }
                    .distinctUntilChanged(),
            )
        }

    private companion object {
        const val CATALOGUE_FILE = "exercises.json"
    }
}

private fun ExerciseEntity.toExercise(
    muscles: List<ExerciseMuscleEntity>,
    needs: List<ExerciseNeedEntity>,
    swaps: List<Swap>,
) = Exercise(
    id = id,
    name = name,
    equipment = equipmentGroup,
    muscleGroup = muscleGroup,
    logType = logType,
    loadType = loadType,
    muscles = muscles.map { it.muscle },
    needs = needsText,
    steps = steps.lines().filter { it.isNotBlank() },
    tip = tip,
    demoId = demoId,
    perHand = perHand,
    swaps = swaps,
    requires = needs.map { it.item }.toEquipment(),
    isOwn = !isBuiltIn,
)

private fun NewExercise.toEntity(now: Instant) =
    ExerciseEntity(
        id = UUID.randomUUID().toString(),
        name = name,
        equipmentGroup = equipment,
        muscleGroup = muscleGroup,
        logType = logType,
        loadType = loadType,
        perHand = perHand,
        steps = "",
        tip = null,
        needsText = null,
        demoId = null,
        position = 0,
        isBuiltIn = false,
        copiedFromId = null,
        archivedAt = null,
        createdAt = now,
        updatedAt = now,
    )
