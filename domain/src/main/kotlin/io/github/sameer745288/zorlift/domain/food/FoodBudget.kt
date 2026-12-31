package io.github.sameer745288.zorlift.domain.food

import java.time.LocalDate

/** What the user eats, and what they can spend on it. */
data class FoodBudget(
    /** Null without a limit. */
    val rupeesAMonth: Int? = null,
    val diet: DietFilter = DietFilter.VEGETARIAN,
) {
    /** A month counts as 30 days, so that every day has the same. */
    val rupeesADay: Int? get() = rupeesAMonth?.dividedBy(DAYS_A_MONTH)

    companion object {
        /** Ten rupees a day. */
        const val STEP = 300
        const val DAYS_A_MONTH = 30

        /** A lakh, so that a typing mistake can not overflow a sum. */
        const val MOST_RUPEES = 100_000
    }
}

/** The budget from one day on, until the next one. */
data class DatedBudget(
    val since: LocalDate,
    val budget: FoodBudget,
)

/** What the user could spend on that day. Null before the first budget. Expects the oldest first. */
@JvmName("budgetOn")
fun List<DatedBudget>.on(date: LocalDate): FoodBudget? = lastOrNull { it.since <= date }?.budget
