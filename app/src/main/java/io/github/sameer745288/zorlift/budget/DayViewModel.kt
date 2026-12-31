package io.github.sameer745288.zorlift.budget

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.food.BudgetRepository
import io.github.sameer745288.zorlift.domain.food.DailyTargets
import io.github.sameer745288.zorlift.domain.food.DayAnswer
import io.github.sameer745288.zorlift.domain.food.DayOfMeals
import io.github.sameer745288.zorlift.domain.food.DayWishes
import io.github.sameer745288.zorlift.domain.food.DietFilter
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.FoodBudget
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.MealSearch
import io.github.sameer745288.zorlift.domain.food.Saving
import io.github.sameer745288.zorlift.domain.food.TargetRepository
import io.github.sameer745288.zorlift.domain.food.Way
import io.github.sameer745288.zorlift.domain.food.answerFor
import io.github.sameer745288.zorlift.domain.food.on
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DayState(
    val wishes: DayWishes,
    val diet: DietFilter,
    /** Null without anything to aim for. */
    val answer: DayAnswer?,
    /** The day that the user looks at. Null while the page says why there is none. */
    val day: DayOfMeals?,
    /** What each meal of [day] costs. */
    val costs: Map<Meal, Int?>,
    /** How [day] can cost less. */
    val saving: Saving?,
    val mealsLeftOut: Int,
    val foodsWithoutPrice: List<Food>,
    val undoable: DayChange?,
    val changeFailed: Boolean,
)

/** What the user changed on this page, with what it was before. */
sealed interface DayChange {
    data class Swapped(
        val meal: Meal,
        val before: DayOfMeals,
    ) : DayChange

    data class OtherBudget(
        val now: FoodBudget,
        val before: FoodBudget,
    ) : DayChange

    data class OtherTargets(
        val now: DailyTargets,
        val before: DailyTargets,
    ) : DayChange
}

@HiltViewModel
class DayViewModel
    @Inject
    constructor(
        private val source: BudgetSource,
        private val budgets: BudgetRepository,
        private val targets: TargetRepository,
        private val filler: WeekFiller,
        work: CoroutineDispatcher,
    ) : ViewModel() {
        private val choice = MutableStateFlow(Choice())
        private val undoable = MutableStateFlow<DayChange?>(null)
        private val changeFailed = MutableStateFlow(false)
        private val mutableIsUsed = MutableStateFlow(false)
        private var isSaving = false

        /** The week is filled, starting with this day. */
        val isUsed: StateFlow<Boolean> = mutableIsUsed.asStateFlow()

        /** What the user did with the answer on the page. */
        private data class Choice(
            /** Looks at the best day, although it is short of protein. */
            val showsAnyway: Boolean = false,
            /** The found day, and what became of it. */
            val swapped: Pair<DayOfMeals, DayOfMeals>? = null,
        )

        private class Answered(
            val now: BudgetNow,
            val wishes: DayWishes,
            val search: MealSearch,
            val answer: DayAnswer?,
        )

        private val answered =
            source.now.map { now ->
                val wishes = now.wishesOn(now.today)
                val answer = if (wishes.hasNoAim) null else answerFor(wishes, now.budget.diet, now::searchFor)
                Answered(now, wishes, now.searchFor(now.budget.diet), answer)
            }

        /** Null until the search is over. */
        val state: StateFlow<DayState?> =
            combine(answered, choice, undoable, changeFailed) { found, choice, undoable, changeFailed ->
                val best =
                    when (val answer = found.answer) {
                        is DayAnswer.Enough -> answer.day
                        is DayAnswer.TooLittleProtein -> answer.day.takeIf { choice.showsAnyway }
                        is DayAnswer.NothingFits, DayAnswer.NoFullDay, null -> null
                    }
                val day = choice.swapped?.takeIf { it.first == best }?.second ?: best
                DayState(
                    wishes = found.wishes,
                    diet = found.now.budget.diet,
                    answer = found.answer,
                    day = day,
                    costs =
                        day
                            ?.meals
                            .orEmpty()
                            .mapValues { (_, dish) -> found.now.prices.costOf(dish) },
                    saving = day?.let { found.search.saving(it, found.wishes) },
                    mealsLeftOut = found.now.toEnter.mealsLeftOut,
                    foodsWithoutPrice = found.now.toEnter.missing,
                    undoable = undoable,
                    changeFailed = changeFailed,
                )
            }.flowOn(work)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        fun showAnyway() {
            choice.value = Choice(showsAnyway = true)
        }

        /** Whether the page went back to why there is no better day. */
        fun goBack(): Boolean {
            val showsAnyway = choice.value.showsAnyway && state.value?.answer is DayAnswer.TooLittleProtein
            if (showsAnyway) choice.value = Choice()
            return showsAnyway
        }

        fun swap() {
            val now = state.value ?: return
            val day = now.day ?: return
            val saving = now.saving ?: return
            val found = choice.value.swapped?.first ?: day
            choice.value = choice.value.copy(swapped = found to day.with(saving))
            undoable.value = DayChange.Swapped(saving.meal, before = day)
        }

        /** Changes the one thing that it says. The page then shows the new day. */
        fun choose(way: Way) =
            save {
                val now = source.now.first()
                val budget = now.budget
                when (way) {
                    is Way.Spend -> {
                        change(budget, budget.copy(rupeesAMonth = way.rupeesADay * FoodBudget.DAYS_A_MONTH))
                    }

                    is Way.EatMoreKinds -> {
                        change(budget, budget.copy(diet = way.diet))
                    }

                    is Way.AimLower -> {
                        val before = now.targets.on(now.today) ?: return@save false
                        val lower = before.copy(proteinGrams = way.proteinGrams)
                        targets.change(lower).also { if (it) offerUndo(DayChange.OtherTargets(lower, before)) }
                    }

                    Way.OwnMeal -> {
                        true
                    }
                }
            }

        fun useForThisWeek() {
            val day = state.value?.day ?: return
            if (isUsed.value) return
            save { filler.fill(first = day).also { mutableIsUsed.value = it } }
        }

        private suspend fun change(
            before: FoodBudget,
            now: FoodBudget,
        ): Boolean = budgets.change(now).also { if (it) offerUndo(DayChange.OtherBudget(now, before)) }

        private fun offerUndo(change: DayChange) {
            choice.value = Choice()
            undoable.value = change
        }

        fun undo() =
            save {
                val isUndone =
                    when (val change = undoable.value) {
                        null -> {
                            true
                        }

                        is DayChange.Swapped -> {
                            choice.value =
                                choice.value.let { it.copy(swapped = it.swapped?.copy(second = change.before)) }
                            true
                        }

                        is DayChange.OtherBudget -> {
                            budgets.change(change.before)
                        }

                        is DayChange.OtherTargets -> {
                            targets.change(change.before)
                        }
                    }
                if (isUndone) undoable.value = null
                isUndone
            }

        fun forgetUndo() {
            undoable.value = null
        }

        private fun save(save: suspend () -> Boolean) {
            if (isSaving) return
            isSaving = true
            viewModelScope.launch {
                changeFailed.value = !save()
                isSaving = false
            }
        }
    }
