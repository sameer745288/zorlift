package io.github.sameer745288.zorlift.nutrition

import io.github.sameer745288.zorlift.domain.food.Drink
import io.github.sameer745288.zorlift.domain.food.WaterRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.util.UUID

/** In millilitres. */
internal const val GLASS = 250

/** The oldest comes first. */
internal fun WaterRepository.today(clock: Clock): Flow<List<Drink>> =
    flow {
        val today = clock.localTime().toLocalDate()
        emitAll(since(today).map { drinks -> drinks.filter { it.date == today } })
    }

/** Null when it was not saved. */
internal suspend fun WaterRepository.drink(
    millilitres: Int,
    clock: Clock,
): Drink? {
    val drink = Drink(UUID.randomUUID().toString(), clock.localTime().toLocalDate(), clock.instant(), millilitres)
    return drink.takeIf { save(it) }
}
