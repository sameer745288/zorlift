package io.github.sameer745288.zorlift.domain.training

import io.github.sameer745288.zorlift.domain.settings.WeightUnit
import java.time.LocalDate

enum class MilestoneKind { WORKOUTS, WEEKS_IN_A_ROW, BENCH_PRESS, BACK_SQUAT, DEADLIFT }

data class Milestone(
    val kind: MilestoneKind,
    /** Workouts, weeks or grams. */
    val goal: Int,
    /** 0 once it is reached. */
    val left: Int = 0,
)

data class Milestones(
    /** The oldest comes first. */
    val reached: List<Milestone>,
    /** At most one of each kind, the closest first. */
    val next: List<Milestone>,
)

private val WorkoutGoals = listOf(10, 50, 100, 250, 500)
private val WeekGoals = listOf(6, 12, 26, 52)

/** By their id in the library. */
private val Lifts =
    mapOf(
        "bench-press" to MilestoneKind.BENCH_PRESS,
        "back-squat" to MilestoneKind.BACK_SQUAT,
        "deadlift" to MilestoneKind.DEADLIFT,
    )

/** In hundredths, like every step of a [WeightUnit]. */
private val WeightUnit.roundStep: Int
    get() =
        when (this) {
            WeightUnit.KILOGRAMS -> 2_000
            WeightUnit.POUNDS -> 5_000
        }

/** The first round weight is little more than an empty bar. */
private const val FIRST_ROUND = 2

/** Round numbers of workouts, weeks in a row and weight. A lift has none until the user does it. */
fun milestones(
    workouts: List<FinishedWorkout>,
    exercises: List<ExerciseHistory>,
    unit: WeightUnit,
    today: LocalDate,
): Milestones {
    val lifts = Lifts.mapNotNull { (id, kind) -> exercises.find { it.exerciseId == id }?.weights(kind, unit) }
    val paths = listOf(workouts.counted(), workouts.weeks(today)) + lifts
    return Milestones(
        reached = paths.flatMap { it.reached }.sortedBy { it.date }.map { it.milestone },
        next = paths.mapNotNull { it.next }.sortedByDescending { it.share }.map { it.milestone },
    )
}

/** All milestones of one kind. */
private class Path(
    val reached: List<Reached>,
    /** Null after the last one. */
    val next: Next?,
)

private class Reached(
    val date: LocalDate,
    val milestone: Milestone,
)

private class Next(
    val milestone: Milestone,
    /** How much of the way from the milestone before it is done. */
    val share: Double,
)

private fun List<FinishedWorkout>.counted(): Path =
    path(MilestoneKind.WORKOUTS, WorkoutGoals, now = size) { goal -> getOrNull(size - goal)?.date }

/** The longest row counts, so that a break takes nothing away. What is left starts from the row of today. */
private fun List<FinishedWorkout>.weeks(today: LocalDate): Path {
    val firstDays = groupBy({ it.date.weekStart() }, { it.date }).mapValues { (_, days) -> days.min() }.toSortedMap()
    val reachedOn = mutableMapOf<Int, LocalDate>()
    var row = 0
    var before: LocalDate? = null
    firstDays.forEach { (monday, day) ->
        row = if (monday.minusWeeks(1) == before) row + 1 else 1
        reachedOn.putIfAbsent(row, day)
        before = monday
    }
    return path(MilestoneKind.WEEKS_IN_A_ROW, WeekGoals, now = weeksInARow(today), reachedOn::get)
}

private fun path(
    kind: MilestoneKind,
    goals: List<Int>,
    now: Int,
    reachedOn: (goal: Int) -> LocalDate?,
): Path {
    val reached = goals.mapNotNull { goal -> reachedOn(goal)?.let { Reached(it, Milestone(kind, goal)) } }
    val before = reached.lastOrNull()?.milestone?.goal ?: 0
    val next = goals.getOrNull(reached.size)
    return Path(reached, next?.let { Next(Milestone(kind, it, left = it - now), share(before, now, it)) })
}

/** Only what was really lifted, never an estimate. Null when that is nothing. */
private fun ExerciseHistory.weights(
    kind: MilestoneKind,
    unit: WeightUnit,
): Path? {
    val step = unit.roundStep
    var best = 0
    val reached =
        buildList {
            workouts.forEach { workout ->
                val lifted = workout.sets.filter { (it.reps ?: 0) > 0 }.maxOfOrNull { it.weightGrams ?: 0 } ?: 0
                val heaviest = unit.hundredths(lifted)
                val round = heaviest / step
                // Whoever starts with 100 kg gets one for that, and not three more on the way to it.
                if (round >= FIRST_ROUND && round > best / step) {
                    add(Reached(workout.date, Milestone(kind, unit.grams(round * step))))
                }
                best = maxOf(best, heaviest)
            }
        }
    if (best == 0) return null
    val goal = maxOf(best / step + 1, FIRST_ROUND) * step
    val before = if (reached.isEmpty()) 0 else goal - step
    return Path(
        reached = reached,
        next = Next(Milestone(kind, unit.grams(goal), left = unit.grams(goal - best)), share(before, best, goal)),
    )
}

private fun share(
    before: Int,
    now: Int,
    goal: Int,
): Double = (now - before).coerceAtLeast(0).toDouble() / (goal - before)
