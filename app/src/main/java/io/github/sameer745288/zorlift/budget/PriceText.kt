package io.github.sameer745288.zorlift.budget

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.FoodPortion
import io.github.sameer745288.zorlift.domain.food.FoodPrice
import io.github.sameer745288.zorlift.domain.food.SaleUnit
import io.github.sameer745288.zorlift.history.currentLocale
import io.github.sameer745288.zorlift.history.format
import io.github.sameer745288.zorlift.wholeNumber
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.LocalDate

/** For example "₹3,600". */
@Composable
internal fun wholeRupees(rupees: Int): String = stringResource(R.string.rupees, wholeNumber(rupees))

/** For example "₹41". Something small is not free, so that is "under ₹1". */
@Composable
internal fun rupeesText(paise: Int): String =
    if (paise in 1..<PAISE) stringResource(R.string.rupees_under_one) else wholeRupees(paise.toRupees())

/** For example "₹28.50" or "₹75". */
@Composable
internal fun exactRupees(paise: Int): String {
    if (paise % PAISE == 0) return wholeRupees(paise / PAISE)
    val number = NumberFormat.getInstance(currentLocale())
    number.minimumFractionDigits = 2
    number.maximumFractionDigits = 2
    return stringResource(R.string.rupees, number.format(paise.toBigDecimal().movePointLeft(2)))
}

internal fun Int.toRupees(): Int = toBigDecimal().movePointLeft(2).setScale(0, RoundingMode.HALF_UP).toInt()

/** The way the user typed it, for example "₹72 a dozen" or "₹80 for 200 g". */
@Composable
internal fun priceText(
    price: FoodPrice,
    food: Food,
): String =
    when {
        price.unit == SaleUnit.PORTION && price.amount == DOZEN -> {
            stringResource(R.string.price_a_dozen, exactRupees(price.paise))
        }

        price.amount == price.unit.one -> {
            unitPriceText(price.paise, price.unit, food)
        }

        else -> {
            val amount = saleAmountText(price.amount, price.unit, food)
            stringResource(R.string.price_for, exactRupees(price.paise), amount)
        }
    }

/** For example "₹150 a kg", "₹58 a litre" or "₹7 an egg". Only small prices need their paise. */
@Composable
internal fun unitPriceText(
    paise: Int,
    unit: SaleUnit,
    food: Food,
): String {
    val rupees = if (paise < 10 * PAISE) exactRupees(paise) else wholeRupees(paise.toRupees())
    return when (unit) {
        SaleUnit.WEIGHT -> {
            stringResource(R.string.price_a_kilo, rupees)
        }

        SaleUnit.LITRE -> {
            stringResource(R.string.price_a_litre, rupees)
        }

        SaleUnit.PORTION -> {
            val piece = food.piece?.name ?: pluralStringResource(R.plurals.price_pieces, 1)
            stringResource(if (piece.first() in "aeiou") R.string.price_an else R.string.price_a, rupees, piece)
        }
    }
}

/** For example "500 g", "1 litre" or "6 eggs". */
@Composable
internal fun saleAmountText(
    amount: Int,
    unit: SaleUnit,
    food: Food,
): String {
    val isWhole = amount % unit.one == 0
    val number = wholeNumber(amount)
    return when (unit) {
        SaleUnit.WEIGHT -> {
            if (isWhole) stringResource(R.string.kilos, wholeNumber(amount / unit.one)) else gramsText(number)
        }

        SaleUnit.LITRE -> {
            val litres = amount / unit.one
            if (isWhole) {
                pluralStringResource(R.plurals.litres, litres, wholeNumber(litres))
            } else {
                stringResource(R.string.millilitres, number)
            }
        }

        SaleUnit.PORTION -> {
            stringResource(R.string.food_portions, number, pieceText(food, amount))
        }
    }
}

@Composable
private fun gramsText(number: String): String = stringResource(R.string.grams, number)

/** For example "eggs", or "pieces" when the food only comes in sizes. */
@Composable
internal fun pieceText(
    food: Food,
    count: Int,
): String {
    val piece = food.piece ?: return pluralStringResource(R.plurals.price_pieces, count)
    return if (count == 1) piece.name else piece.plural
}

private val Food.piece: FoodPortion?
    get() =
        variants
            .firstNotNullOfOrNull { it.portions.firstOrNull() }
            ?.takeIf { it.name !in Sizes }

/** For example "12 November", "12 November 2025" or "today". */
@Composable
internal fun sinceText(
    since: LocalDate,
    today: LocalDate,
): String =
    if (since == today) {
        stringResource(R.string.price_today)
    } else {
        since.format(if (since.year == today.year) "dMMMM" else "dMMMMyyyy", currentLocale())
    }

/** How much of the unit has the price that people compare. */
private val SaleUnit.one: Int get() = if (this == SaleUnit.PORTION) 1 else 1_000

internal val Sizes = setOf("small", "medium", "large")
internal const val DOZEN = 12
internal const val PAISE = 100
