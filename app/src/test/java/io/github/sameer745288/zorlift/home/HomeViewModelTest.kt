package io.github.sameer745288.zorlift.home

import androidx.lifecycle.SavedStateHandle
import io.github.sameer745288.zorlift.body.FakeBodyRepository
import io.github.sameer745288.zorlift.budget.FakeBudgetRepository
import io.github.sameer745288.zorlift.domain.body.BodyEntry
import io.github.sameer745288.zorlift.domain.body.MeasurementKind
import io.github.sameer745288.zorlift.domain.food.DailyTargets
import io.github.sameer745288.zorlift.domain.food.Drink
import io.github.sameer745288.zorlift.domain.food.Eaten
import io.github.sameer745288.zorlift.domain.food.FoodBudget
import io.github.sameer745288.zorlift.domain.food.FoodEntry
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.Nutrition
import io.github.sameer745288.zorlift.domain.planning.Plan
import io.github.sameer745288.zorlift.domain.planning.PlannedRoutine
import io.github.sameer745288.zorlift.domain.training.FinishedWorkout
import io.github.sameer745288.zorlift.domain.training.LastDone
import io.github.sameer745288.zorlift.domain.training.LiveWorkout
import io.github.sameer745288.zorlift.domain.training.LoggedSet
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.RoutineRepository
import io.github.sameer745288.zorlift.domain.training.RoutineSummary
import io.github.sameer745288.zorlift.domain.training.WorkoutRepository
import io.github.sameer745288.zorlift.equipment.FakeEquipmentRepository
import io.github.sameer745288.zorlift.history.FakeHistoryRepository
import io.github.sameer745288.zorlift.history.weekly
import io.github.sameer745288.zorlift.nutrition.FakeFoodDiaryRepository
import io.github.sameer745288.zorlift.nutrition.FakeTargetRepository
import io.github.sameer745288.zorlift.nutrition.FakeWaterRepository
import io.github.sameer745288.zorlift.nutrition.Roti
import io.github.sameer745288.zorlift.nutrition.eaten
import io.github.sameer745288.zorlift.planner.FakePlanRepository
import io.github.sameer745288.zorlift.profile.FakeSettingsRepository
import io.github.sameer745288.zorlift.workout.StartWorkout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    /** A Sunday, the last day of its week. */
    private val today = LocalDate.of(2026, 12, 27)
    private val clock =
        Clock.fixed(today.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault())
    private val push = RoutineSummary("push", "Push A", exercises = 5, sets = 16, lastDone = null)
    private val open = LiveWorkout("w", "push", "Push A", Instant.EPOCH, Instant.EPOCH, null, null, emptyList())

    private val settings = FakeSettingsRepository()
    private val history = FakeHistoryRepository()
    private val body = FakeBodyRepository()
    private val equipment = FakeEquipmentRepository()
    private val plans = FakePlanRepository()
    private val diary = FakeFoodDiaryRepository()
    private val targets = FakeTargetRepository(today)
    private val budgets = FakeBudgetRepository(today)
    private val water = FakeWaterRepository()
    private val events = mutableListOf<HomeEvent>()

    private val routines =
        object : RoutineRepository {
            override val all = MutableStateFlow(emptyList<RoutineSummary>())

            override val withExercises get() = error("Not used here")

            override suspend fun byId(id: String) = error("Not used here")

            override suspend fun save(routine: Routine) = error("Not used here")

            override suspend fun remove(id: String) = error("Not used here")

            override suspend fun reorder(ids: List<String>) = error("Not used here")
        }

    private val workouts =
        object : WorkoutRepository {
            var canStart = true
            var starts = 0

            override val live = MutableStateFlow<LiveWorkout?>(null)

            override suspend fun startWith(
                exerciseId: String,
                name: String,
            ) = error("Not used here")

            override suspend fun add(exerciseId: String) = error("Not used here")

            override suspend fun stop(id: String) = error("Not used here")

            override suspend fun goOn(id: String) = error("Not used here")

            override suspend fun start(routineId: String): Boolean {
                starts++
                if (canStart) live.value = open
                return canStart
            }

            override suspend fun log(
                exerciseId: String,
                position: Int,
                set: LoggedSet,
                restSeconds: Int?,
            ) = error("Not used here")

            override suspend fun changeRestEnd(end: Instant?) = error("Not used here")

            override suspend fun swap(
                exerciseId: String,
                newExerciseId: String,
                inRoutine: Boolean,
            ) = error("Not used here")

            override suspend fun lastTime(exerciseId: String) = error("Not used here")

            override suspend fun summary() = error("Not used here")

            override suspend fun finish() = error("Not used here")
        }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the first day lasts until a workout is saved`() =
        runTest(dispatcher) {
            val viewModel = open()
            assertTrue(viewModel.home().isFirstDay)
            assertEquals(Now.MakeRoutine, viewModel.home().now)
            assertNull(viewModel.home().weight)

            settings.changeName("Asha")
            routines.all.value = listOf(push)
            history.workouts.value = listOf(workout(today))
            runCurrent()
            assertEquals("Asha", viewModel.home().name)
            assertEquals(Now.Start(push), viewModel.home().now)
            assertEquals(false, viewModel.home().isFirstDay)
        }

    @Test
    fun `the week runs from Monday to Sunday`() =
        runTest(dispatcher) {
            val monday = LocalDate.of(2026, 12, 21)
            history.workouts.value =
                listOf(workout(today), workout(monday), workout(monday), workout(monday.minusDays(1)))
            val home = open().home()
            assertEquals(3, home.workoutsThisWeek)
            assertEquals(monday, home.week.first().date)
            assertEquals(listOf(monday, today), home.week.filter { it.isDone }.map { it.date })
        }

    @Test
    fun `offers the routine after the last one`() =
        runTest(dispatcher) {
            val pull = push.copy(id = "pull", name = "Pull A")
            routines.all.value = listOf(push.copy(lastDone = LastDone(Instant.EPOCH, LocalDate.EPOCH)), pull)
            assertEquals(Now.Start(pull), open().home().now)
        }

    @Test
    fun `a plan says what today is for`() =
        runTest(dispatcher) {
            val pull = push.copy(id = "pull", name = "Pull A")
            routines.all.value = listOf(push, pull)
            val sunday = PlannedRoutine("pull", "Pull A")
            val plan = Plan("plan", "Weekly plan", today, weeks = null, days = mapOf(DayOfWeek.SUNDAY to sunday))
            plans.plan = plan
            val viewModel = open()
            assertEquals(Now.Start(pull, plannedFor = today), viewModel.home().now)

            history.workouts.value = listOf(workout(today).copy(routineId = "pull"))
            runCurrent()
            val done = viewModel.home().now as Now.Rest
            assertTrue(done.isDoneForToday)
            assertEquals(today.plusWeeks(1), done.next?.date)

            history.workouts.value = listOf(workout(today.minusWeeks(2)))
            plans.plan = plan.copy(days = mapOf(DayOfWeek.TUESDAY to sunday))
            runCurrent()
            val rest = viewModel.home().now as Now.Rest
            assertFalse(rest.isDoneForToday)
            assertEquals(today.plusDays(2), rest.next?.date)
        }

    @Test
    fun `the very first workout does not wait for its day`() =
        runTest(dispatcher) {
            routines.all.value = listOf(push)
            assertFalse(open().home().hasPlan)
            val days = mapOf(DayOfWeek.TUESDAY to PlannedRoutine("push", "Push A"))
            plans.plan = Plan("plan", "Weekly plan", today, weeks = null, days = days)
            val home = open().home()
            assertTrue(home.hasPlan)
            assertEquals(Now.Start(push, plannedFor = today.plusDays(2)), home.now)
        }

    @Test
    fun `follows the weight, not the other measurements`() =
        runTest(dispatcher) {
            body.save(BodyEntry(MeasurementKind.WAIST, 810, today))
            body.save(BodyEntry(MeasurementKind.WEIGHT, 71_400, today))
            assertEquals(71_400, open().home().weight?.grams)
        }

    @Test
    fun `asks for the equipment once`() =
        runTest(dispatcher) {
            assertFalse(open().home().knowsEquipment)
            equipment.change(emptySet())
            assertTrue(open().home().knowsEquipment)
        }

    @Test
    fun `asks for a budget and a first meal until they are there`() =
        runTest(dispatcher) {
            val viewModel = open()
            assertTrue(viewModel.home().asksForBudget)
            assertTrue(viewModel.home().asksForMeal)
            budgets.change(FoodBudget(rupeesAMonth = null))
            runCurrent()
            assertTrue("Only the diet is known", viewModel.home().asksForBudget)

            budgets.change(FoodBudget(rupeesAMonth = 3_600))
            diary.save(listOf(eaten("e", today.minusDays(9).atTime(9, 0), Meal.BREAKFAST, Roti, grams = 80)))
            runCurrent()
            assertFalse(viewModel.home().asksForBudget)
            assertFalse(viewModel.home().asksForMeal)
        }

    @Test
    fun `shows the latest record`() =
        runTest(dispatcher) {
            assertNull(open().home().latestRecord)
            history.exercises.value =
                listOf(weekly("Squat", today.minusDays(1), 80, 90), weekly("Bench press", today, 60, 65))
            assertEquals("Bench press", open().home().latestRecord?.name)
        }

    @Test
    fun `starts a workout once, and says when it could not`() =
        runTest(dispatcher) {
            val viewModel = open()
            workouts.canStart = false
            viewModel.start("push")
            runCurrent()
            assertTrue(viewModel.home().startFailed)
            assertEquals(emptyList<HomeEvent>(), events)

            workouts.canStart = true
            viewModel.start("push")
            viewModel.start("push")
            runCurrent()
            assertEquals(2, workouts.starts)
            assertEquals(false, viewModel.home().startFailed)
            assertEquals(listOf(HomeEvent.Started), events)
        }

    @Test
    fun `asks about an open workout when the app opens, and never starts a second one`() =
        runTest(dispatcher) {
            workouts.live.value = open
            val saved = SavedStateHandle()
            val viewModel = open(saved)
            assertEquals(Now.Continue("Push A", loggedSets = 0), viewModel.home().now)
            assertEquals(listOf(HomeEvent.AskAboutOpen(wasClosed = true)), events)

            viewModel.start("push")
            runCurrent()
            assertEquals(0, workouts.starts)
            assertEquals(HomeEvent.AskAboutOpen(wasClosed = false), events.last())

            events.clear()
            open(saved)
            assertEquals(emptyList<HomeEvent>(), events)
        }

    @Test
    fun `glasses of water add up, and those of one moment go back together`() =
        runTest(dispatcher) {
            val yesterday = Drink("old", today.minusDays(1), clock.instant().minusSeconds(86_400), millilitres = 1_000)
            water.drinks.value = listOf(yesterday)
            val viewModel = open()
            assertFalse(viewModel.eating().hasStarted)

            viewModel.drink()
            runCurrent()
            viewModel.forgetWater()
            repeat(2) { viewModel.drink() }
            runCurrent()
            assertEquals(750 to 500, viewModel.eating().run { waterMillilitres to justDrunkMillilitres })
            assertTrue(viewModel.eating().hasStarted)

            viewModel.undoWater()
            runCurrent()
            assertEquals(250 to 0, viewModel.eating().run { waterMillilitres to justDrunkMillilitres })
            assertTrue(yesterday in water.drinks.value)
        }

    @Test
    fun `a glass that was removed on its own page is not taken back again`() =
        runTest(dispatcher) {
            val viewModel = open()
            repeat(2) { viewModel.drink() }
            runCurrent()
            water.delete(
                water.drinks.value
                    .first()
                    .id,
            )
            runCurrent()
            assertEquals(250 to 250, viewModel.eating().run { waterMillilitres to justDrunkMillilitres })
            viewModel.undoWater()
            runCurrent()
            assertEquals(0 to false, viewModel.eating().run { waterMillilitres to waterFailed })
        }

    @Test
    fun `water that was not saved is not counted`() =
        runTest(dispatcher) {
            val viewModel = open()
            water.canSave = false
            viewModel.drink()
            runCurrent()
            assertEquals(0 to true, viewModel.eating().run { waterMillilitres to waterFailed })
            water.canSave = true
            viewModel.drink()
            runCurrent()
            water.canSave = false
            viewModel.undoWater()
            runCurrent()
            assertEquals("Still there, and can still be taken back", 250, viewModel.eating().justDrunkMillilitres)
            assertTrue(viewModel.eating().waterFailed)
        }

    @Test
    fun `shows what was eaten today next to the targets`() =
        runTest(dispatcher) {
            val lunch =
                FoodEntry(
                    id = "lunch",
                    date = today,
                    eatenAt = clock.instant(),
                    meal = Meal.LUNCH,
                    name = "Rice",
                    eaten = Eaten.OfFood(variantId = null, grams = 200),
                    nutrition = Nutrition(kcalTenths = 2_600, proteinMilligrams = 5_380),
                )
            diary.save(listOf(lunch, lunch.copy(id = "old", date = today.minusDays(1))))
            targets.change(DailyTargets(kcal = 2_000, waterMillilitres = 3_000))
            val eating = open().eating()
            assertEquals(2_600, eating.total.nutrition.kcalTenths)
            assertEquals(DailyTargets(kcal = 2_000, waterMillilitres = 3_000), eating.targets)
        }

    private fun HomeViewModel.eating() = checkNotNull(home().eating)

    private fun workout(date: LocalDate) = FinishedWorkout("w", "Push A", date, minutes = 50, sets = 16)

    private fun TestScope.open(saved: SavedStateHandle = SavedStateHandle()): HomeViewModel {
        val viewModel =
            HomeViewModel(
                settings,
                routines,
                workouts,
                history,
                body,
                equipment,
                plans,
                diary,
                targets,
                budgets,
                water,
                StartWorkout(workouts),
                clock,
                dispatcher,
                saved,
            )
        backgroundScope.launch { viewModel.state.collect {} }
        backgroundScope.launch { viewModel.events.toList(events) }
        runCurrent()
        return viewModel
    }

    private fun HomeViewModel.home() = checkNotNull(state.value)
}
