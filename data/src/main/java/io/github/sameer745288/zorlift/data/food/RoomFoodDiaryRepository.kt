package io.github.sameer745288.zorlift.data.food

import android.database.SQLException
import androidx.room3.withWriteTransaction
import io.github.sameer745288.zorlift.data.database.FoodDao
import io.github.sameer745288.zorlift.data.database.FoodEntryEntity
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.food.Eaten
import io.github.sameer745288.zorlift.domain.food.FoodDiaryRepository
import io.github.sameer745288.zorlift.domain.food.FoodEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant
import java.time.LocalDate

class RoomFoodDiaryRepository(
    private val database: ZorliftDatabase,
    private val clock: Clock,
) : FoodDiaryRepository {
    private val dao = database.food()

    override fun since(date: LocalDate): Flow<List<FoodEntry>> =
        database.invalidationTracker
            .createFlow("food_entry")
            .map { dao.entriesSince(date).map { it.toEntry() } }
            .distinctUntilChanged()

    override suspend fun save(entries: List<FoodEntry>): Boolean =
        try {
            database.withWriteTransaction {
                dao.save(entries, clock.instant())
            }
            true
        } catch (_: SQLException) {
            false
        }

    override suspend fun delete(ids: List<String>): Boolean =
        try {
            dao.deleteEntries(ids) > 0
        } catch (_: SQLException) {
            false
        }
}

/** Adds what is new and replaces what is there. */
internal suspend fun FoodDao.save(
    entries: List<FoodEntry>,
    now: Instant,
) = entries.forEach { entry ->
    val food = entry.eaten as? Eaten.OfFood
    val recipe = entry.eaten as? Eaten.OfRecipe
    save(
        FoodEntryEntity(
            id = entry.id,
            localDate = entry.date,
            eatenAt = entry.eatenAt,
            meal = entry.meal,
            name = entry.name,
            foodVariantId = food?.variantId,
            grams = food?.grams,
            recipeId = recipe?.recipeId,
            halfServings = recipe?.halfServings,
            nutrition = entry.nutrition.toColumns(),
            // The plan may have changed since it was eaten.
            plannedMealId = entry.plannedMealId?.takeIf { isPlanned(it) },
            paise = entry.paise,
            createdAt = createdAt(entry.id) ?: now,
            updatedAt = now,
        ),
    )
}

private fun FoodEntryEntity.toEntry() =
    FoodEntry(
        id = id,
        date = localDate,
        eatenAt = eatenAt,
        meal = meal,
        name = name,
        eaten =
            if (recipeId == null) {
                Eaten.OfFood(foodVariantId, checkNotNull(grams))
            } else {
                Eaten.OfRecipe(recipeId, checkNotNull(halfServings))
            },
        nutrition = nutrition.toNutrition(),
        plannedMealId = plannedMealId,
        paise = paise,
    )
