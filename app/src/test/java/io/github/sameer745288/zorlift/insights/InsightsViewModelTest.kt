package io.github.sameer745288.zorlift.insights

import io.github.sameer745288.zorlift.domain.planning.Plan
import io.github.sameer745288.zorlift.domain.planning.PlannedRoutine
import io.github.sameer745288.zorlift.domain.training.LiftNews
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.MuscleGroup
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.RoutineExercise
import io.github.sameer745288.zorlift.domain.training.RoutineRepository
import io.github.sameer745288.zorlift.domain.training.Targets
import io.github.sameer745288.zorlift.history.FakeHistoryRepository
import io.github.sameer745288.zorlift.history.weekly
import io.github.sameer745288.zorlift.planner.FakePlanRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class InsightsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val today = LocalDate.of(2026, 12, 28)
    private val clock =
        Clock.fixed(today.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault())
    private val plans = FakePlanRepository()
    private val history = FakeHistoryRepository()
    private val all = MutableStateFlow(listOf(upperBody, legs(sets = 8)))
    private val routines =
        object : RoutineRepository {
            override val all get() = error("Not used here")

            override val withExercises = this@InsightsViewModelTest.all

            override suspend fun byId(id: String) = error("Not used here")

            override suspend fun save(routine: Routine) = error("Not used here")

            override suspend fun remove(id: String) = error("Not used here")

            override suspend fun reorder(ids: List<String>) = error("Not used here")
        }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `shows what the plan trains least and where to add to it`() =
        runTest(dispatcher) {
            val viewModel = InsightsViewModel(plans, routines, history, clock, dispatcher)
            backgroundScope.launch { viewModel.state.collect {} }
            runCurrent()
            assertEquals("Nothing without a plan", InsightsState(week = null, LiftNews.TooEarly), viewModel.state.value)

            plans.plan = plan(DayOfWeek.MONDAY to "upper", DayOfWeek.WEDNESDAY to "legs")
            runCurrent()
            val week = checkNotNull(viewModel.state.value?.week)
            assertEquals(
                listOf(
                    GroupSets(MuscleGroup.BACK, 16),
                    GroupSets(MuscleGroup.CHEST, 14),
                    GroupSets(MuscleGroup.ARMS, 14),
                    GroupSets(MuscleGroup.SHOULDERS, 12),
                    GroupSets(MuscleGroup.LEGS, 8),
                ),
                week.groups,
            )
            assertEquals(listOf(MuscleGroup.LEGS), week.least)
            assertEquals(2 to "legs", week.missing to week.routineId)

            all.value = listOf(upperBody, legs(sets = 10))
            runCurrent()
            val balanced = checkNotNull(viewModel.state.value?.week)
            assertEquals(emptyList<MuscleGroup>(), balanced.least)
            assertNull(balanced.routineId)
        }

    @Test
    fun `without a routine for it the plan has to change`() =
        runTest(dispatcher) {
            plans.plan = plan(DayOfWeek.MONDAY to "upper").copy(startDate = today.plusDays(3))
            val viewModel = InsightsViewModel(plans, routines, history, clock, dispatcher)
            backgroundScope.launch { viewModel.state.collect {} }
            runCurrent()
            val week = checkNotNull(viewModel.state.value?.week)
            assertEquals(listOf(MuscleGroup.LEGS), week.least)
            assertNull(week.routineId)
            assertEquals("plan", week.planId)
        }

    @Test
    fun `new workouts change what is said about the lifts`() =
        runTest(dispatcher) {
            val viewModel = InsightsViewModel(plans, routines, history, clock, dispatcher)
            backgroundScope.launch { viewModel.state.collect {} }
            history.exercises.value = listOf(weekly("Bench press", today, 60, 62, 64, 66, 70))
            runCurrent()
            val news = viewModel.state.value?.lifts as LiftNews.StandingOut
            assertEquals("Bench press" to 16, news.climbing?.run { name to percent })
            assertNull(news.paused)
        }

    private fun plan(vararg days: Pair<DayOfWeek, String>) =
        Plan(
            "plan",
            "My plan",
            today,
            weeks = null,
            days =
                days.associate { (day, id) ->
                    day to PlannedRoutine(id, id)
                },
        )

    private companion object {
        val upperBody =
            routine(
                "upper",
                MuscleGroup.CHEST to 14,
                MuscleGroup.BACK to 16,
                MuscleGroup.SHOULDERS to 12,
                MuscleGroup.ARMS to 14,
            )

        fun legs(sets: Int) = routine("legs", MuscleGroup.LEGS to sets, MuscleGroup.CORE to 3)

        fun routine(
            id: String,
            vararg sets: Pair<MuscleGroup, Int>,
        ) = Routine(
            id,
            id,
            sets.map { (group, count) ->
                val name = group.name
                RoutineExercise(
                    name,
                    name,
                    name,
                    LogType.WEIGHT_REPS,
                    false,
                    true,
                    group,
                    targets = Targets(sets = count),
                )
            },
        )
    }
}
