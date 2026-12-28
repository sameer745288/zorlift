package io.github.sameer745288.zorlift.domain.training

// The names in these lists are stored in the database. Renaming one needs a migration.

enum class EquipmentGroup { NO_EQUIPMENT, BARBELL, DUMBBELLS, CABLE, MACHINES, KETTLEBELLS, BANDS, BARS, OTHER }

enum class MuscleGroup { CHEST, BACK, LEGS, SHOULDERS, ARMS, CORE }

enum class LogType { WEIGHT_REPS, REPS, TIME }

enum class LoadType { EXTERNAL, BODYWEIGHT_PLUS, ASSISTED, NONE }

data class Exercise(
    val id: String,
    val name: String,
    val equipment: EquipmentGroup,
    val muscleGroup: MuscleGroup,
    val logType: LogType,
    val loadType: LoadType,
    /** The most important muscle comes first. */
    val muscles: List<String>,
    /** A sentence such as "You need a barbell and a rack." */
    val needs: String?,
    val steps: List<String>,
    val tip: String?,
    /** The animated figure. The user's own exercises have none. */
    val demoId: String?,
    /** The logged weight is for one hand. */
    val perHand: Boolean = false,
    /** What can take its place, closest first. */
    val swaps: List<Swap> = emptyList(),
    val requires: Set<Equipment> = emptySet(),
    /** Made by the user, so nothing is written or drawn for it. */
    val isOwn: Boolean = false,
)

data class Swap(
    val exerciseId: String,
    /** Written by hand for this pair, such as "The same push with no equipment." */
    val reason: String,
)

/** False for a push-up or a plank, where there is no weight to fill in. */
fun usesWeight(
    logType: LogType,
    loadType: LoadType,
): Boolean = logType == LogType.WEIGHT_REPS || loadType != LoadType.NONE

/** This exercise at a new place in a routine, with the usual choice for when it gets easy. */
fun Exercise.toRoutineExercise(
    id: String,
    targets: Targets = Targets(),
): RoutineExercise {
    val needsWeight = loadType == LoadType.EXTERNAL
    return RoutineExercise(
        id = id,
        exerciseId = this.id,
        name = name,
        logType = logType,
        usesBarbell = equipment == EquipmentGroup.BARBELL,
        usesWeight = usesWeight(logType, loadType),
        muscleGroup = muscleGroup,
        targets = targets.copy(progression = usualProgression(logType, needsWeight)),
        hasDemo = demoId != null,
        needsWeight = needsWeight,
    )
}

data class ExerciseSection(
    val equipment: EquipmentGroup,
    val exercises: List<Exercise>,
)

/** Null means that this filter is off. What the user can do with the [owned] equipment comes first. */
fun List<Exercise>.sections(
    equipment: EquipmentGroup? = null,
    muscle: MuscleGroup? = null,
    owned: Set<Equipment>? = null,
): List<ExerciseSection> =
    filter { (equipment == null || it.equipment == equipment) && (muscle == null || it.muscleGroup == muscle) }
        .groupBy { it.equipment }
        .toSortedMap()
        .map { (group, exercises) -> ExerciseSection(group, exercises.sortedBy { !it.isPossibleWith(owned) }) }
        .sortedBy { section -> section.exercises.none { it.isPossibleWith(owned) } }
