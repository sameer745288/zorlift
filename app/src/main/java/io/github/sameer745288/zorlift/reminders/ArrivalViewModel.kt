package io.github.sameer745288.zorlift.reminders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.MealPlanRepository
import io.github.sameer745288.zorlift.domain.planning.PlanRepository
import io.github.sameer745288.zorlift.domain.planning.PlannedStatus
import io.github.sameer745288.zorlift.domain.planning.nextUp
import io.github.sameer745288.zorlift.domain.training.HistoryRepository
import io.github.sameer745288.zorlift.domain.training.WorkoutRepository
import io.github.sameer745288.zorlift.navigation.AddFood
import io.github.sameer745288.zorlift.navigation.Body
import io.github.sameer745288.zorlift.navigation.Insights
import io.github.sameer745288.zorlift.navigation.LiveWorkout
import io.github.sameer745288.zorlift.navigation.Nutrition
import io.github.sameer745288.zorlift.navigation.Recover
import io.github.sameer745288.zorlift.navigation.Settings
import io.github.sameer745288.zorlift.nutrition.FoodLog
import io.github.sameer745288.zorlift.nutrition.localTime
import io.github.sameer745288.zorlift.workout.StartResult
import io.github.sameer745288.zorlift.workout.StartWorkout
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.ZoneId
import javax.inject.Inject

/** Where a button of a notification leads. */
enum class Arrival { START_WORKOUT, OPEN_WORKOUT, ADD_WEIGHT, BACK_UP, LOOK_BACK, ADD_DINNER, EAT_DINNER }

@HiltViewModel
class ArrivalViewModel
    @Inject
    constructor(
        private val plans: PlanRepository,
        private val history: HistoryRepository,
        private val workouts: WorkoutRepository,
        private val startWorkout: StartWorkout,
        private val meals: MealPlanRepository,
        private val log: FoodLog,
        private val clock: Clock,
    ) : ViewModel() {
        private val ready = Channel<NavKey>(Channel.CONFLATED)

        /** The screens to open, one after the other. */
        val screens: Flow<NavKey> = ready.receiveAsFlow()

        fun arrive(arrival: Arrival) {
            viewModelScope.launch {
                when (arrival) {
                    Arrival.START_WORKOUT -> startToday()
                    Arrival.OPEN_WORKOUT -> LiveWorkout.takeIf { workouts.live.first() != null }
                    Arrival.ADD_WEIGHT -> Body(startsAdding = true)
                    Arrival.BACK_UP -> Settings()
                    Arrival.LOOK_BACK -> Insights
                    Arrival.ADD_DINNER -> AddFood(Meal.DINNER)
                    Arrival.EAT_DINNER -> eatDinner()
                }?.let { ready.send(it) }
            }
        }

        /** The page then shows what was added, with a way back, or that it is still on the plan. */
        private suspend fun eatDinner(): NavKey {
            val today = clock.localTime().toLocalDate()
            meals
                .since(today)
                .first()
                .find { it.date == today && it.meal == Meal.DINNER }
                ?.let { log.eat(it) }
            return Nutrition
        }

        /** Null leaves the user where the app opens, for example when the workout has been done since. */
        private suspend fun startToday(): NavKey? {
            val today = clock.instant().atZone(ZoneId.systemDefault()).toLocalDate()
            val next = plans.schedule.first().nextUp(history.workouts.first(), today)
            if (next?.status != PlannedStatus.TODAY) return null
            return when (startWorkout(next.routine.id)) {
                StartResult.STARTED -> LiveWorkout
                StartResult.ALREADY_OPEN -> Recover(wasClosed = false)
                StartResult.NOT_SAVED -> null
            }
        }
    }
