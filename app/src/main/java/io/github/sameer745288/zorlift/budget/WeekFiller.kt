package io.github.sameer745288.zorlift.budget

import dagger.hilt.android.scopes.ActivityRetainedScoped
import io.github.sameer745288.zorlift.domain.food.DayOfMeals
import io.github.sameer745288.zorlift.domain.food.DietFilter
import io.github.sameer745288.zorlift.domain.food.FoodDiaryRepository
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.MealDay
import io.github.sameer745288.zorlift.domain.food.MealPlanRepository
import io.github.sameer745288.zorlift.domain.food.fillWeek
import io.github.sameer745288.zorlift.domain.food.gaps
import io.github.sameer745288.zorlift.domain.food.hasSoyaChunks
import io.github.sameer745288.zorlift.domain.food.isSoyaChunks
import io.github.sameer745288.zorlift.domain.food.mealWeek
import io.github.sameer745288.zorlift.meals.now
import io.github.sameer745288.zorlift.nutrition.localTime
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.Clock
import javax.inject.Inject

/** What Zorlift put on the plan, until the user leaves the week. */
data class FilledWeek(
    val ids: List<String>,
    /** The meals for which nothing fits. */
    val leftEmpty: Int,
    val diet: DietFilter,
    /** Null without a limit. */
    val rupeesADay: Int?,
    /** It is there again and again, because nothing else has as much protein for the money. */
    val isSoyaOften: Boolean,
    /** Days with something new that still have less protein than the user wants. */
    val daysShortOfProtein: Int,
)

/** Puts meals on the empty places of the coming week. */
@ActivityRetainedScoped
class WeekFiller
    @Inject
    constructor(
        private val source: BudgetSource,
        private val plan: MealPlanRepository,
        private val diary: FoodDiaryRepository,
        private val clock: Clock,
        private val work: CoroutineDispatcher,
    ) {
        private val mutableFilled = MutableStateFlow<FilledWeek?>(null)

        val filled: StateFlow<FilledWeek?> = mutableFilled.asStateFlow()

        /** Returns false when nothing was saved. */
        suspend fun fill(
            /** The day that the user has seen and liked. */
            first: DayOfMeals? = null,
        ): Boolean {
            val now = source.now.first()
            val budget = now.budget
            val prices = now.prices.takeIf { budget.rupeesAMonth != null }
            val days = week()
            val meals =
                withContext(work) {
                    now.searchFor(budget.diet).fillWeek(days, stillToCome(), prices, first, now::wishesOn)
                }
            val ids = plan.fill(meals) ?: return false
            val after = week()
            val changed = meals.map { it.date }.toSet()
            mutableFilled.value =
                FilledWeek(
                    ids = ids,
                    leftEmpty = gaps(after),
                    diet = budget.diet,
                    rupeesADay = budget.rupeesADay,
                    isSoyaOften =
                        meals.count { it.dish.hasSoyaChunks } >= OFTEN &&
                            prices?.cheapestProtein()?.isSoyaChunks == true,
                    daysShortOfProtein =
                        after.count {
                            val protein = it.total.nutrition.proteinMilligrams ?: 0
                            it.date in changed && !now.wishesOn(it.date).isReachedWith(protein)
                        },
                )
            return true
        }

        /** Returns false when nothing was changed. */
        suspend fun undo(): Boolean {
            val ids = filled.value?.ids ?: return false
            return plan.clear(ids).also { if (it) forget() }
        }

        fun forget() {
            mutableFilled.value = null
        }

        private suspend fun week(): List<MealDay> {
            val (today, planned, entries) = plan.now(diary, clock).first()
            return mealWeek(today, planned, entries)
        }

        /** The meals of the week that can still be filled. */
        fun gaps(week: List<MealDay>): Int =
            week.withIndex().sumOf { (index, day) -> day.gaps(isToday = index == 0, stillToCome()).size }

        private fun stillToCome(): Meal = Meal.stillToComeAt(clock.localTime().toLocalTime())

        private companion object {
            const val OFTEN = 3
        }
    }
