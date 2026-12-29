package io.github.sameer745288.zorlift.recipe

import io.github.sameer745288.zorlift.domain.food.Diet
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.Ingredient
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.Recipe
import io.github.sameer745288.zorlift.domain.food.RecipeStep
import io.github.sameer745288.zorlift.domain.food.diet
import java.io.Serializable

/** A recipe on screen that is not saved yet. It survives the app being closed by Android. */
data class RecipeDraft(
    val id: String,
    val copiedFromId: String? = null,
    val name: String = "",
    /** What the user chose. What is in the recipe can ask for more. */
    val diet: Diet? = null,
    val servings: Int = 2,
    val minutes: Int = 25,
    val goodFor: List<Meal> = emptyList(),
    val toTaste: String = "",
    val cookedGrams: Int? = null,
    val ingredients: List<IngredientDraft> = emptyList(),
    val steps: List<StepDraft> = emptyList(),
) : Serializable {
    /** No step can need what is not there any more. */
    fun without(ingredientId: String) =
        copy(
            ingredients = ingredients.filter { it.id != ingredientId },
            steps = steps.map { it.copy(uses = it.uses - ingredientId) },
        )

    /** Adds it at the end, or replaces it where it is. */
    fun with(ingredient: IngredientDraft): RecipeDraft {
        val isThere = ingredients.any { it.id == ingredient.id }
        return copy(
            ingredients =
                if (isThere) {
                    ingredients.map { if (it.id == ingredient.id) ingredient else it }
                } else {
                    ingredients + ingredient
                },
        )
    }

    /** Puts it at [place], counted from 0, wherever it was before. */
    fun with(
        step: StepDraft,
        place: Int,
    ): RecipeDraft {
        val others = steps.filter { it.id != step.id }
        val at = place.coerceIn(0, others.size)
        return copy(steps = others.take(at) + step + others.drop(at))
    }
}

data class IngredientDraft(
    val id: String,
    val foodId: String,
    /** Null until the user says whether it is weighed raw or cooked. */
    val variantId: String?,
    val grams: Int,
    val soaksOvernight: Boolean = false,
) : Serializable {
    val isComplete: Boolean get() = variantId != null && grams > 0
}

data class StepDraft(
    val id: String,
    val text: String = "",
    val minutes: Int? = null,
    /** The IDs of the ingredients that it needs. */
    val uses: List<String> = emptyList(),
) : Serializable

/** An own recipe as it is. A step has no ID of its own, so it gets one. */
internal fun Recipe.toDraft(newId: () -> String) =
    RecipeDraft(
        id = id,
        copiedFromId = copiedFromId,
        name = name,
        diet = diet,
        servings = servings,
        minutes = minutes,
        goodFor = goodFor,
        toTaste = toTaste.orEmpty(),
        cookedGrams = cookedGrams,
        ingredients =
            ingredients.map {
                IngredientDraft(
                    it.id,
                    it.food.id,
                    it.variant.id,
                    it.grams,
                    it.soaksOvernight,
                )
            },
        steps = steps.map { StepDraft(newId(), it.text, it.minutes, it.uses) },
    )

/** The start of an own version. It shares no ID with the recipe of the app. */
internal fun Recipe.toCopy(newId: () -> String): RecipeDraft {
    val ids = ingredients.associate { it.id to newId() }
    val draft = toDraft(newId)
    return draft.copy(
        id = newId(),
        copiedFromId = id,
        ingredients = draft.ingredients.map { it.copy(id = ids.getValue(it.id)) },
        steps = draft.steps.map { it.copy(uses = it.uses.mapNotNull(ids::get)) },
    )
}

/** What the draft adds up to. An ingredient without its food is left out. */
internal fun RecipeDraft.toRecipe(foods: List<Food>): Recipe {
    val byId = foods.associateBy { it.id }
    val found =
        ingredients.mapNotNull { row ->
            val food = byId[row.foodId]
            val variant = food?.variants?.find { it.id == row.variantId }
            if (variant == null) null else Ingredient(row.id, food, variant, row.grams, row.soaksOvernight)
        }
    return Recipe(
        id = id,
        name = name.trim(),
        diet = listOfNotNull(diet, found.diet).maxOrNull() ?: Diet.VEG,
        servings = servings,
        minutes = minutes,
        goodFor = goodFor,
        toTaste = toTaste.trim().ifEmpty { null },
        cookedGrams = cookedGrams,
        ingredients = found,
        steps = steps.map { RecipeStep(it.text.trim(), it.minutes, it.uses) },
        isSaved = false,
        isOwn = true,
        copiedFromId = copiedFromId,
    )
}
