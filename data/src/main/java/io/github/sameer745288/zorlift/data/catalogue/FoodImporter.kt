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

/** Brings the built-in foods in the database up to date with the ones inside the app. */
internal class FoodImporter(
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
            val catalogue = withContext(dispatcher) { Json.decodeFromString<FoodCatalogue>(read()) }
            database.withWriteTransaction { save(catalogue.foods) }
            isDone = true
        }

    /** For when something else has replaced the foods. */
    suspend fun updateAgain() {
        mutex.withLock { isDone = false }
        update()
    }

    /**
     * Writes only what is different, so a normal start changes nothing. What was eaten stays as it is, also when its
     * food has left the catalogue and is no longer offered.
     */
    private suspend fun save(foods: List<CatalogueFood>) {
        val dao = database.food()
        val now = clock.instant()
        val sources = dao.sources().toSet()
        val old = dao.builtIn().associateBy { it.id }
        val variants = dao.variants().associateBy { it.id }
        val portions = dao.portions().groupBy { it.foodVariantId }
        (foods.map { it.sourceEntity() }.toSet() - sources).forEach { dao.save(it) }
        (old - foods.map { it.id }.toSet())
            .values
            .filter { it.archivedAt == null }
            .forEach { dao.save(it.copy(archivedAt = now, updatedAt = now)) }
        foods.forEachIndexed { position, food ->
            val before = old[food.id]
            val new = food.toEntity(position, now).let { it.copy(createdAt = before?.createdAt ?: now) }
            if (before == null || before != new.copy(updatedAt = before.updatedAt)) dao.save(new)
            food.variants.forEach {
                val variant = it.toEntity(food.id)
                if (variants[variant.id] != variant) dao.save(variant)
                val newPortions = it.portionEntities(food.id)
                if (portions[variant.id].orEmpty() != newPortions) {
                    dao.deletePortions(variant.id)
                    dao.insertPortions(newPortions)
                }
            }
        }
    }
}
