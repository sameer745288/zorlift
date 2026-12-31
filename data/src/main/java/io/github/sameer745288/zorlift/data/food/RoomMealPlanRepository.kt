package io.github.sameer745288.zorlift.data.food

import android.database.SQLException
import androidx.room3.withWriteTransaction
import io.github.sameer745288.zorlift.data.database.PlannedMealEntity
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.food.Dish
import io.github.sameer745288.zorlift.domain.food.FoodEntry
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.MealPlanRepository
import io.github.sameer745288.zorlift.domain.food.NewMeal
import io.github.sameer745288.zorlift.domain.food.PlannedMeal
import io.github.sameer745288.zorlift.domain.food.SetMeal
import io.github.sameer745288.zorlift.domain.food.SingleRecipe
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.LocalDate
import java.util.UUID

class RoomMealPlanRepository(
    private val database: ZorliftDatabase,
    private val clock: Clock,
    private val meals: RoomMealRepository,
    private val recipes: RoomRecipeRepository,
) : MealPlanRepository {
    private val dao = database.meals()

    override fun since(date: LocalDate): Flow<List<PlannedMeal>> {
        val rows = database.invalidationTracker.createFlow("planned_meal").map { dao.plannedSince(date) }
        return combine(rows, meals.withRemoved, recipes.withRemoved) { rows, meals, recipes ->
            val dishes: Map<String, Dish> = meals.associate { it.meal.id to it.meal }
            val single: Map<String, Dish> = recipes.associate { it.id to SingleRecipe(it) }
            rows
                .sortedWith(compareBy({ it.localDate }, { it.slot }))
                .mapNotNull { row ->
                    val dish = dishes[row.mealId] ?: single[row.recipeId]
                    dish?.let { PlannedMeal(row.id, row.localDate, row.slot, it) }
                }
        }.distinctUntilChanged()
    }

    override suspend fun plan(
        date: LocalDate,
        meal: Meal,
        dish: Dish,
    ): Boolean =
        try {
            database.withWriteTransaction {
                // Another dish is another plan, so that food of the old one can not count for it.
                val before = dao.plannedFor(date, meal)
                if (before != null && dao.deletePlanned(before.id) == 0) return@withWriteTransaction false
                insert(date, meal, dish)
                true
            }
        } catch (_: SQLException) {
            false
        }

    override suspend fun fill(meals: List<NewMeal>): List<String>? =
        try {
            database.withWriteTransaction {
                meals
                    .filter { dao.plannedFor(it.date, it.meal) == null }
                    .map { insert(it.date, it.meal, it.dish) }
            }
        } catch (_: SQLException) {
            null
        }

    private suspend fun insert(
        date: LocalDate,
        meal: Meal,
        dish: Dish,
    ): String {
        val now = clock.instant()
        val planned =
            PlannedMealEntity(
                id = UUID.randomUUID().toString(),
                localDate = date,
                slot = meal,
                mealId = (dish as? SetMeal)?.id,
                recipeId = (dish as? SingleRecipe)?.recipe?.id,
                createdAt = now,
                updatedAt = now,
            )
        dao.insert(planned)
        return planned.id
    }

    override suspend fun clear(ids: List<String>): Boolean =
        try {
            database.withWriteTransaction { ids.sumOf { dao.deletePlanned(it) } } > 0
        } catch (_: SQLException) {
            false
        }

    override suspend fun eat(
        id: String,
        entries: List<FoodEntry>,
    ): Boolean =
        try {
            database.withWriteTransaction {
                val food = database.food()
                if (entries.isEmpty() || !food.isPlanned(id) || dao.isEaten(id)) return@withWriteTransaction false
                food.save(entries.map { it.copy(plannedMealId = id) }, clock.instant())
                true
            }
        } catch (_: SQLException) {
            false
        }
}
