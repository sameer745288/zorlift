package io.github.sameer745288.zorlift.data.catalogue

import io.github.sameer745288.zorlift.data.database.RecipeEntity
import io.github.sameer745288.zorlift.data.database.RecipeIngredientEntity
import io.github.sameer745288.zorlift.data.database.RecipeStepEntity
import io.github.sameer745288.zorlift.domain.food.Diet
import io.github.sameer745288.zorlift.domain.food.Meal
import kotlinx.serialization.Serializable
import java.time.Instant

/** The built-in recipes, as written in `catalogue/recipes.json`. */
@Serializable
internal data class RecipeCatalogue(
    val recipes: List<CatalogueRecipe>,
)

@Serializable
internal data class CatalogueRecipe(
    val id: String,
    val name: String,
    val diet: Diet,
    val servings: Int,
    val minutes: Int,
    val goodFor: List<Meal>,
    val toTaste: String,
    val ingredients: List<CatalogueIngredient>,
    val steps: List<CatalogueStep>,
    val source: String,
    val licence: String,
    val reviewStatus: String,
    val checkedBy: String? = null,
) {
    fun toEntity(
        position: Int,
        now: Instant,
    ) = RecipeEntity(
        id = id,
        name = name,
        diet = diet,
        servings = servings,
        minutes = minutes,
        goodFor = goodFor,
        toTaste = toTaste,
        cookedGrams = null,
        position = position,
        isSaved = false,
        isBuiltIn = true,
        copiedFromId = null,
        archivedAt = null,
        createdAt = now,
        updatedAt = now,
    )

    fun ingredientEntities() =
        ingredients.mapIndexed { position, it ->
            RecipeIngredientEntity(ingredientId(it.food), id, position, it.food, it.grams, it.soaksOvernight)
        }

    fun stepEntities() =
        steps.mapIndexed { position, step ->
            RecipeStepEntity(
                id,
                position,
                step.text,
                step.minutes,
                step.uses.joinToString("\n", transform = ::ingredientId),
            )
        }

    private fun ingredientId(food: String) = "$id/$food"
}

@Serializable
internal data class CatalogueIngredient(
    /** The food and its form, such as "onion-raw". */
    val food: String,
    /** For all servings together. */
    val grams: Int,
    val soaksOvernight: Boolean = false,
)

@Serializable
internal data class CatalogueStep(
    val text: String,
    val minutes: Int? = null,
    /** The ingredients that it needs, by their food. */
    val uses: List<String> = emptyList(),
)
