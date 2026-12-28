package io.github.sameer745288.zorlift.domain.training

/** What the user says about an exercise of their own. */
data class NewExercise(
    val name: String,
    val muscleGroup: MuscleGroup,
    val equipment: EquipmentGroup,
    val logType: LogType,
) {
    val loadType: LoadType get() = if (logType == LogType.WEIGHT_REPS) LoadType.EXTERNAL else LoadType.NONE

    /** Dumbbells are logged for one hand, as in the rest of the library. */
    val perHand: Boolean get() = loadType == LoadType.EXTERNAL && equipment == EquipmentGroup.DUMBBELLS
}
