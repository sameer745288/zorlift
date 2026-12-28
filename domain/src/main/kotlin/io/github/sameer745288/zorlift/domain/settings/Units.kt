package io.github.sameer745288.zorlift.domain.settings

import java.math.BigDecimal
import java.math.RoundingMode

/** What the user sees. The database keeps grams and millimetres, so changing a unit never changes what was logged. */
data class Units(
    val weights: WeightUnit = WeightUnit.KILOGRAMS,
    val plates: WeightUnit = WeightUnit.KILOGRAMS,
    val lengths: LengthUnit = LengthUnit.CENTIMETRES,
)

/**
 * The bar, the plates and the steps are in hundredths of the unit. In whole grams a pound is not exact, so two plates
 * of 45 pounds would weigh a gram more than what is left for them.
 */
enum class WeightUnit(
    grams: String,
    /** One tap on "more" while training. */
    val step: Int,
    val bodyStep: Int,
    val bar: Int,
    /** Plates a gym usually has, heaviest first. */
    val plates: List<Int>,
    /** What a lift can go up by. Dumbbells and machines often have larger steps than a bar. */
    val progressSteps: List<Int>,
) {
    KILOGRAMS(
        grams = "1000",
        step = 250,
        bodyStep = 10,
        bar = 2_000,
        plates = listOf(2_500, 2_000, 1_500, 1_000, 500, 250, 125),
        progressSteps = listOf(50, 100, 125, 200, 250, 300, 400, 500, 750, 1_000, 1_500, 2_000),
    ),
    POUNDS(
        grams = "453.59237",
        step = 500,
        bodyStep = 20,
        bar = 4_500,
        plates = listOf(4_500, 3_500, 2_500, 1_000, 500, 250),
        progressSteps = listOf(100, 200, 250, 500, 750, 1_000, 1_500, 2_000, 2_500, 4_500),
    ),
    ;

    private val gramsEach = BigDecimal(grams)

    val barGrams: Int get() = grams(bar)

    fun hundredths(grams: Int): Int = numberOf(grams.toLong(), decimals = 2).unscaledValue().toInt()

    fun grams(hundredths: Int): Int = grams(BigDecimal.valueOf(hundredths.toLong(), 2))

    /** For a number that the user typed. */
    fun grams(number: BigDecimal): Int = (number * gramsEach).setScale(0, RoundingMode.HALF_UP).toInt()

    fun numberOf(
        grams: Long,
        decimals: Int,
    ): BigDecimal = grams.toBigDecimal().divide(gramsEach, decimals, RoundingMode.HALF_UP)

    /** Goes from the number that the user sees, so that what they see is always round. */
    fun add(
        hundredths: Int,
        toGrams: Int,
    ): Int = grams(hundredths(toGrams) + hundredths)
}

/** One decimal is as fine as a tape measure. */
enum class LengthUnit(
    millimetres: String,
    /** In tenths of the unit. */
    val step: Int,
) {
    CENTIMETRES(millimetres = "10", step = 5),
    INCHES(millimetres = "25.4", step = 2),
    ;

    private val millimetresEach = BigDecimal(millimetres)

    fun millimetres(number: BigDecimal): Int = (number * millimetresEach).setScale(0, RoundingMode.HALF_UP).toInt()

    fun numberOf(millimetres: Int): BigDecimal =
        millimetres.toBigDecimal().divide(millimetresEach, 1, RoundingMode.HALF_UP)

    fun add(
        tenths: Int,
        toMillimetres: Int,
    ): Int = millimetres(numberOf(toMillimetres) + BigDecimal.valueOf(tenths.toLong(), 1))
}
