package io.github.sameer745288.zorlift.domain.food

import kotlin.math.abs

data class Ingredient(
    val id: String,
    val food: Food,
    /** One of the variants of [food]. */
    val variant: FoodVariant,
    /** For all servings together. */
    val grams: Int,
    /** It has to lie in water the night before. */
    val soaksOvernight: Boolean = false,
)

data class RecipeStep(
    val text: String,
    /** Null when there is nothing to wait for. */
    val minutes: Int? = null,
    /** The IDs of the ingredients that it needs. */
    val uses: List<String> = emptyList(),
)

data class Recipe(
    val id: String,
    val name: String,
    val diet: Diet,
    /** How many the [ingredients] are for. */
    val servings: Int,
    /** From start to finish. */
    val minutes: Int,
    /** The most usual meal comes first. */
    val goodFor: List<Meal>,
    /** Spices and salt, which nobody weighs and which are not counted. */
    val toTaste: String?,
    /** The weight of the full pot. Null when nobody has weighed it. */
    val cookedGrams: Int?,
    val ingredients: List<Ingredient>,
    val steps: List<RecipeStep>,
    val isSaved: Boolean,
    val isOwn: Boolean,
    /** The recipe of the app that this one started as. */
    val copiedFromId: String?,
) {
    /** What is in one serving. A value is unknown as soon as one ingredient has it unknown. */
    val serving: Nutrition
        get() {
            val parts = ingredients.map { it.variant.nutrition.of(it.grams) }

            fun share(value: (Nutrition) -> Int?): Int? {
                if (parts.isEmpty()) return null
                return parts.map { value(it) ?: return null }.sum().dividedBy(servings)
            }
            return Nutrition(
                kcalTenths = share { it.kcalTenths },
                proteinMilligrams = share { it.proteinMilligrams },
                carbsMilligrams = share { it.carbsMilligrams },
                fatMilligrams = share { it.fatMilligrams },
            )
        }

    /** What one serving weighs on the plate. */
    val servingGrams: Int? get() = cookedGrams?.dividedBy(servings)

    val soaksOvernight: Boolean get() = ingredients.any { it.soaksOvernight }

    /** What to weigh of [ingredient] when cooking for [people]. */
    fun gramsFor(
        ingredient: Ingredient,
        people: Int,
    ): Int = (ingredient.grams * people).dividedBy(servings).coerceAtLeast(1)

    companion object {
        val Servings = 1..8
    }
}

/** What a recipe with these in it is at least. With one egg it is not vegetarian any more. Null without any. */
val List<Ingredient>.diet: Diet? get() = maxOfOrNull { it.food.diet }

private fun Int.dividedBy(count: Int): Int = (2 * this + count) / (2 * count)

/** An amount without a scale, such as 1½ katori. */
data class PortionCount(
    val portion: FoodPortion,
    val halves: Int,
)

/** The portion that comes closest, rather in whole than in half ones. Null when none comes within a tenth. */
fun List<FoodPortion>.closestTo(grams: Int): PortionCount? =
    map { PortionCount(it, halves = (2 * grams).dividedBy(it.grams)) }
        .filter { it.halves > 0 && 10 * it.gramsOff(grams) <= 2 * grams }
        .minWithOrNull(compareBy({ it.halves % 2 }, { it.gramsOff(grams) }))

/** Twice as many grams as it is off, which keeps it a whole number. */
private fun PortionCount.gramsOff(grams: Int): Int = abs(halves * portion.grams - 2 * grams)
