package io.github.sameer745288.zorlift.domain.training

import io.github.sameer745288.zorlift.domain.settings.WeightUnit
import kotlinx.coroutines.flow.Flow

/** What to suggest once every set reaches the top of its rep range. Stored by name in the database. */
enum class Progression { ADD_WEIGHT, ADD_SET, MANUAL }

/** What the user said to a suggestion. Stored by name in the database. */
enum class StepAnswer { USED, STAYED }

/** Nobody can load more body weight, and a time has no range to reach the top of. */
fun progressionsFor(
    logType: LogType,
    needsWeight: Boolean,
): List<Progression> =
    when {
        logType == LogType.TIME -> listOf(Progression.MANUAL)
        needsWeight -> Progression.entries
        else -> Progression.entries - Progression.ADD_WEIGHT
    }

/** For an exercise that is new in a routine. A set is never added without a wish for it. */
fun usualProgression(
    logType: LogType,
    needsWeight: Boolean,
): Progression =
    if (Progression.ADD_WEIGHT in progressionsFor(logType, needsWeight)) Progression.ADD_WEIGHT else Progression.MANUAL

/** One exercise of a workout: what was planned, and the working sets that were done. */
data class DoneExercise(
    /** Its place in the workout, not the exercise in the library. */
    val id: String,
    val exerciseId: String,
    val name: String,
    val logType: LogType,
    val needsWeight: Boolean,
    val sets: Int,
    val repsMin: Int?,
    val repsMax: Int?,
    val startWeightGrams: Int?,
    val done: List<LoggedSet>,
    /** Null while the user has not said. */
    val answer: StepAnswer?,
)

/** A suggestion with the numbers that it comes from. It changes nothing before the user says so. */
data class NextStep(
    /** See [DoneExercise.id]. */
    val id: String,
    val exerciseId: String,
    val name: String,
    val sets: Int,
    val repsMin: Int,
    val repsMax: Int,
    /** The same on every set. Null without a weight. */
    val weightGrams: Int?,
    val change: Change,
    val answer: StepAnswer? = null,
) {
    sealed interface Change {
        data class Weight(
            val toGrams: Int,
        ) : Change

        data class Sets(
            val to: Int,
        ) : Change
    }

    fun setsAfter(answer: StepAnswer): Int = (change as? Change.Sets)?.to?.takeIf { answer == StepAnswer.USED } ?: sets

    /** Staying is written down too, so that the next workout starts with what was lifted today. */
    fun weightAfter(answer: StepAnswer): Int? =
        (change as? Change.Weight)?.toGrams?.takeIf { answer == StepAnswer.USED } ?: weightGrams
}

/**
 * Null when a planned set was skipped or fell short, and when the user has changed the routine since.
 *
 * @param now what the routine aims for at the moment.
 */
fun DoneExercise.nextStep(
    now: Targets,
    unit: WeightUnit,
): NextStep? {
    if (repsMin == null || repsMax == null || now.repsMin != repsMin || now.repsMax != repsMax) return null
    if (done.isEmpty() || done.size < sets || done.any { (it.reps ?: 0) < repsMax }) return null
    if (done.distinctBy { it.weightGrams }.size > 1) return null
    val weight = done.first().weightGrams?.takeIf { it > 0 }
    val change =
        when (now.progression.takeIf { it in progressionsFor(logType, needsWeight) }) {
            Progression.ADD_WEIGHT -> {
                NextStep.Change.Weight(
                    unit.oneStepMore(weight ?: return null, now.weightStepGrams),
                )
            }

            Progression.ADD_SET -> {
                NextStep.Change.Sets(sets + 1).takeIf { it.to <= MOST_SETS } ?: return null
            }

            Progression.MANUAL, null -> {
                return null
            }
        }
    val step = NextStep(id, exerciseId, name, sets, repsMin, repsMax, weight, change, answer)
    return when {
        answer == null -> step.takeIf { now.sets == sets && now.startWeightGrams == startWeightGrams }

        now.sets != step.setsAfter(answer) -> null

        // The user may have chosen yet another weight for the routine.
        answer == StepAnswer.USED && change is NextStep.Change.Weight -> step.withChosen(now.startWeightGrams)

        else -> step.takeIf { weight == null || now.startWeightGrams == weight }
    }
}

private fun NextStep.withChosen(grams: Int?): NextStep? =
    if (grams != null && weightGrams != null &&
        grams > weightGrams
    ) {
        copy(change = NextStep.Change.Weight(grams))
    } else {
        null
    }

private fun WeightUnit.oneStepMore(
    grams: Int,
    stepGrams: Int?,
): Int = add(stepGrams?.let(::hundredths) ?: step, grams)

/** The step before or after this one, in grams. Null stands for the usual step of the unit. */
fun WeightUnit.otherStep(
    grams: Int?,
    isLarger: Boolean,
): Int {
    val now = grams?.let(::hundredths) ?: step
    val other = if (isLarger) progressSteps.firstOrNull { it > now } else progressSteps.lastOrNull { it < now }
    return grams(other ?: now)
}

interface NextStepRepository {
    /** From the open workout, in its order. Null without one. */
    val afterOpenWorkout: Flow<List<NextStep>?>

    /** From the latest workout with this exercise in the library. Null when there is nothing to suggest. */
    fun after(
        exerciseId: String,
        withOpenWorkout: Boolean,
    ): Flow<NextStep?>

    /** Changes the routine, for the next workouts. The user can still change their mind. False when not written. */
    suspend fun answer(
        step: NextStep,
        answer: StepAnswer,
    ): Boolean

    /** What the next workout with this routine starts at. Null when nothing says so. */
    suspend fun startWeight(
        routineId: String,
        exerciseId: String,
    ): Int?
}
