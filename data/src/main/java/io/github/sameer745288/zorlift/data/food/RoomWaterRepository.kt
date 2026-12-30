package io.github.sameer745288.zorlift.data.food

import android.database.SQLException
import io.github.sameer745288.zorlift.data.database.WaterEntryEntity
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.food.Drink
import io.github.sameer745288.zorlift.domain.food.WaterRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.LocalDate

class RoomWaterRepository(
    private val database: ZorliftDatabase,
    private val clock: Clock,
) : WaterRepository {
    private val dao = database.food()

    override fun since(date: LocalDate): Flow<List<Drink>> =
        database.invalidationTracker
            .createFlow("water_entry")
            .map { dao.waterSince(date).map { Drink(it.id, it.localDate, it.drunkAt, it.millilitres) } }
            .distinctUntilChanged()

    override suspend fun save(drink: Drink): Boolean =
        try {
            val now = clock.instant()
            dao.save(
                WaterEntryEntity(
                    id = drink.id,
                    localDate = drink.date,
                    drunkAt = drink.drunkAt,
                    millilitres = drink.millilitres,
                    createdAt = dao.waterCreatedAt(drink.id) ?: now,
                    updatedAt = now,
                ),
            )
            true
        } catch (_: SQLException) {
            false
        }

    override suspend fun delete(id: String): Boolean =
        try {
            dao.deleteWater(id) > 0
        } catch (_: SQLException) {
            false
        }
}
