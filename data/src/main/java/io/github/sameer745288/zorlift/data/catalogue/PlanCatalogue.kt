package io.github.sameer745288.zorlift.data.catalogue

import io.github.sameer745288.zorlift.domain.planning.ReadyPlan
import io.github.sameer745288.zorlift.domain.settings.Goal
import io.github.sameer745288.zorlift.domain.training.Exercise
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.Targets
import io.github.sameer745288.zorlift.domain.training.toRoutineExercise
import kotlinx.serialization.Serializable
import java.time.DayOfWeek

/** The ready plans, as written in `catalogue/plans.json`. */
@Serializable
internal data class PlanCatalogue(
    val plans: List<CataloguePlan>,
)

@Serializable
internal data class CataloguePlan(
    val id: String,
    val name: String,
    val remark: String? = null,
    val isForBeginners: Boolean = false,
    val goals: Set<Goal>,
    val workouts: List<CatalogueWorkout>,
    val source: String,
    val licence: String,
    val reviewStatus: String,
    val checkedBy: String? = null,
) {
    fun toReadyPlan(library: Map<String, Exercise>): ReadyPlan {
        val exercises = workouts.flatMap { it.exercises }.mapNotNull { library[it.id] }
        return ReadyPlan(
            id = id,
            name = name,
            remark = remark,
            days = workouts.flatMap { it.days.associateWith { _ -> it.toRoutine(library) }.toList() }.toMap(),
            requires = exercises.flatMap { it.requires }.toSet(),
            isForBeginners = isForBeginners,
            goals = goals,
        )
    }
}

@Serializable
internal data class CatalogueWorkout(
    val name: String,
    val days: List<DayOfWeek>,
    val exercises: List<CatalogueTargets>,
) {
    fun toRoutine(library: Map<String, Exercise>) =
        Routine(
            id = name,
            name = name,
            exercises = exercises.mapNotNull { library[it.id]?.toRoutineExercise(it.id, it.toTargets()) },
        )
}

/** What to do with one exercise. It has either [reps] or [seconds]. */
@Serializable
internal data class CatalogueTargets(
    val id: String,
    val sets: Int,
    /** From and to. */
    val reps: List<Int>? = null,
    val seconds: Int? = null,
    val rest: Int,
) {
    fun toTargets(): Targets {
        val usual = Targets(sets = sets, restSeconds = rest)
        return usual.copy(
            repsMin = reps?.first() ?: usual.repsMin,
            repsMax = reps?.last() ?: usual.repsMax,
            seconds = seconds ?: usual.seconds,
        )
    }
}
