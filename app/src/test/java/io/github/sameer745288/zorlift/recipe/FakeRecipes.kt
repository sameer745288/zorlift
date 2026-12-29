package io.github.sameer745288.zorlift.recipe

import io.github.sameer745288.zorlift.domain.food.Cooking
import io.github.sameer745288.zorlift.domain.food.CookingRepository
import io.github.sameer745288.zorlift.domain.food.Diet
import io.github.sameer745288.zorlift.domain.food.Ingredient
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.Recipe
import io.github.sameer745288.zorlift.domain.food.RecipeRepository
import io.github.sameer745288.zorlift.domain.food.RecipeStep
import io.github.sameer745288.zorlift.nutrition.Rice
import io.github.sameer745288.zorlift.nutrition.Roti
import kotlinx.coroutines.flow.MutableStateFlow

/** One serving has 547.5 kcal and 10.7 g protein. */
internal val PlainRice =
    Recipe(
        id = "plain-rice",
        name = "Plain rice",
        diet = Diet.VEG,
        servings = 2,
        minutes = 20,
        goodFor = listOf(Meal.LUNCH, Meal.DINNER),
        toTaste = "Salt",
        cookedGrams = null,
        ingredients = listOf(Ingredient("rice", Rice, Rice.variants.first(), grams = 300)),
        steps =
            listOf(
                RecipeStep("Rinse the rice.", uses = listOf("rice")),
                RecipeStep("Cook it in twice as much water.", minutes = 15),
            ),
        isSaved = false,
        isOwn = false,
        copiedFromId = null,
    )

/** One serving has 480 kcal and 12.8 g protein. */
internal val EggRoll =
    PlainRice.copy(
        id = "egg-roll",
        name = "Egg roll",
        diet = Diet.EGG,
        servings = 1,
        minutes = 10,
        goodFor = listOf(Meal.BREAKFAST, Meal.DINNER),
        ingredients = listOf(Ingredient("roti", Roti, Roti.variants.single(), grams = 160)),
        isSaved = true,
    )

class FakeRecipeRepository(
    vararg recipes: Recipe,
) : RecipeRepository {
    var canSave = true

    override val all = MutableStateFlow(recipes.toList())

    override suspend fun changeSaved(
        id: String,
        isSaved: Boolean,
    ): Boolean {
        if (canSave) all.value = all.value.map { if (it.id == id) it.copy(isSaved = isSaved) else it }
        return canSave
    }

    override suspend fun save(recipe: Recipe): Boolean {
        if (canSave) all.value = listOf(recipe) + all.value.filter { it.id != recipe.id }
        return canSave
    }

    override suspend fun remove(id: String): Boolean {
        if (canSave) all.value = all.value.filter { it.id != id }
        return canSave
    }
}

class FakeCookingRepository : CookingRepository {
    override val current = MutableStateFlow<Cooking?>(null)

    override suspend fun change(cooking: Cooking?): Boolean {
        current.value = cooking
        return true
    }
}
