package io.github.sameer745288.zorlift.data.food

import android.content.Context
import android.database.SQLException
import androidx.room3.withReadTransaction
import androidx.room3.withWriteTransaction
import io.github.sameer745288.zorlift.data.catalogue.RecipeImporter
import io.github.sameer745288.zorlift.data.database.RecipeEntity
import io.github.sameer745288.zorlift.data.database.RecipeIngredientEntity
import io.github.sameer745288.zorlift.data.database.RecipeStepEntity
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.Ingredient
import io.github.sameer745288.zorlift.domain.food.Recipe
import io.github.sameer745288.zorlift.domain.food.RecipeRepository
import io.github.sameer745288.zorlift.domain.food.RecipeStep
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant

/** Updates the built-in recipes before the first read. */
class RoomRecipeRepository internal constructor(
    private val database: ZorliftDatabase,
    private val clock: Clock,
    private val foods: RoomFoodRepository,
    private val catalogue: RecipeImporter,
) : RecipeRepository {
    constructor(context: Context, database: ZorliftDatabase, clock: Clock, foods: RoomFoodRepository) : this(
        database = database,
        clock = clock,
        foods = foods,
        catalogue =
            RecipeImporter(database, clock) {
                context.assets.open(CATALOGUE_FILE).use { it.readBytes().decodeToString() }
            },
    )

    private val dao = database.recipes()

    override val all: Flow<List<Recipe>> = recipes { dao.library() }

    /** Also the removed ones, because a meal can still hold them. */
    internal val withRemoved: Flow<List<Recipe>> = recipes { dao.all() }

    private fun recipes(read: suspend () -> List<RecipeEntity>): Flow<List<Recipe>> =
        flow {
            // The first read brings the foods up to date, and the recipes point to them.
            foods.all.first()
            catalogue.update()
            val rows =
                database.invalidationTracker
                    .createFlow("recipe", "recipe_ingredient", "recipe_step")
                    .map { database.withReadTransaction { Rows(read(), dao.ingredients(), dao.steps()) } }
            emitAll(combine(rows, foods.all) { rows, foods -> rows.toRecipes(foods) }.distinctUntilChanged())
        }

    override suspend fun changeSaved(
        id: String,
        isSaved: Boolean,
    ): Boolean =
        try {
            dao.changeSaved(id, isSaved, clock.instant()) > 0
        } catch (_: SQLException) {
            false
        }

    override suspend fun save(recipe: Recipe): Boolean =
        try {
            database.withWriteTransaction {
                val before = dao.byId(recipe.id)
                if (before?.isBuiltIn == true) return@withWriteTransaction false
                val now = clock.instant()
                dao.save(recipe.toEntity(createdAt = before?.createdAt ?: now, updatedAt = now))
                dao.deleteIngredients(recipe.id)
                dao.insertIngredients(recipe.ingredientEntities())
                dao.deleteSteps(recipe.id)
                dao.insertSteps(recipe.stepEntities())
                true
            }
        } catch (_: SQLException) {
            false
        }

    override suspend fun remove(id: String): Boolean =
        try {
            dao.archive(id, clock.instant()) > 0
        } catch (_: SQLException) {
            false
        }

    /** After a restore, because a backup brings the recipes of its own time. The foods come before it. */
    suspend fun updateAgain() = catalogue.updateAgain()

    private companion object {
        const val CATALOGUE_FILE = "recipes.json"
    }
}

private class Rows(
    val recipes: List<RecipeEntity>,
    ingredients: List<RecipeIngredientEntity>,
    steps: List<RecipeStepEntity>,
) {
    private val ingredients = ingredients.groupBy { it.recipeId }
    private val steps = steps.groupBy { it.recipeId }

    fun toRecipes(foods: List<Food>): List<Recipe> {
        val variants = foods.flatMap { food -> food.variants.map { it.id to (food to it) } }.toMap()
        return recipes.mapNotNull { recipe ->
            val rows = ingredients[recipe.id].orEmpty()
            val found =
                rows.mapNotNull { row ->
                    variants[row.foodVariantId]?.let { (food, variant) ->
                        Ingredient(row.id, food, variant, row.grams, row.soaksOvernight)
                    }
                }
            // Without one of them the sum would be wrong.
            if (found.size == rows.size) recipe.toRecipe(found, steps[recipe.id].orEmpty()) else null
        }
    }
}

private fun RecipeEntity.toRecipe(
    ingredients: List<Ingredient>,
    steps: List<RecipeStepEntity>,
) = Recipe(
    id = id,
    name = name,
    diet = diet,
    servings = servings,
    minutes = minutes,
    goodFor = goodFor,
    toTaste = toTaste,
    cookedGrams = cookedGrams,
    ingredients = ingredients,
    steps = steps.map { step -> RecipeStep(step.text, step.minutes, step.uses.lines().filter { it.isNotEmpty() }) },
    isSaved = isSaved,
    isOwn = !isBuiltIn,
    copiedFromId = copiedFromId,
)

private fun Recipe.toEntity(
    createdAt: Instant,
    updatedAt: Instant,
) = RecipeEntity(
    id = id,
    name = name,
    diet = diet,
    servings = servings,
    minutes = minutes,
    goodFor = goodFor,
    toTaste = toTaste,
    cookedGrams = cookedGrams,
    position = 0,
    isSaved = isSaved,
    isBuiltIn = false,
    copiedFromId = copiedFromId,
    archivedAt = null,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

private fun Recipe.ingredientEntities() =
    ingredients.mapIndexed { position, it ->
        RecipeIngredientEntity(it.id, id, position, it.variant.id, it.grams, it.soaksOvernight)
    }

private fun Recipe.stepEntities() =
    steps.mapIndexed { position, it ->
        RecipeStepEntity(id, position, it.text, it.minutes, uses = it.uses.joinToString("\n"))
    }
