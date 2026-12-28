package io.github.sameer745288.zorlift.domain.planning

import io.github.sameer745288.zorlift.domain.training.MuscleGroup
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.estimatedMinutes
import java.time.DayOfWeek

/** Under this many sets a week a muscle group is a little low. It is general guidance and not a limit. */
const val ENOUGH_WEEKLY_SETS = 10

/** What a week of routines trains, and what is worth pointing out before it starts. */
data class WeekCheck(
    val trainingDays: Int,
    val sets: Int,
    /** Every group in [Counted], also with 0 sets. */
    val weeklySets: Map<MuscleGroup, Int>,
    /** The days next to each other that have the same focus. The week repeats, so Sunday is next to Monday. */
    val repeatedFocus: Map<MuscleGroup, Set<DayOfWeek>>,
    /** Workouts that take longer than the user has. Empty when they did not say how long that is. */
    val tooLong: List<Routine>,
) {
    val low: List<MuscleGroup> get() = weeklySets.filterValues { it < ENOUGH_WEEKLY_SETS }.keys.toList()

    /** Those of [low] with the fewest sets. */
    val least: List<MuscleGroup> get() = low.filter { weeklySets[it] == weeklySets.values.min() }

    val hasRestDay: Boolean get() = trainingDays < DayOfWeek.entries.size

    companion object {
        /** Core is trained along with the others, so it has no number of its own to reach. */
        val Counted = MuscleGroup.entries - MuscleGroup.CORE
    }
}

/** [minutes] is what the user has for one workout. */
fun Map<DayOfWeek, Routine>.check(minutes: Int? = null) =
    WeekCheck(
        trainingDays = size,
        sets = values.sumOf { it.sets },
        weeklySets = WeekCheck.Counted.associateWith { group -> values.sumOf { it.sets(group) } },
        repeatedFocus =
            MuscleGroup.entries
                .associateWith { group ->
                    DayOfWeek.entries
                        .filter { hasFocus(it, group) && hasFocus(it + 1, group) }
                        .flatMap { listOf(it, it + 1) }
                        .toSortedSet()
                }.filterValues { it.isNotEmpty() },
        tooLong = values.distinctBy { it.id }.filter { minutes != null && estimatedMinutes(it.sets) > minutes },
    )

/** The easiest day to add a set to. Null when no routine trains [group]. */
fun Map<DayOfWeek, Routine>.dayWithMost(group: MuscleGroup): DayOfWeek? =
    toSortedMap().filterValues { it.sets(group) > 0 }.maxByOrNull { (_, routine) -> routine.sets(group) }?.key

/** The muscle groups with the most sets. Helping muscles do not count. */
val Routine.focus: Set<MuscleGroup>
    get() {
        val most = MuscleGroup.entries.maxOf(::sets)
        return MuscleGroup.entries.filter { most > 0 && sets(it) == most }.toSet()
    }

fun Routine.sets(group: MuscleGroup): Int = exercises.filter { it.muscleGroup == group }.sumOf { it.targets.sets }

private fun Map<DayOfWeek, Routine>.hasFocus(
    day: DayOfWeek,
    group: MuscleGroup,
) = group in this[day]?.focus.orEmpty()
