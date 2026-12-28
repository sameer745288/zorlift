package io.github.sameer745288.zorlift.domain.training

import io.github.sameer745288.zorlift.domain.settings.WeightUnit
import io.github.sameer745288.zorlift.domain.training.MilestoneKind.BACK_SQUAT
import io.github.sameer745288.zorlift.domain.training.MilestoneKind.BENCH_PRESS
import io.github.sameer745288.zorlift.domain.training.MilestoneKind.DEADLIFT
import io.github.sameer745288.zorlift.domain.training.MilestoneKind.WEEKS_IN_A_ROW
import io.github.sameer745288.zorlift.domain.training.MilestoneKind.WORKOUTS
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class MilestonesTest {
    private val today = LocalDate.of(2026, 12, 28)

    @Test
    fun `the first ones are ten workouts and six weeks in a row`() {
        val start = milestones()
        assertEquals(emptyList<Milestone>(), start.reached)
        assertEquals(listOf(Milestone(WORKOUTS, 10, 10), Milestone(WEEKS_IN_A_ROW, 6, 6)), start.next)
    }

    @Test
    fun `the tenth workout reaches the first one`() {
        assertEquals(1, milestones(workouts = onOneDay(9)).next(WORKOUTS)?.left)
        val ten = milestones(workouts = onOneDay(10))
        assertEquals(listOf(Milestone(WORKOUTS, 10)), ten.reached)
        assertEquals(Milestone(WORKOUTS, 50, left = 40), ten.next(WORKOUTS))
    }

    @Test
    fun `nothing comes after 500 workouts`() {
        val all = milestones(workouts = onOneDay(500))
        assertEquals(listOf(10, 50, 100, 250, 500), all.reached.map { it.goal })
        assertEquals(null, all.next(WORKOUTS))
    }

    @Test
    fun `a break takes no weeks away`() {
        val sixWeeks = weekly(6, last = today.minusWeeks(4))
        val afterBreak = milestones(workouts = weekly(2, last = today) + sixWeeks)
        assertEquals(listOf(Milestone(WEEKS_IN_A_ROW, 6)), afterBreak.reached)
        assertEquals(Milestone(WEEKS_IN_A_ROW, 12, left = 10), afterBreak.next(WEEKS_IN_A_ROW))
    }

    @Test
    fun `six weeks in a row count once`() {
        val twice = weekly(6, last = today) + weekly(6, last = today.minusWeeks(7))
        assertEquals(listOf(WEEKS_IN_A_ROW, WORKOUTS), milestones(workouts = twice).reached.map { it.kind })
    }

    @Test
    fun `a lift counts what was lifted and not the estimate`() {
        val bench = milestones(exercises = listOf(lift("bench-press", 60.0, 72.5)))
        assertEquals(listOf(Milestone(BENCH_PRESS, 60_000)), bench.reached)
        assertEquals(Milestone(BENCH_PRESS, 80_000, left = 7_500), bench.next(BENCH_PRESS))
    }

    @Test
    fun `a strong start is one milestone`() {
        val deadlift = milestones(exercises = listOf(lift("deadlift", 110.0, 120.0, 100.0)))
        assertEquals(listOf(100_000, 120_000), deadlift.reached.map { it.goal })
        assertEquals(Milestone(DEADLIFT, 140_000, left = 20_000), deadlift.next(DEADLIFT))
    }

    @Test
    fun `an empty bar is on the way to the first one`() {
        val squat = milestones(exercises = listOf(lift("back-squat", 20.0)))
        assertEquals(emptyList<Milestone>(), squat.reached)
        assertEquals(Milestone(BACK_SQUAT, 40_000, left = 20_000), squat.next(BACK_SQUAT))
    }

    @Test
    fun `a set without a rep lifted nothing`() {
        val failed = milestones(exercises = listOf(lift("deadlift", 200.0, reps = 0)))
        assertEquals(milestones(), failed)
    }

    @Test
    fun `other lifts have none`() {
        assertEquals(milestones(), milestones(exercises = listOf(lift("romanian-deadlift", 100.0))))
    }

    @Test
    fun `pounds are round in pounds`() {
        val kilograms = 61.235
        val bench = milestones(exercises = listOf(lift("bench-press", kilograms)), unit = WeightUnit.POUNDS)
        assertEquals(listOf(Milestone(BENCH_PRESS, WeightUnit.POUNDS.grams(10_000))), bench.reached)
        assertEquals(
            Milestone(BENCH_PRESS, WeightUnit.POUNDS.grams(15_000), left = WeightUnit.POUNDS.grams(1_500)),
            bench.next(BENCH_PRESS),
        )
    }

    @Test
    fun `the closest comes first`() {
        val workouts = weekly(6, last = today) + onOneDay(32, today.minusWeeks(5))
        val next = milestones(workouts, listOf(lift("bench-press", 72.5))).next
        assertEquals(
            listOf(
                Milestone(WORKOUTS, 50, left = 12),
                Milestone(BENCH_PRESS, 80_000, left = 7_500),
                Milestone(WEEKS_IN_A_ROW, 12, left = 6),
            ),
            next,
        )
    }

    @Test
    fun `reached ones keep their order`() {
        val workouts = weekly(10, last = today)
        val squat = lift("back-squat", 60.0, 80.0)
        assertEquals(
            listOf(WEEKS_IN_A_ROW to 6, BACK_SQUAT to 60_000, WORKOUTS to 10, BACK_SQUAT to 80_000),
            milestones(workouts, listOf(squat)).reached.map { it.kind to it.goal },
        )
    }

    private fun milestones(
        workouts: List<FinishedWorkout> = emptyList(),
        exercises: List<ExerciseHistory> = emptyList(),
        unit: WeightUnit = WeightUnit.KILOGRAMS,
    ) = milestones(workouts, exercises, unit, today)

    private fun Milestones.next(kind: MilestoneKind) = next.find { it.kind == kind }

    private fun onOneDay(
        count: Int,
        date: LocalDate = today,
    ) = List(count) { workout(date) }

    /** The latest comes first, as in the history. */
    private fun weekly(
        count: Int,
        last: LocalDate,
    ) = List(count) { workout(last.minusWeeks(it.toLong())) }

    private fun workout(date: LocalDate) = FinishedWorkout("w", "Push A", date, minutes = 50, sets = 16)

    /** One workout a week, the last one today. */
    private fun lift(
        id: String,
        vararg kilograms: Double,
        reps: Int = 5,
    ) = ExerciseHistory(
        exerciseId = id,
        name = id,
        logType = LogType.WEIGHT_REPS,
        loadType = LoadType.EXTERNAL,
        workouts =
            kilograms.mapIndexed { index, weight ->
                ExerciseWorkout(
                    workoutId = "$index",
                    date = today.minusWeeks((kilograms.lastIndex - index).toLong()),
                    sets = listOf(RecordedSet(SetType.WORKING, (weight * 1_000).toInt(), reps, bodyweightGrams = null)),
                )
            },
    )
}
