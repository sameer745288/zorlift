package io.github.sameer745288.zorlift.domain.food

/** Something to buy, in the form in which a shop has it. */
data class Grocery(
    val food: Food,
    /** One of the variants of [food]. */
    val variant: FoodVariant,
    val grams: Double,
)

/** Knows what to buy for what is eaten. */
class Groceries(
    foods: List<Food>,
) {
    private val byId = foods.associateBy { it.id }

    /**
     * Nobody buys cooked rice or roti. What they are made from has the same energy, because cooking only adds water.
     * Without known energy it is bought as it is.
     */
    fun of(
        food: Food,
        variant: FoodVariant,
        grams: Double,
    ): Grocery {
        val asItIs = Grocery(food, variant, grams)
        val source = byId[food.madeFromId] ?: food
        if (source == food && variant.form != FoodForm.COOKED) return asItIs
        val raw = source.variants.firstOrNull { it.form != FoodForm.COOKED && it.kcalTenths > 0 }
        if (raw == null || variant.kcalTenths == 0) return asItIs
        // An egg stays one egg, whatever it weighs after boiling or frying.
        val piece = variant.portions.firstOrNull()
        val rawPiece = raw.portions.firstOrNull()
        val isCounted = source.soldBy?.unit == SaleUnit.PORTION && piece != null && piece.name == rawPiece?.name
        val rawGrams =
            if (isCounted) grams / piece.grams * rawPiece.grams else grams * variant.kcalTenths / raw.kcalTenths
        return Grocery(source, raw, rawGrams)
    }

    fun of(ingredient: Ingredient): Grocery = of(ingredient.food, ingredient.variant, ingredient.grams.toDouble())

    /** For the servings of a recipe only a part of each ingredient. */
    fun of(part: MealPart): List<Grocery> =
        when (part) {
            is MealPart.OfFood -> {
                listOf(of(part.food, part.variant, part.grams.toDouble()))
            }

            is MealPart.OfRecipe -> {
                part.recipe.ingredients.map(::of).map {
                    it.copy(grams = it.grams * part.halfServings / (2 * part.recipe.servings))
                }
            }
        }

    fun of(dish: Dish): List<Grocery> = dish.parts.flatMap(::of)
}

private val FoodVariant.kcalTenths: Int get() = nutrition.kcalTenths ?: 0
