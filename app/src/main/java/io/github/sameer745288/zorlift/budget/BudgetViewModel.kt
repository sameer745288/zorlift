package io.github.sameer745288.zorlift.budget

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.food.BudgetRepository
import io.github.sameer745288.zorlift.domain.food.DietFilter
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.FoodBudget
import io.github.sameer745288.zorlift.domain.food.KitchenRepository
import io.github.sameer745288.zorlift.domain.food.isFresh
import io.github.sameer745288.zorlift.domain.food.putAway
import io.github.sameer745288.zorlift.domain.food.useUp
import io.github.sameer745288.zorlift.shopping.FoodInKitchen
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

data class BudgetState(
    val budget: FoodBudget,
    /** There was no amount when the page opened, so the user types the first one. */
    val isFirst: Boolean,
    /** What the user typed is no budget. */
    val isTooLittle: Boolean,
    /** Some of what the meals need. The rest is in the kitchen. */
    val kitchen: List<FoodInKitchen>,
    val moreAtHome: Int,
    /** What the meals that the user can eat are made of. */
    val foodsOfMeals: Int,
    /** Of [foodsOfMeals]. The ones that complete a day soonest come first. */
    val missing: List<Food>,
    /** How many prices the first full day still needs. 0 when there is one, and null when no price would help. */
    val missingForADay: Int?,
    /** The ones that most meals need. */
    val prices: List<PricedFood>,
    val changeFailed: Boolean,
) {
    val needsPrices: Boolean get() = missing.isNotEmpty() && missingForADay != 0
}

@HiltViewModel
class BudgetViewModel
    @Inject
    constructor(
        private val source: BudgetSource,
        private val budgets: BudgetRepository,
        private val kitchen: KitchenRepository,
        private val saved: SavedStateHandle,
        work: CoroutineDispatcher,
    ) : ViewModel() {
        private val isFirst = saved.getStateFlow<Boolean?>(IS_FIRST, null)
        private val isTooLittle = MutableStateFlow(false)
        private val changeFailed = MutableStateFlow(false)
        private val oneAtATime = Mutex()
        private var atHomeBefore = emptySet<String>()

        /** What was shown once stays where it is, so that nothing moves away from the finger. */
        private val shown = MutableStateFlow(emptyList<String>())

        /** Null until everything has been read. */
        val state: StateFlow<BudgetState?> =
            combine(source.now, isFirst, isTooLittle, changeFailed) { now, isFirst, isTooLittle, changeFailed ->
                val toEnter = now.toEnter
                val chips = shown.updateAndGet { now.chips(it) }
                BudgetState(
                    budget = now.budget,
                    isFirst = isFirst ?: return@combine null,
                    isTooLittle = isTooLittle,
                    kitchen =
                        chips
                            .mapNotNull { id -> now.foods.find { it.id == id } }
                            .map { FoodInKitchen(it, isAtHome = it.id in now.foodsAtHome) },
                    moreAtHome = now.foodsAtHome.count { it !in chips },
                    foodsOfMeals = toEnter.foods.size,
                    missing = toEnter.missing,
                    missingForADay = toEnter.missingForADay,
                    prices =
                        toEnter.foods
                            .mapNotNull { food -> now.prices.priceOf(food.id)?.let { PricedFood(food, it) } }
                            .take(USUAL_PRICES),
                    changeFailed = changeFailed,
                )
            }.flowOn(work)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        init {
            if (isFirst.value == null) {
                viewModelScope.launch {
                    saved[IS_FIRST] =
                        source.now
                            .first()
                            .budget.rupeesAMonth == null
                }
            }
        }

        /** What was put in the kitchen from here comes after the ones that are shown [already]. */
        private fun BudgetNow.chips(already: List<String>): List<String> {
            val atHome = foodsAtHome
            if (already.isNotEmpty()) {
                val new = atHome - already.toSet() - atHomeBefore
                atHomeBefore = atHomeBefore + new
                return already + new
            }
            atHomeBefore = atHome
            val (there, others) = toEnter.foods.partition { it.id in atHome }
            val usual = others.filterNot { it.isFresh }.take(USUAL_FOODS)
            return (there + usual).take(MOST_CHIPS).map { it.id }
        }

        /** An amount that can not be a budget is none. */
        fun type(rupees: Int?) {
            val isBudget = rupees != null && rupees in FoodBudget.STEP..FoodBudget.MOST_RUPEES
            isTooLittle.value = rupees != null && !isBudget
            change { it.copy(rupeesAMonth = rupees.takeIf { isBudget }) }
        }

        /** To the next full ten rupees a day. */
        fun step(isUp: Boolean) =
            change { budget ->
                val now = budget.rupeesAMonth ?: return@change budget
                val steps = if (isUp) now / FoodBudget.STEP + 1 else (now - 1) / FoodBudget.STEP
                val next = steps * FoodBudget.STEP
                // Someone who typed less than that does not get more by asking for less.
                if (!isUp && next < LEAST_STEPPED) return@change budget
                budget.copy(rupeesAMonth = next.coerceAtMost(FoodBudget.MOST_RUPEES))
            }

        fun choose(diet: DietFilter) = change { it.copy(diet = diet) }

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

        /** From now on the page has the amount to change, not to type for the first time. */
        fun leaveFirst() {
            if (state.value?.budget?.rupeesAMonth != null) saved[IS_FIRST] = false
        }

        private fun change(change: (FoodBudget) -> FoodBudget) {
            viewModelScope.launch {
                oneAtATime.withLock {
                    val now = source.now.first().budget
                    val next = change(now)
                    if (next != now) changeFailed.value = !budgets.change(next)
                }
            }
        }

        private companion object {
            const val IS_FIRST = "isFirst"
            const val USUAL_FOODS = 3
            const val MOST_CHIPS = 6
            const val USUAL_PRICES = 3
            const val LEAST_STEPPED = 1_500
        }
    }
