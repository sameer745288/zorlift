package io.github.sameer745288.zorlift.meals

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.food.DailyTargets
import io.github.sameer745288.zorlift.domain.food.FoodDiaryRepository
import io.github.sameer745288.zorlift.domain.food.MealDay
import io.github.sameer745288.zorlift.domain.food.MealPlanRepository
import io.github.sameer745288.zorlift.domain.food.SoakNight
import io.github.sameer745288.zorlift.domain.food.TargetRepository
import io.github.sameer745288.zorlift.domain.food.mealWeek
import io.github.sameer745288.zorlift.domain.food.on
import io.github.sameer745288.zorlift.domain.food.soakOn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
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
)

@HiltViewModel
class MealWeekViewModel
    @Inject
    constructor(
        plan: MealPlanRepository,
        diary: FoodDiaryRepository,
        targets: TargetRepository,
        private val saved: SavedStateHandle,
        clock: Clock,
    ) : ViewModel() {
        private val selected = saved.getStateFlow<Long?>(SELECTED, null)

        /** Null until everything has been read. */
        val state: StateFlow<MealWeekState?> =
            combine(plan.now(diary, clock), targets.all, selected) { (today, planned, entries), targets, selected ->
                val days = mealWeek(today, planned, entries)
                // Today once the selected day is over.
                val day = days.find { it.date.toEpochDay() == selected } ?: days.first()
                MealWeekState(
                    today = today,
                    days = days,
                    selected = day,
                    targets = targets.on(day.date),
                    planned = planned.count { it.date <= days.last().date },
                    soak =
                        listOf(day.date.minusDays(1), day.date)
                            .filter { it >= today }
                            .firstNotNullOfOrNull(planned::soakOn),
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        fun select(date: LocalDate) {
            saved[SELECTED] = date.toEpochDay()
        }

        private companion object {
            const val SELECTED = "selected"
        }
    }
