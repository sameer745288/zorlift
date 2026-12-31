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
    val remindsToSoak: Boolean,
    val undoable: FoodChange?,
    val undoFailed: Boolean,
)

@HiltViewModel
class MealWeekViewModel
    @Inject
    constructor(
        plan: MealPlanRepository,
        diary: FoodDiaryRepository,
        targets: TargetRepository,
        reminders: ReminderRepository,
        notifications: ReminderNotifications,
        private val log: FoodLog,
        private val saved: SavedStateHandle,
        clock: Clock,
    ) : ViewModel() {
        private val selected = saved.getStateFlow<Long?>(SELECTED, null)
        private val undoFailed = MutableStateFlow(false)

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
                combine(targets.all, remindsOn, ::Pair),
                selected,
                log.undoable,
                undoFailed,
            ) { (today, planned, entries), (targets, remindsOn), selected, undoable, undoFailed ->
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
                    targets = targets.on(day.date),
                    planned = planned.count { it.date <= days.last().date },
                    soak = soak,
                    remindsToSoak = soak != null && remindsOn(soak.night),
                    undoable = undoable,
                    undoFailed = undoFailed,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        fun select(date: LocalDate) {
            saved[SELECTED] = date.toEpochDay()
        }

        fun undo() {
            viewModelScope.launch { undoFailed.value = !log.undo() }
        }

        fun forgetUndo() = log.forget()

        private companion object {
            const val SELECTED = "selected"
        }
    }
