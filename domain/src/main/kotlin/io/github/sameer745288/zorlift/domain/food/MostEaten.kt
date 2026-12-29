package io.github.sameer745288.zorlift.domain.food

/**
 * What is eaten most often comes first, and of those what was eaten last. Each comes with the amount of the last time.
 * Expects the oldest entry first.
 */
fun List<FoodEntry>.mostEaten(): List<Eaten> =
    asReversed()
        .map { it.eaten }
        .filterNot { it is Eaten.OfFood && it.variantId == null }
        .groupBy { if (it is Eaten.OfFood) it.copy(grams = 0) else (it as Eaten.OfRecipe).copy(halfServings = 0) }
        .values
        .sortedByDescending { it.size }
        .map { it.first() }
