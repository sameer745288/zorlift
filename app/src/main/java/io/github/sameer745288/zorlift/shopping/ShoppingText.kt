package io.github.sameer745288.zorlift.shopping

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.isTight
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.FoodForm
import io.github.sameer745288.zorlift.domain.food.MadeFood
import io.github.sameer745288.zorlift.domain.food.ShopSection
import io.github.sameer745288.zorlift.domain.food.ShoppingItem
import io.github.sameer745288.zorlift.nutrition.amountText
import io.github.sameer745288.zorlift.nutrition.servingsText
import io.github.sameer745288.zorlift.recipe.ingredientText
import io.github.sameer745288.zorlift.wholeNumber

/** Where it stands in the shop, in the order of the list. */
internal enum class ShoppingGroup(
    @StringRes val label: Int,
    /** Whether it leaves the kitchen on its own. */
    val isFresh: Boolean,
) {
    FRESH(R.string.shopping_fresh, isFresh = true),
    CHILLED(R.string.shopping_chilled, isFresh = true),
    REST(R.string.shopping_rest, isFresh = false),
}

/** Nobody is asked where to find an own food. */
internal val Food.group: ShoppingGroup
    get() =
        when (shopSection) {
            ShopSection.VEGETABLES_AND_FRUIT -> ShoppingGroup.FRESH
            ShopSection.DAIRY_EGGS_AND_MEAT -> ShoppingGroup.CHILLED
            ShopSection.DRY_GOODS, null -> ShoppingGroup.REST
        }

/** With the hint at the other end, or below the title when large text needs the width. */
@Composable
internal fun SectionTitle(
    text: String,
    hint: String? = null,
) {
    val space = Modifier.fillMaxWidth().padding(top = Spacing.screenEdge, bottom = Spacing.s)
    val title: @Composable (Modifier) -> Unit = {
        Text(text, style = ZorliftType.section, modifier = it.semantics { heading() })
    }
    val quiet = ZorliftTheme.colors.mut
    if (isTight()) {
        Column(space) {
            title(Modifier)
            hint?.let { Text(it, color = quiet) }
        }
    } else {
        Row(space, Arrangement.spacedBy(Spacing.m)) {
            title(Modifier.weight(1f).alignByBaseline())
            hint?.let { Text(it, color = quiet, modifier = Modifier.alignByBaseline()) }
        }
    }
}

/** For example "7 servings". */
@Composable
internal fun shoppingServingsText(halves: Int): String =
    if (halves == 0) pluralStringResource(R.plurals.food_servings, 0, "0") else servingsText(halves)

@Composable
internal fun itemWeight(grams: Int): String = stringResource(R.string.grams, wholeNumber(grams))

/** For example "210 g, 2 medium". */
@Composable
internal fun itemAmount(
    grams: Int,
    item: ShoppingItem,
): String = ingredientText(grams, item.variant)

/** For example "For 7 roti". Null when there is nothing to say about it. */
@Composable
internal fun itemNote(item: ShoppingItem): String? {
    val made = item.madeInto.map { madeText(it) }.joinToString()
    val notes =
        listOfNotNull(
            when {
                made.isEmpty() -> null
                item.isOnlyForThat -> stringResource(R.string.shopping_only_for, made)
                else -> stringResource(R.string.shopping_also_for, made)
            },
            stringResource(R.string.shopping_added).takeIf { item.isAdded && item.grams == null },
            stringResource(R.string.shopping_runs_low).takeIf { item.isRunningLow },
        )
    return notes.takeIf { it.isNotEmpty() }?.joinToString()
}

/** For example "7 roti", "1 katori dal" or "2 katori cooked rice". */
@Composable
private fun madeText(made: MadeFood): String {
    val name = made.food.name.lowercase()
    val pieces =
        made.variant.portions
            .firstOrNull()
            ?.takeIf { it.name == USUAL_SIZE || it.name == name }
            ?.takeIf { made.grams % it.grams == 0 }
    if (pieces != null) return stringResource(R.string.food_portions, (made.grams / pieces.grams).toString(), name)
    val whole = if (made.variant.form == FoodForm.COOKED) stringResource(R.string.shopping_cooked, name) else name
    val amount = amountText(made.grams, made.variant.portions).replaceFirstChar { it.lowercase() }
    return stringResource(R.string.food_portions, amount, whole)
}

/** What USDA calls a piece that is neither small nor large. People just count those. */
private const val USUAL_SIZE = "medium"
