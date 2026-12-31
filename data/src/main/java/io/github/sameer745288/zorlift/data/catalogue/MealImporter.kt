package io.github.sameer745288.zorlift.data.catalogue

import androidx.room3.withWriteTransaction
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.time.Clock

/**
 * Brings the built-in meals in the database up to date with the ones inside the app. The foods and recipes have to be
 * there.
 */
internal class MealImporter(
    private val database: ZorliftDatabase,
    private val clock: Clock,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val read: () -> String,
) {
    private val mutex = Mutex()
    private var isDone = false

    /** Does its work once. After a failure the next call tries again. */
    suspend fun update() =
        mutex.withLock {
            if (isDone) return@withLock
            val catalogue = withContext(dispatcher) { Json.decodeFromString<MealCatalogue>(read()) }
            database.withWriteTransaction { save(catalogue.meals) }
            isDone = true
        }

    /** For when something else has replaced the meals. */
    suspend fun updateAgain() {
        mutex.withLock { isDone = false }
        update()
    }

    /** Writes only what is different, so a normal start changes nothing. */
    private suspend fun save(meals: List<CatalogueMeal>) {
        val dao = database.meals()
        val now = clock.instant()
        val old = dao.all().associateBy { it.id }
        val items = dao.items().groupBy { it.mealId }
        meals.forEachIndexed { position, meal ->
            val before = old[meal.id]
            val new = meal.toEntity(position, now).copy(createdAt = before?.createdAt ?: now)
            if (before == null || before != new.copy(updatedAt = before.updatedAt)) dao.save(new)
            val newItems = meal.itemEntities()
            if (items[meal.id].orEmpty() != newItems) {
                dao.deleteItems(meal.id)
                dao.insertItems(newItems)
            }
        }
    }
}
