package io.github.sameer745288.zorlift.domain.food

import java.io.Serializable
import java.time.LocalDate

/** What the user wants to eat and drink in a day. Null is what they did not set. */
data class DailyTargets(
    val kcal: Int? = null,
    val proteinGrams: Int? = null,
    val fatGrams: Int? = null,
    val waterMillilitres: Int? = null,
) : Serializable {
    /** They fill up the calories that protein and fat leave. Null while one of the three is missing. */
    val carbsGrams: Int?
        get() {
            val left = (kcal ?: return null) - (kcalOfProteinAndFat ?: return null)
            return left.coerceAtLeast(0).toLong().roundedTo(CARBS_STEP * KCAL_A_GRAM, unit = KCAL_A_GRAM)
        }

    private val kcalOfProteinAndFat: Int?
        get() {
            val protein = proteinGrams ?: return null
            return protein * KCAL_A_GRAM + (fatGrams ?: return null) * KCAL_A_GRAM_OF_FAT
        }

    /** Then the three can never be reached together. */
    val isOverfull: Boolean get() = kcal != null && (kcalOfProteinAndFat ?: 0) > kcal

    val isEmpty: Boolean get() = this == DailyTargets()

    companion object {
        /** Nobody is told to stay under a number while they are growing. */
        const val LOWEST_AGE = 18

        const val KCAL_STEP = 50
        const val GRAMS_STEP = 5
        const val WATER_STEP = 250

        /** For a number that the user types. The lowest calories depend on the [Formula]. */
        const val MOST_KCAL = 10_000
        val Grams = GRAMS_STEP..1_000
        val Water = WATER_STEP..10_000
    }
}

/** The targets from one day on, until the next ones. */
data class DatedTargets(
    val since: LocalDate,
    val targets: DailyTargets,
)

/** What the user wanted on that day. Null before the first targets. Expects the oldest first. */
fun List<DatedTargets>.on(date: LocalDate): DailyTargets? =
    lastOrNull { it.since <= date }?.targets?.takeUnless { it.isEmpty }

private const val CARBS_STEP = 5
private const val KCAL_A_GRAM = 4
private const val KCAL_A_GRAM_OF_FAT = 9

/** The nearest multiple of [step], divided by [unit]. */
internal fun Long.roundedTo(
    step: Int,
    unit: Int = 1,
): Int = (Math.floorDiv(this * 2 + step, step * 2L) * step / unit).toInt()
