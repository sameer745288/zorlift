package io.github.sameer745288.zorlift.data.food

import android.database.SQLException
import androidx.room3.withWriteTransaction
import io.github.sameer745288.zorlift.data.database.FoodEntryEntity
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.food.FoodDiaryRepository
import io.github.sameer745288.zorlift.domain.food.FoodEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.Clock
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
                val now = clock.instant()
                entries.forEach { entry ->
                    dao.save(
                        FoodEntryEntity(
                            id = entry.id,
                            localDate = entry.date,
                            eatenAt = entry.eatenAt,
                            meal = entry.meal,
                            name = entry.name,
                            foodVariantId = entry.variantId,
                            grams = entry.grams,
                            nutrition = entry.nutrition.toColumns(),
                            createdAt = dao.createdAt(entry.id) ?: now,
                            updatedAt = now,
                        ),
                    )
                }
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

private fun FoodEntryEntity.toEntry() =
    FoodEntry(
        id = id,
        date = localDate,
        eatenAt = eatenAt,
        meal = meal,
        name = name,
        variantId = foodVariantId,
        grams = grams,
        nutrition = nutrition.toNutrition(),
    )
