package io.github.sameer745288.zorlift.nutrition

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.isTight
import io.github.sameer745288.zorlift.designsystem.spoken
import io.github.sameer745288.zorlift.designsystem.spokenOnChange
import io.github.sameer745288.zorlift.designsystem.spokenOnChangeOf
import io.github.sameer745288.zorlift.domain.food.DailyTargets
import io.github.sameer745288.zorlift.domain.food.Diet
import io.github.sameer745288.zorlift.domain.food.FoodForm
import io.github.sameer745288.zorlift.domain.food.FoodPortion
import io.github.sameer745288.zorlift.domain.food.FoodVariant
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.Nutrition
import io.github.sameer745288.zorlift.short
import io.github.sameer745288.zorlift.wholeNumber

/** Only what is shown is rounded. */
internal fun kcal(tenths: Int): Int = (tenths + 5) / 10

internal fun grams(milligrams: Int): Int = (milligrams + 500) / 1_000

/** For example "465 kcal". */
@Composable
internal fun kcalText(tenths: Int?): String =
    if (tenths == null) {
        stringResource(R.string.kcal_missing)
    } else {
        stringResource(R.string.kcal, wholeNumber(kcal(tenths)))
    }

@Composable
internal fun gramsText(milligrams: Int?): String =
    if (milligrams == null) NO_NUMBER else stringResource(R.string.grams, wholeNumber(grams(milligrams)))

/** For example "43 g protein". */
@Composable
internal fun proteinText(milligrams: Int?): String =
    if (milligrams == null) {
        stringResource(R.string.protein_missing)
    } else {
        stringResource(R.string.grams_protein, wholeNumber(grams(milligrams)))
    }

/** For example "1.75 L". */
@Composable
internal fun litres(millilitres: Int?): String = stringResource(R.string.litres, litreNumber(millilitres ?: 0))

internal fun litreNumber(millilitres: Int): String = millilitres.toBigDecimal().movePointLeft(3).short()

/** In place of a number that is not known. */
internal const val NO_NUMBER = "–"

/** A dash says nothing to somebody who hears the page, so [NO_NUMBER] is read out in words. */
@Composable
internal fun NumberText(
    number: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
) = Text(
    text = number,
    style = style,
    modifier = modifier.spoken(stringResource(R.string.spoken_not_known).takeIf { number == NO_NUMBER }),
)

/** The large number that a page is about. */
@Composable
internal fun BigKcal(
    tenths: Int?,
    unit: String,
    modifier: Modifier = Modifier,
    /** Says the new number while the user changes the amount. */
    isSaidOnChange: Boolean = false,
) = Row(modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(6.dp)) {
    val number = tenths?.let { wholeNumber(kcal(it)) } ?: NO_NUMBER
    val changing = if (isSaidOnChange) Modifier.spokenOnChangeOf(number) else Modifier
    NumberText(number, ZorliftType.bigNumber, Modifier.alignByBaseline().then(changing))
    Text(unit, style = ZorliftType.sub, color = ZorliftTheme.colors.mut, modifier = Modifier.alignByBaseline())
}

/** For example "93 / 130 g". */
@Composable
internal fun EatenOf(
    milligrams: Int?,
    target: Int?,
) {
    if (target == null) {
        NumberText(gramsText(milligrams), LocalTextStyle.current.copy(fontWeight = FontWeight.SemiBold))
        return
    }
    val eaten = milligrams?.let { wholeNumber(grams(it)) }
    // The stroke between the numbers would be read out as one.
    val words = eaten ?: stringResource(R.string.spoken_not_known)
    Row(Modifier.spoken(stringResource(R.string.spoken_of_grams, words, wholeNumber(target)))) {
        Text(eaten ?: NO_NUMBER, fontWeight = FontWeight.SemiBold)
        Text(stringResource(R.string.nutrition_of_grams, wholeNumber(target)), color = ZorliftTheme.colors.mut)
    }
}

/** Next to each other, or below each other when large text needs the width. */
@Composable
internal fun Nutrients(
    nutrition: Nutrition,
    style: TextStyle,
    modifier: Modifier = Modifier,
    targets: DailyTargets? = null,
) {
    val parts =
        listOf(
            Triple(stringResource(R.string.protein), nutrition.proteinMilligrams, targets?.proteinGrams),
            Triple(stringResource(R.string.carbs), nutrition.carbsMilligrams, targets?.carbsGrams),
            Triple(stringResource(R.string.fat), nutrition.fatMilligrams, targets?.fatGrams),
        )
    if (isTight()) {
        Column(modifier, Arrangement.spacedBy(4.dp)) {
            parts.forEach { (name, milligrams, target) ->
                Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, Arrangement.SpaceBetween) {
                    Text(name, color = ZorliftTheme.colors.mut)
                    EatenOf(milligrams, target)
                }
            }
        }
    } else {
        Row(modifier.fillMaxWidth(), Arrangement.spacedBy(Spacing.s)) {
            parts.forEach { (name, milligrams, target) ->
                Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                    NumberText(gramsText(milligrams), style)
                    Text(name.lowercase(), color = ZorliftTheme.colors.mut)
                    target?.let {
                        Text(stringResource(R.string.nutrition_of, wholeNumber(it)), color = ZorliftTheme.colors.mut)
                    }
                }
            }
        }
    }
}

/** For example "2 katori" or "80 g". Only says a portion when the amount is that portion. */
@Composable
internal fun amountText(
    grams: Int,
    portions: List<FoodPortion>,
): String {
    portions.forEach {
        if (grams == it.halfGrams) return stringResource(R.string.food_half, it.name)
        val count = grams / it.grams
        if (grams % it.grams == 0 && count in 1..MOST_PORTIONS) return portionText(it, count)
    }
    return stringResource(R.string.grams, wholeNumber(grams))
}

/** For example "1 katori cooked" or "80 g". */
@Composable
internal fun amountText(
    grams: Int,
    variant: FoodVariant?,
): String {
    val amount = amountText(grams, variant?.portions.orEmpty())
    val form = variant?.form?.label?.let { stringResource(it).lowercase() } ?: return amount
    return stringResource(R.string.food_amount_and_form, amount, form)
}

/** For example "1 katori". */
@Composable
internal fun portionText(
    portion: FoodPortion,
    count: Int,
): String = stringResource(R.string.food_portions, count.toString(), if (count == 1) portion.name else portion.plural)

/** For example "About 1½ katori". Null when it is less than a quarter of one. */
@Composable
internal fun aboutText(
    grams: Int,
    portions: List<FoodPortion>,
): String? {
    val portion = portions.firstOrNull { grams % it.grams == 0 } ?: portions.firstOrNull() ?: return null
    val halves = (4 * grams + portion.grams) / (2 * portion.grams)
    if (halves == 0) return null
    return stringResource(R.string.food_about, halvesText(halves), if (halves <= 2) portion.name else portion.plural)
}

/** For example "1½ servings". */
@Composable
internal fun servingsText(halves: Int): String =
    pluralStringResource(R.plurals.food_servings, if (halves <= 2) 1 else 2, halvesText(halves))

/** For example "1½". */
internal fun halvesText(halves: Int): String =
    (halves / 2).takeIf { it > 0 }?.toString().orEmpty() + if (halves % 2 == 1) "½" else ""

internal val FoodPortion.halfGrams: Int get() = (grams + 1) / 2

private const val MOST_PORTIONS = 20

@get:StringRes
internal val Meal.label: Int
    get() =
        when (this) {
            Meal.BREAKFAST -> R.string.meal_breakfast
            Meal.LUNCH -> R.string.meal_lunch
            Meal.SNACK -> R.string.meal_snack
            Meal.DINNER -> R.string.meal_dinner
        }

@get:StringRes
internal val FoodForm.label: Int?
    get() =
        when (this) {
            FoodForm.RAW -> R.string.food_raw
            FoodForm.COOKED -> R.string.food_cooked
            FoodForm.AS_SOLD -> null
        }

@get:StringRes
internal val Diet.label: Int
    get() =
        when (this) {
            Diet.VEG -> R.string.diet_veg
            Diet.EGG -> R.string.diet_egg
            Diet.NON_VEG -> R.string.diet_non_veg
        }

@get:StringRes
internal val Diet.description: Int
    get() =
        when (this) {
            Diet.VEG -> R.string.diet_vegetarian
            Diet.EGG -> R.string.diet_contains_egg
            Diet.NON_VEG -> R.string.diet_non_vegetarian
        }

/** The square with a dot that is on every packet in India. It keeps its white ground in the dark. */
@Composable
internal fun DietMark(
    diet: Diet,
    modifier: Modifier = Modifier,
    /** Not when the words are next to it. */
    isSpoken: Boolean = true,
) {
    val color =
        when (diet) {
            Diet.VEG -> Color(0xFF2F7D32)
            Diet.EGG -> Color(0xFFC98A00)
            Diet.NON_VEG -> Color(0xFFA8432F)
        }
    val words = stringResource(diet.description)
    val shape = RoundedCornerShape(4.dp)
    Box(
        modifier =
            modifier
                .size(16.dp)
                .background(Color.White, shape)
                .border(2.dp, color, shape)
                .semantics {
                    if (isSpoken) contentDescription = words
                    // Drawn before the name of a food, but heard after it.
                    traversalIndex = 1f
                },
        contentAlignment = Alignment.Center,
    ) { Box(Modifier.size(6.dp).background(color, CircleShape)) }
}

/** The mark with its meaning next to it. */
@Composable
internal fun DietLabel(diet: Diet) =
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DietMark(diet, isSpoken = false)
        Text(stringResource(diet.description))
    }
