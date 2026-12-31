package io.github.sameer745288.zorlift.domain.food

import java.io.Serializable

/**
 * From what everybody eats to what the fewest do. Stored by name, like every other choice about food. Renaming one
 * needs a migration.
 */
enum class Diet { VEG, EGG, NON_VEG }

/** What a food was when it was weighed. */
enum class FoodForm { RAW, COOKED, AS_SOLD }

/** Where it is in a shop. */
enum class ShopSection { VEGETABLES_AND_FRUIT, DAIRY_EGGS_AND_MEAT, DRY_GOODS }

/** How a shop sells a food. Stored by name. */
enum class SaleUnit {
    WEIGHT,
    LITRE,

    /** One usual portion of it, such as an egg or a samosa. */
    PORTION,
}

/** For a food that is not sold by its weight. */
data class SoldBy(
    val unit: SaleUnit,
    /** What one of them weighs. */
    val grams: Int,
)

/** Null is unknown, and never the same as 0. */
data class Nutrition(
    /** In tenths of a kcal. It comes from the source and is not worked out from the other three. */
    val kcalTenths: Int? = null,
    val proteinMilligrams: Int? = null,
    val carbsMilligrams: Int? = null,
    val fatMilligrams: Int? = null,
) : Serializable {
    /** Turns the values of 100 g into those of [grams]. */
    fun of(grams: Int): Nutrition = parts(grams, of = 100)

    /** For example three halves of a serving, from what is in one or in two of them. */
    fun parts(
        count: Int,
        of: Int,
    ): Nutrition {
        fun Int.part() = ((toLong() * count * 2 + of) / (2 * of)).toInt()
        return Nutrition(
            kcalTenths = kcalTenths?.part(),
            proteinMilligrams = proteinMilligrams?.part(),
            carbsMilligrams = carbsMilligrams?.part(),
            fatMilligrams = fatMilligrams?.part(),
        )
    }

    /** Whether 100 g can have this. Nothing holds more than its own weight, and pure fat has 900 kcal. */
    val fitsIn100Grams: Boolean
        get() {
            val parts = listOfNotNull(proteinMilligrams, carbsMilligrams, fatMilligrams)
            return parts.sum() <= HUNDRED_GRAMS && (kcalTenths ?: 0) <= MOST_KCAL_TENTHS
        }

    private companion object {
        const val HUNDRED_GRAMS = 100_000
        const val MOST_KCAL_TENTHS = 9_020
    }
}

/** What is in all of it together. A value is unknown as soon as one of them has it unknown, or when there are none. */
fun List<Nutrition>.sum(): Nutrition {
    fun sum(value: (Nutrition) -> Int?): Int? = if (isEmpty()) null else sumOf { value(it) ?: return null }
    return Nutrition(
        kcalTenths = sum { it.kcalTenths },
        proteinMilligrams = sum { it.proteinMilligrams },
        carbsMilligrams = sum { it.carbsMilligrams },
        fatMilligrams = sum { it.fatMilligrams },
    )
}

/** A usual amount, such as a katori. */
data class FoodPortion(
    val name: String,
    /** For more than one of them. Often the same word. */
    val plural: String,
    val grams: Int,
)

data class FoodVariant(
    val id: String,
    val form: FoodForm,
    /** Of 100 g. */
    val nutrition: Nutrition,
    /** The usual one comes first. */
    val portions: List<FoodPortion>,
)

data class Food(
    val id: String,
    val name: String,
    /** What else people call it. For the search only. */
    val otherNames: List<String>,
    /** Which kind it is, such as "Whole, not skimmed". */
    val detail: String?,
    val diet: Diet,
    /** At least one, and at most one of each form. */
    val variants: List<FoodVariant>,
    val isOwn: Boolean,
    /** Null for an own food, because nobody was asked. */
    val shopSection: ShopSection? = null,
    /** What to buy for it, such as wheat flour for roti. Null when it is bought as it is. */
    val madeFromId: String? = null,
    /** Null when it is sold by its weight. */
    val soldBy: SoldBy? = null,
)

/** What the user types from a packet. */
data class NewFood(
    val name: String,
    val diet: Diet,
    /** Of 100 g. */
    val nutrition: Nutrition,
)
