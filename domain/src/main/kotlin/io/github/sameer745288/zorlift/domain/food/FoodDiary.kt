package io.github.sameer745288.zorlift.domain.food

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/** Stored by name. */
enum class Meal {
    BREAKFAST,
    LUNCH,
    SNACK,
    DINNER,
    ;

    companion object {
        /** A first guess that the user can change. */
        fun at(time: LocalTime): Meal =
            when (time.hour) {
                in 4..10 -> BREAKFAST
                in 11..15 -> LUNCH
                in 16..18 -> SNACK
                else -> DINNER
            }

        /** What a plan for the rest of the day begins with. Nobody plans a dinner for the middle of the night. */
        fun stillToComeAt(time: LocalTime): Meal = if (time.hour < 4) BREAKFAST else at(time)
    }
}

/** What was eaten, and how much of it. */
sealed interface Eaten {
    data class OfFood(
        /** Null when it is no food of the list. */
        val variantId: String?,
        val grams: Int,
    ) : Eaten

    data class OfRecipe(
        val recipeId: String,
        val halfServings: Int,
    ) : Eaten
}

/** Something that was eaten. It keeps its own values, so a correction of a food never changes an old day. */
data class FoodEntry(
    val id: String,
    /** The date the user saw. */
    val date: LocalDate,
    val eatenAt: Instant,
    val meal: Meal,
    val name: String,
    val eaten: Eaten,
    /** Of all of it together. */
    val nutrition: Nutrition,
    /** Null when it was not eaten as planned. */
    val plannedMealId: String? = null,
    /** What it cost on that day. Null when nobody knows. */
    val paise: Int? = null,
)

/** A sum that knows how many foods it had to leave out. */
data class FoodTotal(
    /** Of what is known. A value is null when none of the foods has it, and 0 when there are no foods. */
    val nutrition: Nutrition,
    val withoutKcal: Int,
    val withoutProtein: Int,
    val withoutCarbs: Int,
    val withoutFat: Int,
)

fun Collection<FoodEntry>.total(): FoodTotal = map { it.nutrition }.total()

@JvmName("totalOfNutrition")
fun Collection<Nutrition>.total(): FoodTotal {
    fun sum(value: (Nutrition) -> Int?): Int? {
        val known = mapNotNull { value(it) }
        return if (known.isEmpty() && isNotEmpty()) null else known.sum()
    }

    fun without(value: (Nutrition) -> Int?) = count { value(it) == null }
    return FoodTotal(
        nutrition =
            Nutrition(
                kcalTenths = sum { it.kcalTenths },
                proteinMilligrams = sum { it.proteinMilligrams },
                carbsMilligrams = sum { it.carbsMilligrams },
                fatMilligrams = sum { it.fatMilligrams },
            ),
        withoutKcal = without { it.kcalTenths },
        withoutProtein = without { it.proteinMilligrams },
        withoutCarbs = without { it.carbsMilligrams },
        withoutFat = without { it.fatMilligrams },
    )
}
