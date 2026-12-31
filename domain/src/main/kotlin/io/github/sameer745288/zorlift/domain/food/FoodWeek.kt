package io.github.sameer745288.zorlift.domain.food

import java.time.LocalDate

data class FoodDay(
    val date: LocalDate,
    /** Null when nothing was logged. That is not the same as eating nothing. */
    val total: FoodTotal?,
    /** Those of that day. Null when there were none. */
    val targets: DailyTargets?,
    val hadWorkout: Boolean,
) {
    /** Null when nobody can tell, for example because a food has no protein value. */
    val hitProtein: Boolean?
        get() {
            val target = targets?.proteinGrams ?: return null
            val eaten = total?.nutrition?.proteinMilligrams ?: return null
            return when {
                eaten >= target * ENOUGH_PER_GRAM -> true
                total.withoutProtein == 0 -> false
                else -> null
            }
        }
}

/** The last seven full days. Today is not over yet, so it is not one of them. */
data class FoodWeek(
    /** The oldest comes first. */
    val days: List<FoodDay>,
    /** Of everything in it. */
    val total: FoodTotal,
) {
    val daysWithout: Int get() = days.count { it.total == null }

    /** A day, of the days with food. Null when no food has the value. */
    val kcalTenths: Int? get() = average { it.kcalTenths }
    val proteinMilligrams: Int? get() = average { it.proteinMilligrams }

    /** The latest ones, when they changed during the week. */
    val targets: DailyTargets? get() = days.last().targets

    val protein: ProteinNews?
        get() {
            val missed = days.filter { it.hitProtein == false }
            val hit = days.count { it.hitProtein == true }
            if (missed.size + hit < FEWEST_DAYS) return null
            if (missed.isEmpty()) {
                val hasUnknown = days.any { it.total != null && it.hitProtein == null }
                return if (hasUnknown) null else ProteinNews.Reached(hit)
            }
            val short =
                missed.sumOf { day ->
                    val target = checkNotNull(day.targets?.proteinGrams) * MILLIGRAMS
                    (target - checkNotNull(day.total?.nutrition?.proteinMilligrams)).toLong()
                } / missed.size
            return ProteinNews.Short(
                days = missed.map { it.date },
                grams = (short.roundedTo(GRAMS_STEP * MILLIGRAMS) / MILLIGRAMS).coerceAtLeast(GRAMS_STEP),
                onlyOnRestDays =
                    missed.size > 1 && missed.none { it.hadWorkout } &&
                        days.any { it.hadWorkout && it.hitProtein == true },
            )
        }

    private fun average(value: (Nutrition) -> Int?): Int? =
        days
            .mapNotNull { day -> day.total?.let { value(it.nutrition) } }
            .takeIf { it.isNotEmpty() }
            ?.average()
            ?.toInt()
}

sealed interface ProteinNews {
    /** Every day with food had enough. */
    data class Reached(
        val days: Int,
    ) : ProteinNews

    data class Short(
        val days: List<LocalDate>,
        /** What was missing on one of these days, rounded because no single day has to be exactly that. */
        val grams: Int,
        val onlyOnRestDays: Boolean,
    ) : ProteinNews
}

fun foodWeek(
    today: LocalDate,
    entries: List<FoodEntry>,
    targets: List<DatedTargets>,
    /** The dates of finished workouts. */
    workouts: Set<LocalDate>,
): FoodWeek {
    val dates = (DAYS downTo 1L).map { today.minusDays(it) }
    val byDate = entries.filter { it.date in dates }.groupBy { it.date }
    return FoodWeek(
        days = dates.map { FoodDay(it, byDate[it]?.total(), targets.on(it), hadWorkout = it in workouts) },
        total = byDate.values.flatten().total(),
    )
}

/** What was eaten on the days that had a budget. */
data class FoodSpending(
    val spent: CostTotal,
    val limitRupees: Int,
    val days: Int,
)

/** Of the same days as the [foodWeek], without those on which nothing was logged. Null when nobody knows. */
fun foodSpending(
    today: LocalDate,
    entries: List<FoodEntry>,
    budgets: List<DatedBudget>,
): FoodSpending? {
    val dates = (DAYS downTo 1L).map { today.minusDays(it) }
    val limits = dates.mapNotNull { date -> budgets.on(date)?.rupeesADay?.let { date to it } }.toMap()
    val eaten = entries.filter { it.date in limits }.groupBy { it.date }
    if (eaten.isEmpty()) return null
    return FoodSpending(
        spent =
            eaten.values
                .flatten()
                .map { it.paise }
                .totalCost(),
        limitRupees = eaten.keys.sumOf { limits.getValue(it) },
        days = eaten.size,
    ).takeUnless { it.spent.isUnknown }
}

private const val DAYS = 7L

/** Fewer say nothing about a week. */
private const val FEWEST_DAYS = 3

/** 95% of a target counts as reached, in milligrams for each gram of it. */
private const val ENOUGH_PER_GRAM = 950
private const val MILLIGRAMS = 1_000
private const val GRAMS_STEP = 5
