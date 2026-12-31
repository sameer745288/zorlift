package io.github.sameer745288.zorlift.data.food

import android.database.SQLException
import io.github.sameer745288.zorlift.data.database.FoodPriceEntity
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.food.FoodPrice
import io.github.sameer745288.zorlift.domain.food.PriceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.Clock

class RoomPriceRepository(
    private val database: ZorliftDatabase,
    private val clock: Clock,
) : PriceRepository {
    private val dao = database.food()

    override val all: Flow<List<FoodPrice>> =
        database.invalidationTracker
            .createFlow("food_price")
            .map { dao.prices().map { it.toPrice() } }
            .distinctUntilChanged()

    override suspend fun save(prices: List<FoodPrice>): Boolean =
        try {
            val now = clock.instant()
            dao.save(
                prices.map {
                    FoodPriceEntity(it.foodId, it.since, it.paise, it.unit, it.amount, it.grams, updatedAt = now)
                },
            )
            true
        } catch (_: SQLException) {
            false
        }

    override suspend fun remove(foodId: String): Boolean =
        try {
            dao.deletePrices(foodId) > 0
        } catch (_: SQLException) {
            false
        }
}

private fun FoodPriceEntity.toPrice() = FoodPrice(foodId, sinceDate, paise, unit, amount, grams)
