package io.github.sameer745288.zorlift.data.catalogue

import io.github.sameer745288.zorlift.data.database.MealEntity
import io.github.sameer745288.zorlift.data.database.MealItemEntity
import io.github.sameer745288.zorlift.domain.food.Meal
import kotlinx.serialization.Serializable
import java.time.Instant

/** The built-in meals, as written in `catalogue/meals.json`. */
@Serializable
internal data class MealCatalogue(
    val meals: List<CatalogueMeal>,
)

@Serializable
internal data class CatalogueMeal(
    val id: String,
    val name: String,
    val goodFor: List<Meal>,
    val parts: List<CatalogueMealPart>,
    val source: String,
    val licence: String,
    val reviewStatus: String,
    val checkedBy: String? = null,
) {
    fun toEntity(
        position: Int,
        now: Instant,
    ) = MealEntity(
        id = id,
        name = name,
        goodFor = goodFor,
        position = position,
        isBuiltIn = true,
        copiedFromId = null,
        archivedAt = null,
        createdAt = now,
        updatedAt = now,
    )

    fun itemEntities() =
        parts.mapIndexed { position, part ->
            MealItemEntity(
                id = "$id/${part.food ?: part.recipe}",
                mealId = id,
                position = position,
                foodVariantId = part.food,
                grams = part.grams,
                recipeId = part.recipe,
                halfServings = part.halfServings,
            )
        }
}

/** Either a food with its grams, or a recipe with its servings. */
@Serializable
internal data class CatalogueMealPart(
    /** The food and its form, such as "rice-cooked". */
    val food: String? = null,
    val grams: Int? = null,
    val recipe: String? = null,
    val halfServings: Int? = null,
)
