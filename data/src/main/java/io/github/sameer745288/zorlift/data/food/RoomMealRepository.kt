package io.github.sameer745288.zorlift.data.food

import android.content.Context
import android.database.SQLException
import androidx.room3.withReadTransaction
import androidx.room3.withWriteTransaction
import io.github.sameer745288.zorlift.data.catalogue.MealImporter
import io.github.sameer745288.zorlift.data.database.MealEntity
import io.github.sameer745288.zorlift.data.database.MealItemEntity
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.MealPart
import io.github.sameer745288.zorlift.domain.food.MealRepository
import io.github.sameer745288.zorlift.domain.food.Recipe
import io.github.sameer745288.zorlift.domain.food.SetMeal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.LocalDate

/** Updates the built-in meals before the first read. */
class RoomMealRepository internal constructor(
    private val database: ZorliftDatabase,
    private val clock: Clock,
    private val foods: RoomFoodRepository,
    private val recipes: RoomRecipeRepository,
    private val catalogue: MealImporter,
) : MealRepository {
    constructor(
        context: Context,
        database: ZorliftDatabase,
        clock: Clock,
        foods: RoomFoodRepository,
        recipes: RoomRecipeRepository,
    ) : this(
        database = database,
        clock = clock,
        foods = foods,
        recipes = recipes,
        catalogue =
            MealImporter(database, clock) {
                context.assets.open(CATALOGUE_FILE).use { it.readBytes().decodeToString() }
            },
    )

    private val dao = database.meals()

    /** Also the removed ones, because a day in the past can still have them on its plan. */
    internal val withRemoved: Flow<List<StoredMeal>> =
        flow {
            // The first read brings the foods and recipes up to date, and the meals point to them.
            recipes.all.first()
            catalogue.update()
            val rows =
                database.invalidationTracker
                    .createFlow("meal", "meal_item")
                    .map { database.withReadTransaction { dao.all() to dao.items().groupBy { it.mealId } } }
            emitAll(
                combine(rows, foods.all, recipes.withRemoved) { (meals, items), foods, recipes ->
                    val known = KnownParts(foods, recipes)
                    meals.mapNotNull { meal ->
                        known.partsOf(items[meal.id].orEmpty())?.let {
                            StoredMeal(
                                meal.toMeal(it),
                                meal.archivedAt != null,
                            )
                        }
                    }
                }.distinctUntilChanged(),
            )
        }

    override val all: Flow<List<SetMeal>> =
        withRemoved.map { meals -> meals.filterNot { it.isRemoved }.map { it.meal } }.distinctUntilChanged()

    override suspend fun save(meal: SetMeal): Boolean =
        try {
            database.withWriteTransaction {
                val before = dao.byId(meal.id)
                if (before?.isBuiltIn == true) return@withWriteTransaction false
                val now = clock.instant()
                dao.save(
                    MealEntity(
                        id = meal.id,
                        name = meal.name,
                        goodFor = meal.goodFor,
                        position = 0,
                        isBuiltIn = false,
                        copiedFromId = meal.copiedFromId,
                        archivedAt = null,
                        createdAt = before?.createdAt ?: now,
                        updatedAt = now,
                    ),
                )
                dao.deleteItems(meal.id)
                dao.insertItems(meal.itemEntities())
                true
            }
        } catch (_: SQLException) {
            false
        }

    override suspend fun remove(
        id: String,
        today: LocalDate,
    ): Boolean =
        try {
            database.withWriteTransaction {
                val isRemoved = dao.archive(id, clock.instant()) > 0
                if (isRemoved) dao.takeOffPlan(id, today)
                isRemoved
            }
        } catch (_: SQLException) {
            false
        }

    /** After a restore, because a backup brings the meals of its own time. The recipes come before it. */
    suspend fun updateAgain() = catalogue.updateAgain()

    private companion object {
        const val CATALOGUE_FILE = "meals.json"
    }
}

internal data class StoredMeal(
    val meal: SetMeal,
    val isRemoved: Boolean,
)

private class KnownParts(
    foods: List<Food>,
    recipes: List<Recipe>,
) {
    private val variants = foods.flatMap { food -> food.variants.map { it.id to (food to it) } }.toMap()
    private val recipes = recipes.associateBy { it.id }

    /** Null when one of them is unknown. Without it the sum would be wrong. */
    fun partsOf(items: List<MealItemEntity>): List<MealPart>? = items.map { partOf(it) ?: return null }

    private fun partOf(item: MealItemEntity): MealPart? {
        val recipeId = item.recipeId
        if (recipeId != null) {
            return recipes[recipeId]?.let { MealPart.OfRecipe(item.id, it, checkNotNull(item.halfServings)) }
        }
        val (food, variant) = variants[item.foodVariantId] ?: return null
        return MealPart.OfFood(item.id, food, variant, checkNotNull(item.grams))
    }
}

private fun MealEntity.toMeal(parts: List<MealPart>) =
    SetMeal(
        id = id,
        name = name,
        goodFor = goodFor,
        parts = parts,
        isOwn = !isBuiltIn,
        copiedFromId = copiedFromId,
    )

private fun SetMeal.itemEntities() =
    parts.mapIndexed { position, part ->
        val food = part as? MealPart.OfFood
        val recipe = part as? MealPart.OfRecipe
        MealItemEntity(
            id = part.id,
            mealId = id,
            position = position,
            foodVariantId = food?.variant?.id,
            grams = food?.grams,
            recipeId = recipe?.recipe?.id,
            halfServings = recipe?.halfServings,
        )
    }
