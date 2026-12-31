package io.github.sameer745288.zorlift.domain.food

/** What one person can plan to eat for one meal. */
sealed interface Dish {
    val name: String
    val parts: List<MealPart>
}

/** Foods and recipes that go together, such as "Paneer, 2 roti, dal". */
data class SetMeal(
    val id: String,
    override val name: String,
    val goodFor: List<Meal>,
    override val parts: List<MealPart>,
    val isOwn: Boolean,
    /** The meal of the app that this one started as. */
    val copiedFromId: String? = null,
) : Dish

/** One serving of a recipe with nothing next to it. */
data class SingleRecipe(
    val recipe: Recipe,
) : Dish {
    override val name: String get() = recipe.name
    override val parts: List<MealPart> get() = listOf(MealPart.OfRecipe(recipe.id, recipe, halfServings = 2))
}

/** The amounts are for one person. */
sealed interface MealPart {
    val id: String

    data class OfFood(
        override val id: String,
        val food: Food,
        /** One of the variants of [food]. */
        val variant: FoodVariant,
        val grams: Int,
    ) : MealPart

    data class OfRecipe(
        override val id: String,
        val recipe: Recipe,
        val halfServings: Int,
    ) : MealPart
}

val MealPart.name: String
    get() =
        when (this) {
            is MealPart.OfFood -> food.name
            is MealPart.OfRecipe -> recipe.name
        }

val MealPart.diet: Diet
    get() =
        when (this) {
            is MealPart.OfFood -> food.diet
            is MealPart.OfRecipe -> recipe.diet
        }

val MealPart.nutrition: Nutrition
    get() =
        when (this) {
            is MealPart.OfFood -> variant.nutrition.of(grams)
            is MealPart.OfRecipe -> recipe.serving.parts(halfServings, of = 2)
        }

/** The same amount, as something that was eaten. */
val MealPart.eaten: Eaten
    get() =
        when (this) {
            is MealPart.OfFood -> Eaten.OfFood(variant.id, grams)
            is MealPart.OfRecipe -> Eaten.OfRecipe(recipe.id, halfServings)
        }

/** Dry beans that have to lie in water the night before. */
data class Soak(
    val food: Food,
    val grams: Int,
)

val Dish.isOwn: Boolean
    get() =
        when (this) {
            is SetMeal -> isOwn
            is SingleRecipe -> recipe.isOwn
        }

val Dish.nutrition: Nutrition get() = parts.map { it.nutrition }.sum()

/** One egg makes it a meal with eggs. */
val Dish.diet: Diet get() = parts.maxOfOrNull { it.diet } ?: Diet.VEG

val Dish.soaks: List<Soak>
    get() =
        parts.filterIsInstance<MealPart.OfRecipe>().flatMap { (_, recipe, halves) ->
            recipe.ingredients.filter { it.soaksOvernight }.map {
                Soak(it.food, (it.grams * halves).dividedBy(2 * recipe.servings).coerceAtLeast(1))
            }
        }

/** The chunks, which are eaten once a day at most. */
val Dish.hasSoyaChunks: Boolean
    get() =
        parts.any { part ->
            when (part) {
                is MealPart.OfFood -> part.food.isSoyaChunks
                is MealPart.OfRecipe -> part.recipe.ingredients.any { it.food.isSoyaChunks }
            }
        }

internal val Food.isSoyaChunks: Boolean get() = id == SOYA_CHUNKS

private const val SOYA_CHUNKS = "soya-chunks"
