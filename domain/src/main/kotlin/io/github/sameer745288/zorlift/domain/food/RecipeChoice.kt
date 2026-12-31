package io.github.sameer745288.zorlift.domain.food

enum class RecipeFilter {
    ALL,
    HIGH_PROTEIN,

    /** A serving for less than 20 rupees. */
    CHEAP,
    QUICK,
    SAVED,
    OWN,
    ;

    fun fits(
        recipe: Recipe,
        /** What one serving costs. Null when it is not known. */
        paise: Int?,
    ): Boolean =
        when (this) {
            ALL -> true
            HIGH_PROTEIN -> (recipe.serving.proteinMilligrams ?: 0) >= 20_000
            CHEAP -> paise != null && paise < 2_000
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
 * Only a vegetarian one, unless the user asks for others. With a budget it is one with a price, and that has to fit too.
 */
fun List<Recipe>.fitsTonight(
    kcalLeft: Int,
    diet: DietFilter,
    /** Null when it does not matter or is not known. */
    paiseLeft: Int? = null,
    costOf: (Recipe) -> Int? = { null },
): Recipe? {
    val diets = if (diet == DietFilter.EVERYTHING) DietFilter.VEGETARIAN.diets else diet.diets
    return filter { it.diet in diets && Meal.DINNER in it.goodFor && !it.soaksOvernight }
        .filter { recipe -> recipe.serving.kcalTenths?.let { it <= kcalLeft * 10 } == true }
        .filter { recipe -> paiseLeft == null || costOf(recipe)?.let { it <= paiseLeft } == true }
        .maxByOrNull { it.serving.proteinMilligrams ?: 0 }
}
