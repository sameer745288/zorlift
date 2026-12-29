package io.github.sameer745288.zorlift.domain.food

import io.github.sameer745288.zorlift.domain.settings.Goal
import java.io.Serializable
import java.time.LocalDate

/** Mifflin and St Jeor measured men and women, and [MIDDLE] is halfway. Stored by name. */
enum class Formula(
    /** In kcal. */
    internal val constant: Int,
    /** Less than this is something to plan with a doctor. Also for numbers that the user types. */
    val lowestKcal: Int,
) {
    MAN(constant = 5, lowestKcal = 1_500),
    WOMAN(constant = -161, lowestKcal = 1_200),
    MIDDLE(constant = -78, lowestKcal = 1_200),
}

/** How much the user moves apart from workouts. Stored by name. */
enum class UsualDay(
    /** How many times the calories at rest, in hundredths. */
    internal val hundredths: Int,
) {
    SITTING(140),
    ON_FEET(160),
    HEAVY_WORK(180),
}

/** Kept with the day of the answer. So it goes up by itself, and never too early. */
data class Age(
    val years: Int,
    val on: LocalDate,
) : Serializable {
    fun yearsOn(today: LocalDate): Int = years + on.until(today).years.coerceAtLeast(0)
}

/** Null is what the user did not say. */
data class BodyAnswers(
    val heightMillimetres: Int? = null,
    val age: Age? = null,
    val formula: Formula? = null,
    val day: UsualDay? = null,
    val workoutsAWeek: Int? = null,
) : Serializable {
    companion object {
        /** What can be right for a grown-up. */
        val WeightGrams = 25_000..350_000
        val HeightMillimetres = 1_000..2_500
        val AgeYears = 1..120
        val WorkoutsAWeek = 0..14
    }
}

/** Everything that the targets are worked out from. */
data class TargetInput(
    val weightGrams: Int,
    val heightMillimetres: Int,
    val ageYears: Int,
    val formula: Formula,
    val day: UsualDay,
    val workoutsAWeek: Int,
    /** Null when the user did not say. */
    val goal: Goal?,
)

/** The targets with every step on the way, because the user sees how they are worked out. */
data class WorkedOutTargets(
    val targets: DailyTargets,
    val kcalAtRest: Int,
    /** How many times [kcalAtRest] the user needs, in hundredths. */
    val dayHundredths: Int,
    /** Keeps the weight as it is. */
    val kcalNeeded: Int,
    /** What the goal would give. The target is never under the lowest of the [Formula]. */
    val kcalForGoal: Int,
    val goal: Goal?,
    /** The goal is to lose fat, but the weight is already low for the height. */
    val isAlreadyLight: Boolean,
    /** In tenths of a gram for each kilogram. */
    val proteinTenths: Int,
    /** Null when the whole weight counts for protein. */
    val proteinWeightGrams: Int?,
) {
    /** The percentage would have taken away more than [MOST_LESS_KCAL]. */
    val isLessByMost: Boolean get() = kcalNeeded * LESS_FOR_FAT_PERCENT / 100 > MOST_LESS_KCAL
}

/** The rules and their sources are in the drawing of the daily targets. */
fun TargetInput.workOut(): WorkedOutTargets {
    // In thousandths of a kcal, so that nothing is rounded before the end.
    val atRest = 10L * weightGrams + 625L * heightMillimetres - 5_000L * ageYears + 1_000L * formula.constant
    val hundredths = day.hundredths + HUNDREDTHS_A_WORKOUT * workoutsAWeek
    val needed = atRest * hundredths / 100
    val isLight = weightGrams * 10_000L < LIGHT_BMI_TENTHS * heightMillimetres * heightMillimetres
    val isAlreadyLight = goal == Goal.LOSE_FAT && isLight
    val forGoal =
        when {
            goal == Goal.BUILD_MUSCLE -> needed * (100 + MORE_FOR_MUSCLE_PERCENT) / 100
            goal == Goal.LOSE_FAT && !isAlreadyLight -> needed - lessForFat(needed)
            else -> needed
        }
    val kcal = forGoal.roundedTo(KCAL_ROUNDING, unit = 1_000).coerceAtLeast(formula.lowestKcal)
    val heaviest = HEAVY_BMI * heightMillimetres * heightMillimetres / 1_000
    val proteinTenths = if (goal == null || goal == Goal.STAY_ACTIVE) 14 else 16
    return WorkedOutTargets(
        targets =
            DailyTargets(
                kcal = kcal,
                proteinGrams = (minOf(weightGrams.toLong(), heaviest) * proteinTenths).roundedTo(50_000, unit = 10_000),
                // A quarter of the calories, at nine for each gram.
                fatGrams = kcal.toLong().roundedTo(DailyTargets.GRAMS_STEP * 36, unit = 36),
                waterMillilitres = FIRST_WATER_MILLILITRES,
            ),
        kcalAtRest = atRest.roundedTo(10_000, unit = 1_000),
        dayHundredths = hundredths,
        kcalNeeded = needed.roundedTo(KCAL_ROUNDING, unit = 1_000),
        kcalForGoal = forGoal.roundedTo(KCAL_ROUNDING, unit = 1_000),
        goal = goal,
        isAlreadyLight = isAlreadyLight,
        proteinTenths = proteinTenths,
        proteinWeightGrams = heaviest.toInt().takeIf { it < weightGrams },
    )
}

/** In thousandths of a kcal. */
private fun lessForFat(needed: Long) = minOf(needed * LESS_FOR_FAT_PERCENT / 100, MOST_LESS_KCAL * 1_000L)

const val MORE_FOR_MUSCLE_PERCENT = 10
const val LESS_FOR_FAT_PERCENT = 15
const val MOST_LESS_KCAL = 500

private const val HUNDREDTHS_A_WORKOUT = 2
private const val FIRST_WATER_MILLILITRES = 2_000

/** To 50 kcal. */
private const val KCAL_ROUNDING = 50_000

/** Under a BMI of 18.5 nobody should lose weight. */
private const val LIGHT_BMI_TENTHS = 185L

/** Above this, more weight does not ask for more protein. */
private const val HEAVY_BMI = 30L
