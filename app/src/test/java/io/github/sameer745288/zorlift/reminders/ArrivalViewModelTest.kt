package io.github.sameer745288.zorlift.reminders

import androidx.navigation3.runtime.NavKey
import io.github.sameer745288.zorlift.budget.priceBook
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.planning.Plan
import io.github.sameer745288.zorlift.domain.planning.PlannedRoutine
import io.github.sameer745288.zorlift.domain.training.FinishedWorkout
import io.github.sameer745288.zorlift.history.FakeHistoryRepository
import io.github.sameer745288.zorlift.meals.FakeMealPlanRepository
import io.github.sameer745288.zorlift.meals.RiceTwice
import io.github.sameer745288.zorlift.meals.TwoRoti
import io.github.sameer745288.zorlift.navigation.AddFood
import io.github.sameer745288.zorlift.navigation.Body
import io.github.sameer745288.zorlift.navigation.Insights
import io.github.sameer745288.zorlift.navigation.LiveWorkout
import io.github.sameer745288.zorlift.navigation.Nutrition
import io.github.sameer745288.zorlift.navigation.Recover
import io.github.sameer745288.zorlift.navigation.Settings
import io.github.sameer745288.zorlift.nutrition.FakeFoodDiaryRepository
import io.github.sameer745288.zorlift.nutrition.FoodLog
import io.github.sameer745288.zorlift.planner.FakePlanRepository
import io.github.sameer745288.zorlift.workout.StartWorkout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class ArrivalViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val today = LocalDate.of(2026, 12, 21)
    private val history = FakeHistoryRepository()
    private val workouts = FakeWorkoutRepository()
    private val diary = FakeFoodDiaryRepository()
    private val meals = FakeMealPlanRepository(diary)
    private val plan =
        Plan("plan", "Plan", today, weeks = null, days = mapOf(today.dayOfWeek to PlannedRoutine("push", "Push A")))

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val zone = ZoneId.systemDefault()
    private val clock = Clock.fixed(today.atTime(18, 0).atZone(zone).toInstant(), zone)
    private val log = FoodLog(diary, meals, priceBook(diary, clock), clock)
    private val viewModel by lazy {
        ArrivalViewModel(FakePlanRepository(plan), history, workouts, StartWorkout(workouts), meals, log, clock)
    }

    @Test
    fun `a button starts the workout of today once`() =
        runTest(dispatcher) {
            assertEquals("None is open", null, arrive(Arrival.OPEN_WORKOUT))
            assertEquals(LiveWorkout, arrive(Arrival.START_WORKOUT))
            assertEquals(LiveWorkout, arrive(Arrival.OPEN_WORKOUT))
            assertEquals("push", workouts.live.value?.routineId)
            assertEquals(Recover(wasClosed = false), arrive(Arrival.START_WORKOUT))

            workouts.live.value = null
            history.workouts.value =
                listOf(FinishedWorkout("1", "Push A", today, minutes = 50, sets = 12, routineId = "push"))
            assertEquals("It is done already", null, arrive(Arrival.START_WORKOUT))
            assertEquals(null, workouts.live.value)

            assertEquals(Body(startsAdding = true), arrive(Arrival.ADD_WEIGHT))
            assertEquals(Settings(), arrive(Arrival.BACK_UP))
            assertEquals(Insights, arrive(Arrival.LOOK_BACK))
            assertEquals(AddFood(Meal.DINNER), arrive(Arrival.ADD_DINNER))
        }

    @Test
    fun `a button logs the planned dinner of today once, and it can be taken back`() =
        runTest(dispatcher) {
            assertEquals("Nothing is planned", Nutrition, arrive(Arrival.EAT_DINNER))
            meals.plan(today, Meal.LUNCH, RiceTwice)
            meals.plan(today, Meal.DINNER, TwoRoti)
            meals.plan(today.plusDays(1), Meal.DINNER, RiceTwice)
            repeat(2) { assertEquals(Nutrition, arrive(Arrival.EAT_DINNER)) }
            val eaten = diary.entries.value.single()
            assertEquals(Meal.DINNER to "Roti", eaten.meal to eaten.name)

            log.undo()
            assertTrue(diary.entries.value.isEmpty())
        }

    private fun TestScope.arrive(arrival: Arrival): NavKey? {
        var screen: NavKey? = null
        val job = launch { screen = viewModel.screens.first() }
        viewModel.arrive(arrival)
        runCurrent()
        job.cancel()
        return screen
    }
}
