package io.github.sameer745288.zorlift.nutrition

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.food.BudgetRepository
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.FoodDiaryRepository
import io.github.sameer745288.zorlift.domain.food.FoodRepository
import io.github.sameer745288.zorlift.domain.food.FoodSpending
import io.github.sameer745288.zorlift.domain.food.FoodWeek
import io.github.sameer745288.zorlift.domain.food.TargetRepository
import io.github.sameer745288.zorlift.domain.food.foodSpending
import io.github.sameer745288.zorlift.domain.food.foodWeek
import io.github.sameer745288.zorlift.domain.training.HistoryRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import javax.inject.Inject

data class FoodWeekState(
    val week: FoodWeek,
    /** The protein of a glass of milk and a katori of dal together. Null when the food list does not know it. */
    val milkAndDalMilligrams: Int?,
    /** Null without a budget, and when nobody knows what the food cost. */
    val spending: FoodSpending?,
)

@HiltViewModel
class FoodWeekViewModel
    @Inject
    constructor(
        diary: FoodDiaryRepository,
        targets: TargetRepository,
        history: HistoryRepository,
        foods: FoodRepository,
        budgets: BudgetRepository,
        clock: Clock,
    ) : ViewModel() {
        /** Null until everything has been read. */
        val state: StateFlow<FoodWeekState?> =
            flow {
                val today = clock.localTime().toLocalDate()
                emitAll(
                    combine(
                        diary.since(today.minusDays(7)),
                        targets.all,
                        history.workouts,
                        foods.all.catch { emit(emptyList()) },
                        budgets.all,
                    ) { entries, targets, workouts, foods, budgets ->
                        val portions = listOf("cow-milk", "dal").mapNotNull { foods.proteinOfAPortion(it) }
                        FoodWeekState(
                            week = foodWeek(today, entries, targets, workouts.map { it.date }.toSet()),
                            milkAndDalMilligrams = portions.takeIf { it.size == 2 }?.sum(),
                            spending = foodSpending(today, entries, budgets),
                        )
                    },
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    }

private fun List<Food>.proteinOfAPortion(id: String): Int? {
    val variant = find { it.id == id }?.variants?.first() ?: return null
    return variant.portions.firstOrNull()?.let { variant.nutrition.of(it.grams).proteinMilligrams }
}
