package io.github.sameer745288.zorlift.budget

import io.github.sameer745288.zorlift.domain.food.FoodDiaryRepository
import io.github.sameer745288.zorlift.domain.food.FoodEntry
import io.github.sameer745288.zorlift.domain.food.FoodPrice
import io.github.sameer745288.zorlift.domain.food.FoodRepository
import io.github.sameer745288.zorlift.domain.food.PriceList
import io.github.sameer745288.zorlift.domain.food.PriceRepository
import io.github.sameer745288.zorlift.domain.food.RecipeRepository
import io.github.sameer745288.zorlift.nutrition.localTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import java.time.Clock
import javax.inject.Inject

/** What the user paid, and what food costs with that. */
class PriceBook
    @Inject
    constructor(
        private val foods: FoodRepository,
        private val recipes: RecipeRepository,
        private val prices: PriceRepository,
        private val diary: FoodDiaryRepository,
        private val clock: Clock,
    ) {
        /** Looks at the clock each time that a screen comes back, because it may be another day. */
        val now: Flow<PriceList> =
            flow {
                val today = clock.localTime().toLocalDate()
                emitAll(
                    combine(foods.all.catch { emit(emptyList()) }, prices.all) { foods, prices ->
                        PriceList(foods, prices, today)
                    },
                )
            }

        /** With what they cost today. */
        suspend fun price(entries: List<FoodEntry>): List<FoodEntry> {
            val prices = now.first()
            val recipes = recipes.all.catch { emit(emptyList()) }.first()
            return entries.map { it.copy(paise = prices.costOf(it.eaten, recipes)) }
        }

        /** Counts for all of today, also for what is eaten already. Returns false when nothing was saved. */
        suspend fun save(price: FoodPrice): Boolean {
            if (!prices.save(listOf(price))) return false
            val today = clock.localTime().toLocalDate()
            val before = diary.since(today).first().filter { it.date == today }
            val changed = price(before).filter { it.paise != null && it !in before }
            if (changed.isNotEmpty()) diary.save(changed)
            return true
        }

        /** Returns everything that was known about the price of the food, or null when nothing was removed. */
        suspend fun remove(foodId: String): List<FoodPrice>? {
            val known = prices.all.first().filter { it.foodId == foodId }
            return known.takeIf { prices.remove(foodId) }
        }

        suspend fun putBack(removed: List<FoodPrice>): Boolean = prices.save(removed)
    }
