package io.github.sameer745288.zorlift.data.catalogue

import androidx.room3.withWriteTransaction
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.training.Swap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.time.Clock

/** Brings the built-in exercises in the database up to date with the ones inside the app. */
internal class CatalogueImporter(
    private val database: ZorliftDatabase,
    private val clock: Clock,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val read: () -> String,
) {
    private val mutex = Mutex()
    private var isDone = false

    /** Never stored, because they only change with the app. Empty before the first [update]. */
    var swaps: Map<String, List<Swap>> = emptyMap()
        private set

    /** Does its work once. After a failure the next call tries again. */
    suspend fun update() =
        mutex.withLock {
            if (isDone) return@withLock
            val catalogue = withContext(dispatcher) { Json.decodeFromString<Catalogue>(read()) }
            database.withWriteTransaction {
                catalogue.exercises.forEachIndexed { position, exercise -> save(exercise, position) }
            }
            swaps = catalogue.exercises.associate { it.id to it.swaps.map { swap -> Swap(swap.id, swap.why) } }
            isDone = true
        }

    /** For when something else has replaced the exercises. */
    suspend fun updateAgain() {
        mutex.withLock { isDone = false }
        update()
    }

    /** Writes only what is different, so a normal start changes nothing. History and archiving stay as they are. */
    private suspend fun save(
        exercise: CatalogueExercise,
        position: Int,
    ) {
        val exercises = database.exercises()
        val now = clock.instant()
        val old = exercises.byId(exercise.id)
        val new =
            exercise.toEntity(position, now).let {
                it.copy(createdAt = old?.createdAt ?: now, archivedAt = old?.archivedAt)
            }
        if (old == null || old != new.copy(updatedAt = old.updatedAt)) exercises.save(new)
        if (exercises.muscles(exercise.id) != exercise.muscleEntities()) {
            exercises.deleteMuscles(exercise.id)
            exercises.insertMuscles(exercise.muscleEntities())
        }
        if (exercises.needs(exercise.id) != exercise.needEntities()) {
            exercises.deleteNeeds(exercise.id)
            exercises.insertNeeds(exercise.needEntities())
        }
    }
}
