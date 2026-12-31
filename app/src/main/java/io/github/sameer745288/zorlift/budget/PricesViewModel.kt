package io.github.sameer745288.zorlift.budget

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.FoodPrice
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import javax.inject.Inject

data class PricesState(
    val today: LocalDate,
    /** What the meals that the user can eat are made of. */
    val foodsOfMeals: Int,
    /** Those of them without a price. The ones that complete a day soonest come first. */
    val missing: List<MissingPrice>,
    val mealsLeftOut: Int,
    /** By name, also of foods that no meal needs. */
    val prices: List<PricedFood>,
)

data class MissingPrice(
    val food: Food,
    /** The names of the meals that wait for it. */
    val meals: List<String>,
)

data class PricedFood(
    val food: Food,
    val price: FoodPrice,
)

@HiltViewModel
class PricesViewModel
    @Inject
    constructor(
        source: BudgetSource,
        work: CoroutineDispatcher,
    ) : ViewModel() {
        /** Null until everything has been read. */
        val state: StateFlow<PricesState?> =
            source.now
                .map { now ->
                    val waiting = now.mealsToEat.associateWith { now.prices.withoutPrice(it) }
                    PricesState(
                        today = now.today,
                        foodsOfMeals = now.toEnter.foods.size,
                        missing =
                            now.toEnter.missing.map { food ->
                                MissingPrice(food, waiting.filterValues { food in it }.map { it.key.name })
                            },
                        mealsLeftOut = now.toEnter.mealsLeftOut,
                        prices =
                            now.foods
                                .mapNotNull { food -> now.prices.priceOf(food.id)?.let { PricedFood(food, it) } }
                                .sortedBy { it.food.name },
                    )
                }.flowOn(work)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    }
