package io.github.sameer745288.zorlift.budget

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.NumberInput
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.PlainButton
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.SmallCardButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.UndoBar
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftChip
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.food.FoodForm
import io.github.sameer745288.zorlift.domain.food.SaleUnit
import io.github.sameer745288.zorlift.nutrition.NumberRow
import io.github.sameer745288.zorlift.nutrition.PageText
import io.github.sameer745288.zorlift.nutrition.PageTitle
import io.github.sameer745288.zorlift.nutrition.RowCard
import io.github.sameer745288.zorlift.nutrition.SaveFailed
import io.github.sameer745288.zorlift.routine.EditorPage
import io.github.sameer745288.zorlift.short
import java.math.RoundingMode

/** What the user paid for one food. */
@Composable
fun PriceScreen(
    foodId: String,
    onClose: () -> Unit,
    /** Goes on with the next food that has no price yet. */
    onNext: (foodId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PriceViewModel =
        hiltViewModel<PriceViewModel, PriceViewModel.Factory>(creationCallback = { it.create(foodId) }),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val saved by viewModel.saved.collectAsStateWithLifecycle()
    LaunchedEffect(saved) { saved?.let { it.nextFoodId?.let(onNext) ?: onClose() } }
    Surface(modifier.fillMaxSize()) {
        val current = state ?: return@Surface
        EditorPage(
            onBack = onClose,
            action = {
                if (current.before != null) {
                    SmallCardButton(stringResource(R.string.price_remove), viewModel::remove)
                }
            },
            button = {
                if (current.isRemoved) {
                    UndoBar(
                        text = stringResource(R.string.price_removed),
                        undo = stringResource(R.string.undo),
                        onUndo = viewModel::undo,
                        onGone = viewModel::forgetRemoved,
                    )
                }
                SaveButtons(current, viewModel::save)
            },
        ) {
            PageTitle(current.food.name)
            PageText(stringResource(R.string.price_question))
            // Without the old price the fields start empty, and Undo fills them again.
            key(current.before) { Amounts(current, viewModel) }
            current.price?.let { UnitPrice(current, it.paisePerUnit) }
            Text(
                text = whenText(current),
                color = ZorliftTheme.colors.mut,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = Spacing.m),
            )
        }
    }
}

@Composable
private fun SaveButtons(
    state: PriceState,
    onSave: (goesOn: Boolean) -> Unit,
) {
    if (state.saveFailed) SaveFailed()
    val missing =
        when {
            state.price != null -> null
            state.draft.paise.let { it == null || it == 0 } -> R.string.price_needs_paid
            else -> R.string.price_needs_amount
        }
    val save = stringResource(R.string.price_save)
    val next = state.next?.name?.takeIf { missing == null }
    StrongButton(
        text =
            when {
                missing != null -> stringResource(missing)
                next != null -> stringResource(R.string.price_save_and_next, next.lowercase())
                else -> save
            },
        onClick = { onSave(next != null) },
        enabled = missing == null,
        large = true,
        modifier = Modifier.fillMaxWidth(),
    )
    if (next != null) PlainButton(save, { onSave(false) }, Modifier.fillMaxWidth())
}

@Composable
private fun Amounts(
    state: PriceState,
    viewModel: PriceViewModel,
) = Column {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (state.before == null && state.draft.paise == null) focus.requestFocus() }
    RupeeInput(
        initial =
            state.draft.paise
                ?.toBigDecimal()
                ?.movePointLeft(2)
                ?.short()
                .orEmpty(),
        label = stringResource(R.string.price_paid),
        onTyped = { viewModel.changePaid(it.toPaise()) },
        decimals = 2,
        modifier = Modifier.padding(top = Spacing.m).focusRequester(focus),
    )
    Text(
        text = stringResource(R.string.price_for_how_much),
        style = ZorliftType.section,
        modifier = Modifier.padding(top = Spacing.xl, bottom = Spacing.s).semantics { heading() },
    )
    FlowRow(
        modifier = Modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        state.unit.usualAmounts.forEach { amount ->
            TickChip(
                text = saleAmountText(amount, state.unit, state.food),
                isSelected = !state.draft.isOther && state.draft.amount == amount,
                onClick = { viewModel.choose(amount) },
            )
        }
        TickChip(stringResource(R.string.price_other), state.draft.isOther, viewModel::chooseOther)
    }
    if (state.draft.isOther) {
        RowCard(Modifier.padding(top = Spacing.m)) {
            NumberRow(
                name = stringResource(R.string.price_amount),
                initial =
                    state.draft.amount
                        ?.toString()
                        .orEmpty(),
                unit =
                    when (state.unit) {
                        SaleUnit.WEIGHT -> stringResource(R.string.unit_g)
                        SaleUnit.LITRE -> stringResource(R.string.unit_ml)
                        SaleUnit.PORTION -> pieceText(state.food, count = 2)
                    },
                onTyped = { viewModel.typeAmount(it.toIntOrNull()) },
                isLast = true,
            )
        }
    }
}

/** Chosen ones have a tick, as their colour alone does not say it to everyone. */
@Composable
internal fun TickChip(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    role: Role = Role.RadioButton,
) = ZorliftChip(
    text = text,
    selected = isSelected,
    onClick = onClick,
    modifier = modifier,
    role = role,
    icon = if (isSelected) ({ Tick() }) else null,
)

@Composable
private fun Tick() = Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(16.dp))

/** A large amount of money in a white box. */
@Composable
internal fun RupeeInput(
    initial: String,
    label: String,
    onTyped: (String) -> Unit,
    modifier: Modifier = Modifier,
    decimals: Int = 0,
) = NumberInput(
    initial = initial,
    label = label,
    onTyped = onTyped,
    style = ZorliftType.total,
    decimals = decimals,
    isLast = true,
    modifier = modifier.fillMaxWidth(),
) { number ->
    Surface(shape = RoundedCornerShape(Radius.card), color = ZorliftTheme.colors.card) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 76.dp).padding(horizontal = 26.dp, vertical = Spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.rupee_sign), style = ZorliftType.total, color = ZorliftTheme.colors.mut)
            number()
        }
    }
}

@Composable
private fun UnitPrice(
    state: PriceState,
    paise: Int,
) = ZorliftCard(
    color = ZorliftTheme.colors.water,
    modifier = Modifier.fillMaxWidth().padding(top = Spacing.m),
) {
    Text(unitPriceText(paise, state.unit, state.food), style = ZorliftType.section)
    val text =
        when {
            state.unit == SaleUnit.PORTION && state.draft.amount != 1 -> {
                stringResource(R.string.price_loose, saleAmountText(1, state.unit, state.food))
            }

            else -> {
                state.example?.let { exampleText(it, state.food.name) }
            }
        }
    text?.let { Text(it, modifier = Modifier.padding(top = 4.dp)) }
}

/** For example "A katori of cooked toor dal is about ₹6." */
@Composable
private fun exampleText(
    example: PriceExample,
    food: String,
): String {
    val isCooked = example.variant.form == FoodForm.COOKED
    val name = if (isCooked) stringResource(R.string.shopping_cooked, food.lowercase()) else food.lowercase()
    val portion = example.portion.name
    val what = stringResource(if (portion in Sizes) R.string.price_a_sized else R.string.price_a_portion, portion, name)
    val text = if (example.paise < PAISE) R.string.price_example_small else R.string.price_example
    return stringResource(text, what, wholeRupees(example.paise.toRupees()))
}

/** From when on the price counts, and what happens to the one before it. */
@Composable
private fun whenText(state: PriceState): String {
    val before = state.before ?: return stringResource(R.string.price_from_today)
    val since = sinceText(before.since, state.today)
    if (!state.isChanged) return stringResource(R.string.price_counts_since, since)
    val text = if (before.since == state.today) R.string.price_before_today else R.string.price_before
    return stringResource(text, priceText(before, state.food), since)
}

/** Null when there is no number. */
private fun String.toPaise(): Int? =
    replace(',', '.')
        .toBigDecimalOrNull()
        ?.movePointRight(2)
        ?.setScale(0, RoundingMode.HALF_UP)
        ?.toInt()
