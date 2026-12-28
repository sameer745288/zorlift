package io.github.sameer745288.zorlift.domain.training

data class SwapOption(
    val exercise: Exercise,
    /** Written by hand for this pair. Null when one of the two is an exercise the user made. */
    val reason: String?,
)

/**
 * What can take the place of [exercise]. What the user can do with the [owned] equipment comes first. Leaves out what
 * the workout already has, except for the exercise that was swapped away here, so that a swap can be taken back.
 */
fun LiveWorkout.swapOptions(
    exercise: LiveExercise,
    library: List<Exercise>,
    owned: Set<Equipment>? = null,
): List<SwapOption> {
    val taken = exercises.filter { it.plannedExerciseId != exercise.plannedExerciseId }.map { it.exerciseId }
    val byId = library.associateBy { it.id }
    val current = byId[exercise.exerciseId] ?: return emptyList()
    val written = current.swaps.mapNotNull { swap -> byId[swap.exerciseId]?.let { SwapOption(it, swap.reason) } }
    val sameMuscle =
        library
            .filter { (it.isOwn || current.isOwn) && it.muscleGroup == current.muscleGroup && it != current }
            .map { SwapOption(it, reason = null) }
    return (written + sameMuscle)
        .filterNot { it.exercise.id in taken }
        .sortedBy { !it.exercise.isPossibleWith(owned) }
}
