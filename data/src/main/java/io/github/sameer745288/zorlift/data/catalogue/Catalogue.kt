package io.github.sameer745288.zorlift.data.catalogue

import io.github.sameer745288.zorlift.data.database.ExerciseEntity
import io.github.sameer745288.zorlift.data.database.ExerciseMuscleEntity
import io.github.sameer745288.zorlift.data.database.ExerciseNeedEntity
import io.github.sameer745288.zorlift.data.database.MuscleRole
import io.github.sameer745288.zorlift.domain.training.EquipmentGroup
import io.github.sameer745288.zorlift.domain.training.LoadType
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.MuscleGroup
import kotlinx.serialization.Serializable
import java.time.Instant

/** An exercise with the same main muscle. */
@Serializable
internal data class CatalogueSwap(
    val id: String,
    val why: String,
)

/** The built-in exercises, as written in `catalogue/exercises.json`. */
@Serializable
internal data class Catalogue(
    val exercises: List<CatalogueExercise>,
)

@Serializable
internal data class CatalogueExercise(
    val id: String,
    val name: String,
    val equipmentGroup: EquipmentGroup,
    val muscleGroup: MuscleGroup,
    val muscles: List<String>,
    val logType: LogType,
    val loadType: LoadType,
    val perHand: Boolean,
    val needs: List<String>,
    val needsText: String,
    val steps: List<String>,
    val tip: String,
    val swaps: List<CatalogueSwap>,
    val demo: String,
    val source: String,
    val licence: String,
    val reviewStatus: String,
    val checkedBy: String? = null,
) {
    fun toEntity(
        position: Int,
        now: Instant,
    ) = ExerciseEntity(
        id = id,
        name = name,
        equipmentGroup = equipmentGroup,
        muscleGroup = muscleGroup,
        logType = logType,
        loadType = loadType,
        perHand = perHand,
        steps = steps.joinToString("\n"),
        tip = tip,
        needsText = needsText,
        demoId = demo,
        position = position,
        isBuiltIn = true,
        copiedFromId = null,
        archivedAt = null,
        createdAt = now,
        updatedAt = now,
    )

    fun muscleEntities() =
        muscles.mapIndexed { index, muscle ->
            ExerciseMuscleEntity(id, muscle, if (index == 0) MuscleRole.MAIN else MuscleRole.HELPING, index)
        }

    fun needEntities() = needs.sorted().map { ExerciseNeedEntity(id, it) }
}
