package io.github.sameer745288.zorlift.domain.food

/** A food of the list, as the user had it the last time. */
data class UsualFood(
    val variantId: String,
    val grams: Int,
)

/** What is eaten most often comes first, and of those what was eaten last. Expects the oldest entry first. */
fun List<FoodEntry>.usualFoods(): List<UsualFood> =
    asReversed()
        .mapNotNull { entry -> entry.variantId?.let { UsualFood(it, entry.grams) } }
        .groupBy { it.variantId }
        .values
        .sortedByDescending { it.size }
        .map { it.first() }
