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

/** Brings the built-in recipes in the database up to date with the ones inside the app. The foods have to be there. */
internal class RecipeImporter(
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
            val catalogue = withContext(dispatcher) { Json.decodeFromString<RecipeCatalogue>(read()) }
            database.withWriteTransaction { save(catalogue.recipes) }
            isDone = true
        }

    /** For when something else has replaced the recipes. */
    suspend fun updateAgain() {
        mutex.withLock { isDone = false }
        update()
    }

    /** Writes only what is different, so a normal start changes nothing. What the user saved stays saved. */
    private suspend fun save(recipes: List<CatalogueRecipe>) {
        val dao = database.recipes()
        val now = clock.instant()
        val old = dao.builtIn().associateBy { it.id }
        val ingredients = dao.ingredients().groupBy { it.recipeId }
        val steps = dao.steps().groupBy { it.recipeId }
        recipes.forEachIndexed { position, recipe ->
            val before = old[recipe.id]
            val entity = recipe.toEntity(position, now)
            val new =
                before?.let {
                    entity.copy(isSaved = it.isSaved, archivedAt = it.archivedAt, createdAt = it.createdAt)
                } ?: entity
            if (before == null || before != new.copy(updatedAt = before.updatedAt)) dao.save(new)
            val newIngredients = recipe.ingredientEntities()
            if (ingredients[recipe.id].orEmpty() != newIngredients) {
                dao.deleteIngredients(recipe.id)
                dao.insertIngredients(newIngredients)
            }
            val newSteps = recipe.stepEntities()
            if (steps[recipe.id].orEmpty() != newSteps) {
                dao.deleteSteps(recipe.id)
                dao.insertSteps(newSteps)
            }
        }
    }
}
