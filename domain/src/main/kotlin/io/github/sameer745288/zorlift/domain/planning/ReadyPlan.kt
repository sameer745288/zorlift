package io.github.sameer745288.zorlift.domain.planning

import io.github.sameer745288.zorlift.domain.settings.Goal
import io.github.sameer745288.zorlift.domain.training.Equipment
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.estimatedMinutes
import java.io.Serializable
import java.time.DayOfWeek
import java.util.UUID

/** With fewer sets than this an exercise is hardly worth setting up for. */
private const val FEWEST_SETS = 2

/** A week of workouts that comes with the app. The user trains with a copy of it, see [copied]. */
data class ReadyPlan(
    val id: String,
    val name: String,
    /** What sets it apart, such as "no bench needed". Null when there is nothing to add. */
    val remark: String?,
    /** A day that is missing is a rest day. */
    val days: Map<DayOfWeek, Routine>,
    /** Everything that its exercises need. */
    val requires: Set<Equipment>,
    val isForBeginners: Boolean = false,
    /** What it suits best. This only changes the order, because every plan helps with every goal. */
    val goals: Set<Goal> = emptySet(),
    /** See [within]. */
    val isShortened: Boolean = false,
) {
    /** The longest workout of the week. */
    val minutes: Int get() = days.values.maxOf { estimatedMinutes(it.sets) }

    fun isPossibleWith(owned: Set<Equipment>?): Boolean = owned == null || owned.containsAll(requires)

    /**
     * The plan itself when every workout fits in [minutes]. Otherwise each exercise has one set less, but never fewer
     * than two, so the result can still be too long.
     */
    fun within(minutes: Int?): ReadyPlan =
        if (minutes == null || this.minutes <= minutes) {
            this
        } else {
            copy(days = days.mapValues { (_, routine) -> routine.withFewerSets() }, isShortened = true)
        }
}

interface ReadyPlanRepository {
    /** In the order of the catalogue. */
    suspend fun all(): List<ReadyPlan>
}

/** A ready plan as routines that belong to the user. */
data class PlanCopy(
    val name: String,
    val routines: List<Routine>,
    /** Routines by id. */
    val days: Map<DayOfWeek, String>,
) : Serializable

/** All ids are new, so the user can use the same plan again. A name that is [taken] gets a number. */
fun ReadyPlan.copied(
    taken: Collection<String> = emptyList(),
    newId: () -> String = { UUID.randomUUID().toString() },
): PlanCopy {
    val copies =
        days.toSortedMap().values.distinctBy { it.id }.associate { routine ->
            val exercises = routine.exercises.map { it.copy(id = newId()) }
            routine.id to routine.copy(id = newId(), name = routine.name.unlessTaken(taken), exercises = exercises)
        }
    return PlanCopy(name, copies.values.toList(), days.mapValues { (_, routine) -> copies.getValue(routine.id).id })
}

private fun String.unlessTaken(taken: Collection<String>): String =
    if (this !in taken) this else generateSequence(2) { it + 1 }.map { "$this $it" }.first { it !in taken }

private fun Routine.withFewerSets() =
    copy(
        exercises =
            exercises.map {
                val sets = minOf(it.targets.sets, maxOf(it.targets.sets - 1, FEWEST_SETS))
                it.copy(targets = it.targets.withSets(sets))
            },
    )
