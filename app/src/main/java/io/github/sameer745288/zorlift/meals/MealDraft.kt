package io.github.sameer745288.zorlift.meals

import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.MealPart
import io.github.sameer745288.zorlift.domain.food.SetMeal
import io.github.sameer745288.zorlift.nutrition.FoodLibrary
import java.io.Serializable

/** A meal on screen that is not saved yet. It survives the app being closed by Android. */
data class MealDraft(
    val id: String,
    val copiedFromId: String? = null,
    val name: String = "",
    val goodFor: List<Meal> = emptyList(),
    val parts: List<PartDraft> = emptyList(),
) : Serializable {
    /** Adds it at the end, or replaces it where it is. */
    fun with(part: PartDraft): MealDraft {
        val isThere = parts.any { it.id == part.id }
        return copy(parts = if (isThere) parts.map { if (it.id == part.id) part else it } else parts + part)
    }

    fun without(partId: String) = copy(parts = parts.filter { it.id != partId })

    /** In the order of the day, however they were chosen. */
    fun changeGoodFor(meal: Meal) = copy(goodFor = if (meal in goodFor) goodFor - meal else (goodFor + meal).sorted())
}

sealed interface PartDraft : Serializable {
    val id: String

    data class OfFood(
        override val id: String,
        val foodId: String,
        /** Null until the user says whether it is weighed raw or cooked. */
        val variantId: String?,
        val grams: Int,
    ) : PartDraft

    data class OfRecipe(
        override val id: String,
        val recipeId: String,
        val halfServings: Int,
    ) : PartDraft
}

internal fun SetMeal.toDraft() =
    MealDraft(
        id = id,
        copiedFromId = copiedFromId,
        name = name,
        goodFor = goodFor,
        parts =
            parts.map {
                when (it) {
                    is MealPart.OfFood -> PartDraft.OfFood(it.id, it.food.id, it.variant.id, it.grams)
                    is MealPart.OfRecipe -> PartDraft.OfRecipe(it.id, it.recipe.id, it.halfServings)
                }
            },
    )

/** The start of an own version. It shares no ID with the meal of the app. */
internal fun SetMeal.toCopy(newId: () -> String): MealDraft {
    val draft = toDraft()
    return draft.copy(
        id = newId(),
        copiedFromId = id,
        parts =
            draft.parts.map {
                when (it) {
                    is PartDraft.OfFood -> it.copy(id = newId())
                    is PartDraft.OfRecipe -> it.copy(id = newId())
                }
            },
    )
}

/** What the draft adds up to. A part that is not in the library is left out. */
internal fun MealDraft.toMeal(library: FoodLibrary) =
    SetMeal(
        id = id,
        name = name.trim(),
        goodFor = goodFor,
        parts = parts.mapNotNull { it.toPart(library) },
        isOwn = true,
        copiedFromId = copiedFromId,
    )

/** Null too while it is not known whether a food is raw or cooked. */
internal fun PartDraft.toPart(library: FoodLibrary): MealPart? =
    when (this) {
        is PartDraft.OfFood -> {
            val food = library.foods.find { it.id == foodId }
            val variant = food?.variants?.find { it.id == variantId }
            if (variant == null) null else MealPart.OfFood(id, food, variant, grams)
        }

        is PartDraft.OfRecipe -> {
            library.recipes.find { it.id == recipeId }?.let { MealPart.OfRecipe(id, it, halfServings) }
        }
    }
