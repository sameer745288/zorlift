package io.github.sameer745288.zorlift.domain.training

import io.github.sameer745288.zorlift.domain.settings.WeightUnit
import java.time.LocalDate

/** What the last weeks say about the exercises that the user does now. */
sealed interface LiftNews {
    /** No exercise can be compared with four weeks ago yet. */
    data object TooEarly : LiftNews

    /** There is enough to compare, but nothing stands out. */
    data object Steady : LiftNews

    /** At least one of the two is there. */
    data class StandingOut(
        val climbing: ClimbingLift?,
        val paused: PausedLift?,
    ) : LiftNews
}

data class ClimbingLift(
    val name: String,
    val measure: Measure,
    val loadType: LoadType,
    /** The best about four weeks ago and now, in what [measure] counts. */
    val before: Int,
    val now: Int,
) {
    /** Rounded down, so that it never promises too much. */
    val percent: Int get() = ((now - before) * 100L / before).toInt()
}

data class PausedLift(
    val name: String,
    val measure: Measure,
    /** The same in each workout. Grams for a lift with an estimated max, otherwise reps or seconds. */
    val level: Int,
    val workouts: Int,
)

private const val NOW_DAYS = 14L
private val BeforeDays = 28L..42L
private const val CLIMBING_PERCENT = 2
private const val PAUSED_WORKOUTS = 3

/** Compares the best set of the last two weeks with the one from four to six weeks ago. */
fun List<ExerciseHistory>.liftNews(today: LocalDate): LiftNews {
    val compared = mapNotNull { exercise -> exercise.compared(today)?.let { exercise.exerciseId to it } }.toMap()
    val allClimbing = compared.filterValues { it.isClimbing }
    val climbing = allClimbing.values.maxByOrNull { it.now.toDouble() / it.before }
    // One that climbs can stay at a weight for a while, and that is no pause.
    val paused = filter { it.exerciseId !in allClimbing }.mapNotNull { it.paused(today) }.maxByOrNull { it.workouts }
    return when {
        climbing != null || paused != null -> LiftNews.StandingOut(climbing, paused)
        compared.isEmpty() -> LiftNews.TooEarly
        else -> LiftNews.Steady
    }
}

/** About 5% lighter, as a weight that can be loaded. Null when the next step down is a large one for this weight. */
fun WeightUnit.lighterForMoreReps(grams: Int): Int? {
    val now = hundredths(grams)
    val rounded = (now * 95L + 50L * step).toInt() / (100 * step) * step
    val lighter = if (rounded < now) rounded else (now - 1) / step * step
    return grams(lighter).takeIf { lighter > 0 && lighter * 10L >= now * 9L }
}

private val ClimbingLift.isClimbing: Boolean get() = now * 100L >= before * (100L + CLIMBING_PERCENT)

/** Null when one of the two times has no workout with this exercise. */
private fun ExerciseHistory.compared(today: LocalDate): ClimbingLift? {
    val measure = measure ?: return null
    val sets = bestSets()
    val now = sets.filter { it.date in today.minusDays(NOW_DAYS - 1)..today }.maxByOrNull { it.value } ?: return null
    val before =
        sets
            .filter { it.date in today.minusDays(BeforeDays.last)..today.minusDays(BeforeDays.first) }
            .maxByOrNull { it.value } ?: return null
    // More reps with less weight says nothing.
    if (measure != Measure.ONE_REP_MAX && now.set.isEasierThan(before.set, loadType)) return null
    return ClimbingLift(name, measure, loadType, before.value, now.value)
}

private fun RecordedSet.isEasierThan(
    other: RecordedSet,
    loadType: LoadType,
): Boolean {
    val difference = (weightGrams ?: 0) - (other.weightGrams ?: 0)
    return if (loadType == LoadType.ASSISTED) difference > 0 else difference < 0
}

/** Null when it goes on, and after a break, which is not pointed out. */
private fun ExerciseHistory.paused(today: LocalDate): PausedLift? {
    val measure = measure ?: return null
    // A pull-up also changes with the body weight, so the same added weight is not the same lift.
    if (loadType == LoadType.BODYWEIGHT_PLUS || loadType == LoadType.ASSISTED) return null
    val last = workouts.lastOrNull()?.date ?: return null
    if (last !in today.minusDays(NOW_DAYS - 1)..today) return null
    val levels = workouts.map { copy(workouts = listOf(it)).level(measure) }
    val current = levels.last() ?: return null
    val same = levels.takeLastWhile { it?.weight == current.weight }.filterNotNull()
    val count =
        (same.size downTo PAUSED_WORKOUTS).firstOrNull { count ->
            val stay = same.takeLast(count)
            if (measure == Measure.ONE_REP_MAX) {
                stay.drop(1).all { it.best <= stay.first().best }
            } else {
                stay.all { it.best == current.best }
            }
        } ?: return null
    return PausedLift(name, measure, if (measure == Measure.ONE_REP_MAX) current.weight else current.best, count)
}

private class Level(
    /** The heaviest one, or 0 without a weight. */
    val weight: Int,
    val best: Int,
)

/** Of a single workout. Null when it has no set that can be compared. */
private fun ExerciseHistory.level(measure: Measure): Level? {
    val best = bestSets().singleOrNull()?.takeIf { this.measure == measure } ?: return null
    return Level(weight = workouts.single().sets.maxOf { it.weightGrams ?: 0 }, best = best.value)
}
