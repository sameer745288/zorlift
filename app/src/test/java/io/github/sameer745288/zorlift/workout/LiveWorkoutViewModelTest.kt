package io.github.sameer745288.zorlift.workout

import androidx.lifecycle.SavedStateHandle
import io.github.sameer745288.zorlift.domain.settings.LookAndFeel
import io.github.sameer745288.zorlift.domain.training.Exercise
import io.github.sameer745288.zorlift.domain.training.ExerciseRepository
import io.github.sameer745288.zorlift.domain.training.LiveExercise
import io.github.sameer745288.zorlift.domain.training.LiveWorkout
import io.github.sameer745288.zorlift.domain.training.LogResult
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.LoggedSet
import io.github.sameer745288.zorlift.domain.training.SetType
import io.github.sameer745288.zorlift.domain.training.WorkoutRepository
import io.github.sameer745288.zorlift.profile.FakeSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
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
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class LiveWorkoutViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val scope = TestScope(dispatcher)
    private val clock =
        object : Clock() {
            override fun instant(): Instant = Instant.ofEpochMilli(1_000_000 + dispatcher.scheduler.currentTime)

            override fun getZone(): ZoneId = ZoneOffset.UTC

            override fun withZone(zone: ZoneId) = this
        }
    private val lastTime = listOf(8, 8, 7, 6).map { LoggedSet(SetType.WORKING, 72_500, it) }
    private val repository = FakeRepository()
    private val exercises =
        object : ExerciseRepository {
            override val all = flowOf(emptyList<Exercise>())

            override fun byId(id: String) = flowOf(null)
        }
    private val saved = SavedStateHandle()
    private val seen = mutableListOf<LiveWorkoutEvent>()

    private val settings = FakeSettingsRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `one tap repeats last time, then rests, then offers the next set`() =
        test {
            assertEquals(72_500, logging().draft.weightGrams)
            assertEquals(8, logging().draft.reps)

            logSet()
            pass(0)
            val rest = state.value as LiveWorkoutState.Resting
            assertEquals(150, rest.secondsLeft)
            assertEquals(2, rest.nextSet)
            assertEquals(listOf(LiveWorkoutEvent.SetLogged), seen)

            pass(149_000)
            assertEquals(1, (state.value as LiveWorkoutState.Resting).secondsLeft)
            pass(1_000)
            assertEquals(2, logging().setNumber)
            assertEquals(LiveWorkoutEvent.RestOver, seen.last())
        }

    @Test
    fun `the rest before another exercise keeps its own length`() =
        test {
            repository.edit { list ->
                listOf(
                    list.single().copy(plannedSets = 1),
                    list.single().copy(id = "press", plannedExerciseId = "press", restSeconds = 90),
                )
            }
            pass(0)
            logSet()
            pass(1_000)
            val rest = state.value as LiveWorkoutState.Resting
            assertEquals(listOf(149, 150), listOf(rest.secondsLeft, rest.totalSeconds))
        }

    @Test
    fun `a double tap on Log set logs one set and keeps the rest`() =
        test {
            logSet()
            pass(150)
            logSet()
            skipRest()
            changeRest(-15)
            pass(0)
            assertEquals(1, repository.sets.size)
            assertEquals(150, (state.value as LiveWorkoutState.Resting).secondsLeft)
        }

    @Test
    fun `a double tap on Skip rest does not log a set`() =
        test {
            logSet()
            pass(1_000)
            skipRest()
            pass(150)
            assertEquals(2, logging().setNumber)
            logSet()
            pass(0)
            assertEquals(1, repository.sets.size)

            pass(1_000)
            logSet()
            pass(0)
            assertEquals(2, repository.sets.size)
        }

    @Test
    fun `reaching for Skip rest as the rest ends does not log a set`() =
        test {
            logSet()
            pass(150_100)
            logSet()
            pass(0)
            assertEquals(1, repository.sets.size)
        }

    @Test
    fun `15 seconds more and less change the end of the rest`() =
        test {
            logSet()
            pass(1_000)
            changeRest(15)
            pass(0)
            assertEquals(164, (state.value as LiveWorkoutState.Resting).secondsLeft)
            changeRest(-15)
            pass(0)
            assertEquals(149, (state.value as LiveWorkoutState.Resting).secondsLeft)
        }

    @Test
    fun `taking away the last seconds does not let the next tap log a set`() =
        test {
            logSet()
            pass(140_000)
            changeRest(-15)
            pass(150)
            assertEquals(2, logging().setNumber)
            logSet()
            pass(0)
            assertEquals(1, repository.sets.size)
        }

    @Test
    fun `an unknown weight has to be set before the first set`() =
        test {
            changeWeight(0)
            pass(0)
            assertEquals(false, logging().canLog)
            logSet()
            pass(0)
            assertEquals(emptyList<LoggedSet>(), repository.sets)

            changeWeight(12_500)
            pass(0)
            assertEquals(true, logging().canLog)
        }

    @Test
    fun `changed numbers are logged, and carry over to the next set only`() =
        test {
            changeWeight(75_000)
            pass(0)
            changeReps(6)
            pass(0)
            changeRepsLeft(1)
            pass(0)
            logSet()
            pass(151_000)
            assertEquals(LoggedSet(SetType.WORKING, 75_000, 6, repsLeft = 1), repository.sets.single())
            assertEquals(75_000, logging().draft.weightGrams)
            assertEquals("Must be asked again for each set", null, logging().draft.repsLeft)
        }

    @Test
    fun `a set that was not saved stays on screen and says so`() =
        test {
            changeReps(5)
            pass(0)
            repository.isFull = true
            logSet()
            pass(1_000)
            assertTrue(logging().saveFailed)
            assertEquals(5, logging().draft.reps)
            assertEquals(emptyList<LiveWorkoutEvent>(), seen)

            repository.isFull = false
            logSet()
            pass(1_000)
            assertEquals(5, repository.sets.single().reps)
        }

    @Test
    fun `a warm-up does not count as one of the planned sets`() =
        test {
            nextSetType()
            pass(0)
            logSet()
            pass(151_000)
            assertEquals(1, logging().setNumber)
            assertEquals(SetType.WORKING, logging().draft.type)
            assertEquals(listOf(null, 1, 2, 3, 4), logging().rows.map { it.number })
        }

    @Test
    fun `a push-up is logged without a weight`() =
        test {
            repository.change { it.copy(logType = LogType.REPS, usesWeight = false, needsWeight = false) }
            pass(0)
            assertEquals(true, logging().canLog)
            logSet()
            pass(0)
            assertEquals(LoggedSet(SetType.WORKING, weightGrams = null, reps = 8), repository.sets.single())
            assertEquals(null, (state.value as LiveWorkoutState.Resting).nextWeightGrams)
        }

    @Test
    fun `the timer counts up past the goal, and its time can be corrected before it is logged`() =
        test {
            plank()
            startTimer()
            pass(59_000)
            assertEquals(59, holding().seconds)
            assertEquals(emptyList<LiveWorkoutEvent>(), seen)
            pass(5_000)
            assertEquals(64, holding().seconds)
            assertEquals(listOf(LiveWorkoutEvent.GoalReached), seen)

            stopTimer()
            pass(0)
            assertEquals(64, logging().draft.seconds)
            assertEquals("Stop does not log", emptyList<LoggedSet>(), repository.sets)
            changeSeconds(61)
            pass(1_000)
            logSet()
            pass(0)
            assertEquals(LoggedSet(SetType.WORKING, null, reps = null, seconds = 61), repository.sets.single())

            pass(151_000)
            assertEquals("The next set starts with the goal", 60, logging().draft.seconds)
        }

    @Test
    fun `a double tap on Stop neither logs nor loses the time`() =
        test {
            plank()
            startTimer()
            pass(100)
            stopTimer()
            pass(39_900)
            assertEquals("Too soon after Start", 40, holding().seconds)
            stopTimer()
            pass(150)
            logSet()
            discardTime()
            pass(0)
            assertEquals(40, logging().draft.timedSeconds)
            assertEquals(emptyList<LoggedSet>(), repository.sets)

            pass(1_000)
            discardTime()
            pass(0)
            assertEquals(60, logging().draft.seconds)
        }

    @Test
    fun `the timer goes on when Android closes the app`() =
        test {
            plank()
            startTimer()
            pass(20_000)
            val reopened = LiveWorkoutViewModel(repository, exercises, settings, clock, saved)
            scope.backgroundScope.launch { reopened.state.collect {} }
            pass(10_000)
            assertEquals(30, (reopened.state.value as LiveWorkoutState.Holding).seconds)
        }

    @Test
    fun `the end of a rest is silent when the user wants that`() =
        test {
            settings.changeLookAndFeel(LookAndFeel(vibratesAfterRest = false))
            logSet()
            pass(150_000)
            assertEquals(2, logging().setNumber)
            assertEquals(listOf(LiveWorkoutEvent.SetLogged), seen)
        }

    @Test
    fun `a time can be logged without the timer`() =
        test {
            plank()
            changeSeconds(45)
            pass(0)
            logSet()
            pass(0)
            assertEquals(45, repository.sets.single().seconds)
        }

    @Test
    fun `a superset goes back and forth, and rests after the second exercise`() =
        test {
            superset()
            assertEquals(
                "raise",
                logging()
                    .superset
                    ?.exercises
                    ?.single { it.isShown }
                    ?.id,
            )
            assertEquals("pushdown", logging().superset?.next)
            logSet()
            pass(150)
            assertEquals("No rest", "pushdown", logging().draft.exerciseId)
            assertEquals(75, logging().superset?.restSeconds)
            logSet()
            pass(0)
            assertEquals("A double tap logs one set", 1, repository.sets.size)

            pass(1_000)
            logSet()
            pass(0)
            assertEquals(75, (state.value as LiveWorkoutState.Resting).totalSeconds)
            pass(75_000)
            assertEquals("raise", logging().draft.exerciseId)
            assertEquals(2, logging().setNumber)
        }

    @Test
    fun `the user can start with the second exercise of a superset`() =
        test {
            superset()
            choose("pushdown")
            pass(0)
            assertEquals("pushdown", logging().draft.exerciseId)
            logSet()
            pass(1_000)
            assertEquals("The choice is for one set", "raise", logging().draft.exerciseId)
        }

    @Test
    fun `a double tap on Swap exercise does not log a set`() =
        test {
            pass(1_000)
            repository.change { it.copy(id = "fly", exerciseId = "fly") }
            pass(150)
            logSet()
            pass(0)
            assertEquals(emptyList<LoggedSet>(), repository.sets)
            pass(1_000)
            logSet()
            pass(0)
            assertEquals(1, repository.sets.size)
        }

    @Test
    fun `after the last set there is no rest, only the end`() =
        test {
            repeat(3) {
                logSet()
                pass(151_000)
            }
            logSet()
            pass(1_000)
            assertTrue(state.value is LiveWorkoutState.AllDone)
            finish()
            pass(0)
            assertEquals(LiveWorkoutEvent.Finished, seen.last())
            assertTrue("It is saved from the summary", state.value is LiveWorkoutState.AllDone)
        }

    @Test
    fun `without a planned number of sets only the next one follows`() =
        test {
            repository.change { it.copy(plannedSets = null, logged = lastTime.take(2)) }
            pass(0)
            assertNull(logging().plannedSets)
            assertEquals(listOf(1, 2, 3), logging().rows.map { it.number })
            assertEquals(7, logging().last?.reps)

            logSet()
            pass(0)
            val rest = state.value as LiveWorkoutState.Resting
            assertEquals(4, rest.nextSet)
            assertNull(rest.plannedSets)
        }

    @Test
    fun `without a routine the user says when an exercise is done, and can go back to it`() =
        test {
            quick()
            repository.change { it.copy(logged = lastTime.take(2)) }
            pass(0)
            assertTrue(logging().canStop)

            repository.isFull = true
            stopExercise()
            pass(DOUBLE_TAP_MS)
            assertTrue(logging().changeFailed)
            repository.isFull = false
            stopExercise()
            pass(0)
            val next = state.value as LiveWorkoutState.WhatsNext
            assertEquals(2, next.sets)
            assertEquals(listOf(DoneExercise("bench", "Bench press", 2, lastTime.first())), next.done)

            finish()
            addExercise()
            pass(DOUBLE_TAP_MS)
            assertEquals("A double tap does nothing", emptyList<LiveWorkoutEvent>(), seen)
            addExercise()
            goOn("bench")
            pass(0)
            assertEquals(listOf(LiveWorkoutEvent.AddExercise), seen)
            assertEquals(3, logging().setNumber)
        }

    @Test
    fun `leaving a workout without a routine before the first set keeps nothing`() =
        test {
            assertFalse("A routine stays open", logging().leavesNothing)
            quick()
            assertTrue(logging().leavesNothing)
            assertFalse(logging().canStop)

            repository.isFull = true
            leaveNothing()
            pass(0)
            assertEquals(listOf(LiveWorkoutEvent.Left), seen)
            repository.isFull = false
            leaveNothing()
            pass(0)
            assertEquals(LiveWorkoutState.NoWorkout, state.value)
        }

    private fun test(block: suspend LiveWorkoutViewModel.() -> Unit) =
        scope.runTest {
            val viewModel = LiveWorkoutViewModel(repository, exercises, settings, clock, saved)
            backgroundScope.launch { viewModel.state.collect {} }
            backgroundScope.launch { viewModel.events.collect(seen::add) }
            runCurrent()
            viewModel.block()
        }

    private fun pass(millis: Long) {
        scope.advanceTimeBy(millis)
        scope.runCurrent()
    }

    private fun superset() {
        repository.edit { list ->
            val exercise = list.single().copy(plannedSets = 2, supersetGroup = 1, restSeconds = 75)
            listOf("raise", "pushdown").map { exercise.copy(id = it, name = it, plannedExerciseId = it) }
        }
        pass(1_000)
    }

    private fun quick() {
        repository.live.value = repository.live.value?.copy(routineId = null, routineName = "Quick workout")
        repository.change { it.copy(plannedSets = null) }
        pass(0)
    }

    private fun plank() {
        repository.change {
            it.copy(
                logType = LogType.TIME,
                usesWeight = false,
                needsWeight = false,
                repsMax = null,
                secondsTarget = 60,
                lastTime = emptyList(),
            )
        }
        pass(0)
    }

    private fun LiveWorkoutViewModel.holding() = state.value as LiveWorkoutState.Holding

    private fun LiveWorkoutViewModel.logging() = state.value as LiveWorkoutState.Logging

    private inner class FakeRepository : WorkoutRepository {
        var isFull = false
        val sets get() =
            live.value
                ?.exercises
                ?.flatMap { it.logged }
                .orEmpty()

        override val live =
            MutableStateFlow<LiveWorkout?>(
                LiveWorkout(
                    id = "workout",
                    routineId = "push-a",
                    routineName = "Push A",
                    startedAt = Instant.EPOCH,
                    changedAt = Instant.EPOCH,
                    restEndsAt = null,
                    lastLoggedId = null,
                    exercises =
                        listOf(
                            LiveExercise(
                                id = "bench",
                                exerciseId = "bench-press",
                                name = "Bench press",
                                logType = LogType.WEIGHT_REPS,
                                usesBarbell = true,
                                usesWeight = true,
                                perHand = false,
                                needsWeight = true,
                                plannedSets = 4,
                                repsMax = 8,
                                secondsTarget = null,
                                restSeconds = 150,
                                startWeightGrams = null,
                                supersetGroup = null,
                                logged = emptyList(),
                                lastTime = lastTime,
                            ),
                        ),
                ),
            )

        fun change(edit: (LiveExercise) -> LiveExercise) = edit { it.map(edit) }

        fun edit(change: (List<LiveExercise>) -> List<LiveExercise>) {
            live.value = live.value?.let { it.copy(exercises = change(it.exercises)) }
        }

        override suspend fun startWith(
            exerciseId: String,
            name: String,
        ) = error("Not used here")

        override suspend fun add(exerciseId: String) = error("Not used here")

        override suspend fun stop(id: String): Boolean {
            if (!isFull) change { if (it.id == id) it.copy(plannedSets = it.workingSets) else it }
            return !isFull
        }

        override suspend fun goOn(id: String): Boolean {
            if (!isFull) change { if (it.id == id) it.copy(plannedSets = null) else it }
            return !isFull
        }

        override suspend fun start(routineId: String) = true

        override suspend fun log(
            exerciseId: String,
            position: Int,
            set: LoggedSet,
            restSeconds: Int?,
        ): LogResult {
            if (isFull) return LogResult.NotSaved
            val workout = checkNotNull(live.value)
            val exercise = workout.exercises.single { it.id == exerciseId }
            if (position != exercise.logged.size) return LogResult.AlreadyLogged
            live.value =
                workout.copy(
                    restEndsAt = restSeconds?.let { clock.instant().plusSeconds(it.toLong()) },
                    lastLoggedId = exerciseId,
                    exercises =
                        workout.exercises.map { if (it.id == exerciseId) it.copy(logged = it.logged + set) else it },
                )
            return LogResult.Logged
        }

        override suspend fun swap(
            exerciseId: String,
            newExerciseId: String,
            inRoutine: Boolean,
        ) = error("Not used here")

        override suspend fun lastTime(exerciseId: String) = emptyList<LoggedSet>()

        override suspend fun changeRestEnd(end: Instant?) {
            live.value = live.value?.copy(restEndsAt = end)
        }

        override suspend fun summary() = null

        override suspend fun finish(): Boolean {
            check(sets.isEmpty()) { "Not from this screen" }
            if (!isFull) live.value = null
            return !isFull
        }
    }
}
