package io.github.sameer745288.zorlift.domain.training

import io.github.sameer745288.zorlift.domain.settings.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class LiftNewsTest {
    private val today = LocalDate.of(2026, 12, 28)

    @Test
    fun `the example from the design`() {
        val bench = lift("Bench press", 30 to set(66.5, 8), 16 to set(70.0, 8), 2 to set(72.5, 8))
        val squat = lift("Back squat", 30 to set(90.0, 5), 9 to set(90.0, 5), 5 to set(90.0, 5), 1 to set(90.0, 4))
        assertEquals(
            LiftNews.StandingOut(
                ClimbingLift("Bench press", Measure.ONE_REP_MAX, LoadType.EXTERNAL, before = 84_233, now = 91_833),
                PausedLift("Back squat", Measure.ONE_REP_MAX, level = 90_000, workouts = 4),
            ),
            listOf(bench, squat).liftNews(today),
        )
        assertEquals(9, (listOf(bench).liftNews(today) as LiftNews.StandingOut).climbing?.percent)
    }

    @Test
    fun `without a workout about four weeks ago it is too early`() {
        assertEquals(LiftNews.TooEarly, emptyList<ExerciseHistory>().liftNews(today))
        val new = lift("Bench press", 27 to set(60.0, 8), 2 to set(70.0, 8))
        assertEquals(LiftNews.TooEarly, listOf(new).liftNews(today))
        val old = lift("Bench press", 43 to set(60.0, 8), 2 to set(70.0, 8))
        assertEquals(LiftNews.TooEarly, listOf(old).liftNews(today))
        val stopped = lift("Bench press", 28 to set(60.0, 8), 14 to set(70.0, 8))
        assertEquals("Not done lately", LiftNews.TooEarly, listOf(stopped).liftNews(today))
    }

    @Test
    fun `less than 2 percent is steady`() {
        val slow = lift("Deadlift", 42 to set(100.0, 1), 13 to set(101.9, 1))
        assertEquals(LiftNews.Steady, listOf(slow).liftNews(today))
        val climbing = lift("Deadlift", 42 to set(100.0, 1), 13 to set(102.0, 1))
        assertEquals("Deadlift", standingOut(climbing).climbing?.name)
        val less = lift("Deadlift", 42 to set(100.0, 1), 13 to set(90.0, 1))
        assertEquals("Going down is not pointed out", LiftNews.Steady, listOf(less).liftNews(today))
    }

    @Test
    fun `the lift that rose most is named, and it is not paused at the same time`() {
        val bench = lift("Bench press", 35 to set(60.0, 8), 9 to set(70.0, 8), 5 to set(70.0, 8), 1 to set(70.0, 8))
        val row = lift("Barbell row", 35 to set(60.0, 8), 1 to set(62.5, 8))
        val news = standingOut(row, bench)
        assertEquals("Bench press", news.climbing?.name)
        assertNull(news.paused)
    }

    @Test
    fun `a pause needs three workouts without a better set`() {
        val twice = lift("Back squat", 5 to set(90.0, 5), 1 to set(90.0, 5))
        assertEquals(LiftNews.TooEarly, listOf(twice).liftNews(today))
        val moreReps = lift("Back squat", 9 to set(90.0, 5), 5 to set(90.0, 6), 1 to set(90.0, 7))
        assertEquals("More reps is progress", LiftNews.TooEarly, listOf(moreReps).liftNews(today))
        val changed = lift("Back squat", 9 to set(90.0, 5), 5 to set(85.0, 8), 1 to set(90.0, 5))
        assertEquals(LiftNews.TooEarly, listOf(changed).liftNews(today))
        val since =
            lift("Back squat", 13 to set(90.0, 4), 9 to set(90.0, 5), 5 to set(90.0, 5), 1 to set(90.0, 5))
        assertEquals("Counts from the last step", 3, standingOut(since).paused?.workouts)
    }

    @Test
    fun `a break is not pointed out`() {
        val squat = lift("Back squat", 22 to set(90.0, 5), 18 to set(90.0, 5), 14 to set(90.0, 5))
        assertEquals(LiftNews.TooEarly, listOf(squat).liftNews(today))
    }

    @Test
    fun `exercises without a weight go by reps or time`() {
        val pushUp = lift("Push-up", 30 to reps(12), 1 to reps(15), log = LogType.REPS, load = LoadType.NONE)
        val plank =
            lift("Plank", 9 to hold(60), 5 to hold(60), 1 to hold(60), log = LogType.TIME, load = LoadType.NONE)
        assertEquals(
            LiftNews.StandingOut(
                ClimbingLift("Push-up", Measure.REPS, LoadType.NONE, before = 12, now = 15),
                PausedLift("Plank", Measure.TIME, level = 60, workouts = 3),
            ),
            listOf(pushUp, plank).liftNews(today),
        )
    }

    @Test
    fun `more with less weight is no climb`() {
        val carry =
            lift("Farmer carry", 30 to hold(30, 40.0), 1 to hold(45, 20.0), log = LogType.TIME)
        assertEquals(LiftNews.TooEarly, listOf(carry).liftNews(today))
        val pullUp = lift("Pull-up", 30 to set(20.0, 8), 1 to set(10.0, 8), load = LoadType.ASSISTED)
        assertEquals("Less help is harder, so this counts", LiftNews.Steady, listOf(pullUp).liftNews(today))
    }

    @Test
    fun `a pull-up with the same weight added is not called paused`() {
        val pullUp =
            lift("Pull-up", 9 to set(0.0, 8), 5 to set(0.0, 8), 1 to set(0.0, 8), load = LoadType.BODYWEIGHT_PLUS)
        assertEquals(LiftNews.TooEarly, listOf(pullUp).liftNews(today))
    }

    @Test
    fun `about 5 percent lighter, on a round weight`() {
        val kilograms = WeightUnit.KILOGRAMS
        assertEquals(85_000, kilograms.lighterForMoreReps(90_000))
        assertEquals(95_000, kilograms.lighterForMoreReps(100_000))
        assertEquals("Rounds back up, so one step down", 22_500, kilograms.lighterForMoreReps(25_000))
        assertNull("2.5 kg is a lot here", kilograms.lighterForMoreReps(20_000))
        assertNull(kilograms.lighterForMoreReps(2_500))
        val pounds = WeightUnit.POUNDS
        assertEquals(pounds.grams(190_00), pounds.lighterForMoreReps(pounds.grams(200_00)))
    }

    private fun standingOut(vararg lifts: ExerciseHistory) = lifts.toList().liftNews(today) as LiftNews.StandingOut

    /** Each set is the only one of a workout that many days ago. */
    private fun lift(
        name: String,
        vararg sets: Pair<Int, RecordedSet>,
        log: LogType = LogType.WEIGHT_REPS,
        load: LoadType = LoadType.EXTERNAL,
    ) = ExerciseHistory(
        name,
        name,
        log,
        load,
        sets.map { (daysAgo, set) ->
            ExerciseWorkout("$name $daysAgo", today.minusDays(daysAgo.toLong()), listOf(set))
        },
    )

    private fun set(
        kilograms: Double,
        reps: Int,
    ) = RecordedSet(SetType.WORKING, (kilograms * 1_000).toInt(), reps, bodyweightGrams = null)

    private fun reps(count: Int) = RecordedSet(SetType.WORKING, weightGrams = null, count, bodyweightGrams = null)

    private fun hold(
        seconds: Int,
        kilograms: Double? = null,
    ) = RecordedSet(
        SetType.WORKING,
        kilograms?.let { (it * 1_000).toInt() },
        reps = null,
        bodyweightGrams = null,
        seconds = seconds,
    )
}
