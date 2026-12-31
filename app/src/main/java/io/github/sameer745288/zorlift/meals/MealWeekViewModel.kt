package io.github.sameer745288.zorlift.meals

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.budget.BudgetNow
import io.github.sameer745288.zorlift.budget.BudgetSource
import io.github.sameer745288.zorlift.budget.FilledWeek
import io.github.sameer745288.zorlift.budget.WeekFiller
import io.github.sameer745288.zorlift.domain.food.BudgetRepository
import io.github.sameer745288.zorlift.domain.food.CostTotal
import io.github.sameer745288.zorlift.domain.food.DailyTargets
import io.github.sameer745288.zorlift.domain.food.DietFilter
import io.github.sameer745288.zorlift.domain.food.FoodBudget
import io.github.sameer745288.zorlift.domain.food.FoodDiaryRepository
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.MealDay
import io.github.sameer745288.zorlift.domain.food.MealPlanRepository
import io.github.sameer745288.zorlift.domain.food.MealSlot
import io.github.sameer745288.zorlift.domain.food.SoakNight
import io.github.sameer745288.zorlift.domain.food.mealWeek
import io.github.sameer745288.zorlift.domain.food.on
import io.github.sameer745288.zorlift.domain.food.soakOn
import io.github.sameer745288.zorlift.domain.food.totalCost
import io.github.sameer745288.zorlift.domain.reminders.ReminderKind
import io.github.sameer745288.zorlift.domain.reminders.ReminderRepository
import io.github.sameer745288.zorlift.domain.reminders.willRemindToSoak
import io.github.sameer745288.zorlift.nutrition.FoodChange
import io.github.sameer745288.zorlift.nutrition.FoodLog
import io.github.sameer745288.zorlift.nutrition.localTime
import io.github.sameer745288.zorlift.reminders.ReminderNotifications
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

data class MealWeekState(
    val today: LocalDate,
    val days: List<MealDay>,
    /** One of the [days]. */
    val selected: MealDay,
    /** Of the selected day. Null when there are none. */
    val targets: DailyTargets?,
    /** How many meals the week has on its plan. */
    val planned: Int,
    /** For a meal of the selected day or of the one after it. */
    val soak: SoakNight?,
    val money: MealWeekMoney,
    /** The empty meals that can still be filled. */
    val gaps: Int,
    /** What was just filled in. */
    val filled: FilledWeek?,
    /** What the user has to say before anything can be filled in. */
    val fillQuestion: FillQuestion?,
    val remindsToSoak: Boolean,
    val undoable: FoodChange?,
    val changeFailed: Boolean,
)

/** What the food of the week costs. Nothing of it is known without prices. */
data class MealWeekMoney(
    val week: CostTotal? = null,
    /** Null without a limit. */
    val weekLimit: Int? = null,
    val day: CostTotal? = null,
    val dayLimit: Int? = null,
    /** Of the selected day. */
    val meals: Map<Meal, Int?> = emptyMap(),
)

sealed interface FillQuestion {
    /** There is nothing to aim for. */
    data object Targets : FillQuestion

    /** The budget needs prices first. */
    data class Prices(
        val missing: Int,
    ) : FillQuestion

    data object Diet : FillQuestion
}

@HiltViewModel
class MealWeekViewModel
    @Inject
    constructor(
        plan: MealPlanRepository,
        diary: FoodDiaryRepository,
        private val source: BudgetSource,
        private val budgets: BudgetRepository,
        private val filler: WeekFiller,
        reminders: ReminderRepository,
        notifications: ReminderNotifications,
        private val log: FoodLog,
        private val saved: SavedStateHandle,
        clock: Clock,
    ) : ViewModel() {
        private val selected = saved.getStateFlow<Long?>(SELECTED, null)
        private val changeFailed = MutableStateFlow(false)
        private val question = MutableStateFlow<FillQuestion?>(null)
        private var isFilling = false

        /** Whether a reminder still comes on an evening on which something has to soak. */
        private val remindsOn: Flow<(LocalDate) -> Boolean> =
            combine(reminders.choices, reminders.memory) { choices, memory ->
                { night ->
                    !notifications.isBlocked(ReminderKind.SOAK) &&
                        willRemindToSoak(night, clock.localTime(), choices, memory)
                }
            }

        /** Null until everything has been read. */
        val state: StateFlow<MealWeekState?> =
            combine(
                plan.now(diary, clock),
                combine(source.now, remindsOn, ::Pair),
                selected,
                combine(log.undoable, filler.filled, question, ::Triple),
                changeFailed,
            ) { (today, planned, entries), (now, remindsOn), selected, (undoable, filled, question), changeFailed ->
                val days = mealWeek(today, planned, entries)
                // Today once the selected day is over.
                val day = days.find { it.date.toEpochDay() == selected } ?: days.first()
                val soak =
                    listOf(day.date.minusDays(1), day.date)
                        .filter { it >= today }
                        .firstNotNullOfOrNull(planned::soakOn)
                MealWeekState(
                    today = today,
                    days = days,
                    selected = day,
                    targets = now.targets.on(day.date),
                    planned = planned.count { it.date <= days.last().date },
                    soak = soak,
                    remindsToSoak = soak != null && remindsOn(soak.night),
                    money = now.moneyFor(days, day),
                    gaps = filler.gaps(days),
                    filled = filled,
                    fillQuestion = question,
                    undoable = undoable,
                    changeFailed = changeFailed,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        fun select(date: LocalDate) {
            saved[SELECTED] = date.toEpochDay()
        }

        fun undo() {
            viewModelScope.launch { changeFailed.value = !log.undo() }
        }

        /** Fills the empty meals, or asks for what that needs. */
        fun fill() =
            whileFilling {
                val now = source.now.first()
                val missing = now.toEnter.missingForADay ?: 0
                question.value =
                    when {
                        now.wishesOn(now.today).hasNoAim -> FillQuestion.Targets
                        now.budgets.isEmpty() -> FillQuestion.Diet
                        now.budget.rupeesAMonth != null && missing > 0 -> FillQuestion.Prices(missing)
                        else -> null
                    }
                if (question.value == null) changeFailed.value = !filler.fill()
            }

        /** The first time, without a budget. After that nothing is asked any more. */
        fun fill(diet: DietFilter) =
            whileFilling {
                question.value = null
                changeFailed.value = !(budgets.change(FoodBudget(diet = diet)) && filler.fill())
            }

        fun forgetQuestion() {
            question.value = null
        }

        fun undoFill() {
            viewModelScope.launch { changeFailed.value = !filler.undo() }
        }

        private fun whileFilling(fill: suspend () -> Unit) {
            if (isFilling) return
            isFilling = true
            viewModelScope.launch {
                fill()
                isFilling = false
            }
        }

        override fun onCleared() = filler.forget()

        fun forgetUndo() = log.forget()

        private companion object {
            const val SELECTED = "selected"
        }
    }

private fun BudgetNow.moneyFor(
    days: List<MealDay>,
    day: MealDay,
): MealWeekMoney {
    if (prices.isEmpty) return MealWeekMoney()
    val costs = days.map { it.cost(prices) }
    return MealWeekMoney(
        week = CostTotal(costs.sumOf { it.paise }, costs.sumOf { it.withoutPrice }),
        weekLimit = days.map { budgetOn(it.date).rupeesADay ?: 0 }.sum().takeIf { it > 0 },
        day = day.cost(prices),
        dayLimit = budgetOn(day.date).rupeesADay,
        meals =
            day.slots.associate { slot ->
                slot.meal to
                    when (slot) {
                        is MealSlot.Empty -> {
                            null
                        }

                        is MealSlot.Planned -> {
                            prices.costOf(slot.planned.dish)
                        }

                        is MealSlot.Eaten -> {
                            slot.entries
                                .map { it.paise }
                                .totalCost()
                                .takeIf { it.withoutPrice == 0 }
                                ?.paise
                        }
                    }
            },
    )
}
