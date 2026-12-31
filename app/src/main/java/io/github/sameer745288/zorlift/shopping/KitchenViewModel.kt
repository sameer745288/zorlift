package io.github.sameer745288.zorlift.shopping

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.KitchenRepository
import io.github.sameer745288.zorlift.domain.food.foodsToBuy
import io.github.sameer745288.zorlift.domain.food.hasAtHome
import io.github.sameer745288.zorlift.domain.food.isRunningLow
import io.github.sameer745288.zorlift.domain.food.putAway
import io.github.sameer745288.zorlift.domain.food.useUp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class KitchenState(
    val runningLow: List<Food>,
    /** Without what is running low. */
    val foods: List<FoodInKitchen>,
    val changeFailed: Boolean,
)

data class FoodInKitchen(
    val food: Food,
    val isAtHome: Boolean,
)

@HiltViewModel
class KitchenViewModel
    @Inject
    constructor(
        private val source: ShoppingSource,
        private val kitchen: KitchenRepository,
    ) : ViewModel() {
        private val changeFailed = MutableStateFlow(false)

        /** Null until everything has been read. */
        val state: StateFlow<KitchenState?> =
            combine(source.now, changeFailed) { now, changeFailed ->
                val added = now.kitchen.foods.map { it.foodId }
                val listed =
                    now.kitchen.list
                        ?.items
                        .orEmpty()
                        .map { it.foodId }
                val shown = foodsToBuy(now.foods, now.recipes, now.planned) + added + listed
                // Always in the same order, so that nothing jumps away from the finger.
                val (low, others) = now.foods.filter { it.id in shown }.partition(now.kitchen::isRunningLow)
                KitchenState(
                    runningLow = low,
                    foods = others.map { FoodInKitchen(it, now.kitchen.hasAtHome(it, now.today)) },
                    changeFailed = changeFailed,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        fun change(
            food: Food,
            isAtHome: Boolean,
        ) {
            viewModelScope.launch {
                val today = source.now.first().today
                changeFailed.value =
                    !kitchen.change {
                        if (isAtHome) it.putAway(setOf(food.id), today) else it.useUp(food.id, today)
                    }
            }
        }
    }
