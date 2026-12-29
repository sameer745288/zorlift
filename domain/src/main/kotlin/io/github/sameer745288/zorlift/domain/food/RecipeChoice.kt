package io.github.sameer745288.zorlift.domain.food

enum class RecipeFilter {
    ALL,
    HIGH_PROTEIN,
    QUICK,
    SAVED,
    OWN,
    ;

    fun fits(recipe: Recipe): Boolean =
        when (this) {
            ALL -> true
            HIGH_PROTEIN -> (recipe.serving.proteinMilligrams ?: 0) >= 20_000
            QUICK -> recipe.minutes <= 15
            SAVED -> recipe.isSaved
            OWN -> recipe.isOwn
        }
}

enum class DietFilter(
    val diets: Set<Diet>,
) {
    EVERYTHING(Diet.entries.toSet()),
    VEGETARIAN(setOf(Diet.VEG)),
    WITH_EGGS(setOf(Diet.VEG, Diet.EGG)),
}

/** The recipes with every word of [text] in their name or in that of an ingredient. */
@JvmName("searchRecipes")
fun List<Recipe>.search(text: String): List<Recipe> =
    search(text, name = { it.name }, otherNames = {
        it.ingredients.flatMap { (_, food) ->
            food.otherNames + food.name
        }
    })

/**
 * The dinner with the most protein that stays within [kcalLeft] of today. Never one that had to soak last night.
 * Only a vegetarian one, unless the user asks for others.
 */
fun List<Recipe>.fitsTonight(
    kcalLeft: Int,
    diet: DietFilter,
): Recipe? {
    val diets = if (diet == DietFilter.EVERYTHING) DietFilter.VEGETARIAN.diets else diet.diets
    return filter { it.diet in diets && Meal.DINNER in it.goodFor && !it.soaksOvernight }
        .filter { recipe -> recipe.serving.kcalTenths?.let { it <= kcalLeft * 10 } == true }
        .maxByOrNull { it.serving.proteinMilligrams ?: 0 }
}
