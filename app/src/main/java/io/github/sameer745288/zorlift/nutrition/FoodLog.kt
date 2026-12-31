package io.github.sameer745288.zorlift.nutrition

import dagger.hilt.android.scopes.ActivityRetainedScoped
import io.github.sameer745288.zorlift.budget.PriceBook
import io.github.sameer745288.zorlift.domain.food.Eaten
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.FoodDiaryRepository
import io.github.sameer745288.zorlift.domain.food.FoodEntry
import io.github.sameer745288.zorlift.domain.food.FoodVariant
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.MealPlanRepository
import io.github.sameer745288.zorlift.domain.food.Nutrition
import io.github.sameer745288.zorlift.domain.food.PlannedMeal
import io.github.sameer745288.zorlift.domain.food.Recipe
import io.github.sameer745288.zorlift.domain.food.eaten
import io.github.sameer745288.zorlift.domain.food.name
import io.github.sameer745288.zorlift.domain.food.nutrition
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.util.UUID
import javax.inject.Inject

/** What was just done and can still be taken back. */
sealed interface FoodChange {
    data class Added(
        val ids: List<String>,
        val meal: Meal,
        /** Null when it is the whole meal of yesterday. */
        val name: String?,
    ) : FoodChange

    data class Deleted(
        val entry: FoodEntry,
    ) : FoodChange
}

/** Changes what was eaten today. The screen that did it is gone by the time that the user can take it back. */
@ActivityRetainedScoped
class FoodLog
    @Inject
    constructor(
        private val diary: FoodDiaryRepository,
        private val plan: MealPlanRepository,
        private val prices: PriceBook,
        private val clock: Clock,
    ) {
        private val mutableUndoable = MutableStateFlow<FoodChange?>(null)

        val undoable: StateFlow<FoodChange?> = mutableUndoable.asStateFlow()

        /** Returns false when nothing was saved. */
        suspend fun add(
            food: Food,
            variant: FoodVariant,
            grams: Int,
            meal: Meal,
        ): Boolean {
            val cost = prices.now.first().costOf(food, variant, grams)
            return add(food.name, Eaten.OfFood(variant.id, grams), variant.nutrition.of(grams), cost, meal)
        }

        /** One serving. Returns false when nothing was saved. */
        suspend fun add(
            recipe: Recipe,
            meal: Meal,
        ): Boolean {
            val cost = prices.now.first().costOf(recipe)
            return add(recipe.name, Eaten.OfRecipe(recipe.id, halfServings = 2), recipe.serving, cost, meal)
        }

        private suspend fun add(
            name: String,
            eaten: Eaten,
            nutrition: Nutrition,
            paise: Int?,
            meal: Meal,
        ): Boolean = save(listOf(entry(name, eaten, nutrition, paise, meal)), meal, name)

        private fun entry(
            name: String,
            eaten: Eaten,
            nutrition: Nutrition,
            paise: Int?,
            meal: Meal,
            /** Keeps what is logged at once in order. */
            position: Int = 0,
        ) = FoodEntry(
            id = UUID.randomUUID().toString(),
            date = clock.localTime().toLocalDate(),
            eatenAt = clock.instant().plusMillis(position.toLong()),
            meal = meal,
            name = name,
            eaten = eaten,
            nutrition = nutrition,
            paise = paise,
        )

        /**
         * Every part of a meal that is planned for today, so that each can be corrected.
         * Returns false when nothing was saved, for example because it is eaten already.
         */
        suspend fun eat(planned: PlannedMeal): Boolean {
            if (planned.date != clock.localTime().toLocalDate()) return false
            val prices = prices.now.first()
            val entries =
                planned.dish.parts.mapIndexed { index, part ->
                    entry(part.name, part.eaten, part.nutrition, prices.costOf(part), planned.meal, index)
                }
            return plan.eat(planned.id, entries).also { if (it) offerUndo(entries, planned.meal, planned.dish.name) }
        }

        /** Eats the same again. Returns false when nothing was saved. */
        suspend fun copyToToday(
            entries: List<FoodEntry>,
            meal: Meal,
        ): Boolean {
            val today = clock.localTime().toLocalDate()
            val copies =
                entries.mapIndexed { index, entry ->
                    entry.copy(
                        id = UUID.randomUUID().toString(),
                        date = today,
                        // Keeps them in order.
                        eatenAt = clock.instant().plusMillis(index.toLong()),
                        plannedMealId = null,
                    )
                }
            return save(prices.price(copies), meal, name = null)
        }

        /** Returns false when nothing was changed. */
        suspend fun correct(entry: FoodEntry): Boolean =
            // What the bar says about it is no longer true.
            diary.save(listOf(entry)).also { if (it) forget() }

        /** Returns false when it is still there. */
        suspend fun delete(entry: FoodEntry): Boolean =
            diary.delete(listOf(entry.id)).also { if (it) mutableUndoable.value = FoodChange.Deleted(entry) }

        /** Returns false when nothing was taken back. */
        suspend fun undo(): Boolean {
            val isUndone =
                when (val change = mutableUndoable.value) {
                    null -> true
                    is FoodChange.Added -> diary.delete(change.ids)
                    is FoodChange.Deleted -> diary.save(listOf(change.entry))
                }
            return isUndone.also { if (it) forget() }
        }

        fun forget() {
            mutableUndoable.value = null
        }

        private suspend fun save(
            entries: List<FoodEntry>,
            meal: Meal,
            name: String?,
        ): Boolean = diary.save(entries).also { if (it) offerUndo(entries, meal, name) }

        private fun offerUndo(
            entries: List<FoodEntry>,
            meal: Meal,
            name: String?,
        ) {
            mutableUndoable.value = FoodChange.Added(entries.map { it.id }, meal, name)
        }
    }
