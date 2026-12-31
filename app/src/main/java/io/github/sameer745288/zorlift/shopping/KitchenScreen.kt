package io.github.sameer745288.zorlift.shopping

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.SmallCardButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftChip
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.domain.food.FRESH_DAYS
import io.github.sameer745288.zorlift.nutrition.ChangeFailed
import io.github.sameer745288.zorlift.nutrition.PageText
import io.github.sameer745288.zorlift.nutrition.PageTitle
import io.github.sameer745288.zorlift.routine.EditorPage

/** What is at home, as far as the user told Zorlift. */
@Composable
fun KitchenScreen(
    onBack: () -> Unit,
    onAddFood: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: KitchenViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(modifier.fillMaxSize()) {
        val current = state ?: return@Surface
        EditorPage(
            onBack = onBack,
            action = { SmallCardButton(stringResource(R.string.kitchen_add), onClick = onAddFood) },
            button = {},
        ) {
            PageTitle(stringResource(R.string.kitchen_title))
            PageText(stringResource(R.string.kitchen_text))
            if (current.changeFailed) ChangeFailed(Modifier.padding(top = Spacing.m))
            if (current.runningLow.isNotEmpty()) {
                SectionTitle(stringResource(R.string.shopping_runs_low), stringResource(R.string.kitchen_on_list))
                Chips {
                    current.runningLow.forEach {
                        SmallCardButton(
                            text = it.name,
                            onClick = { viewModel.change(it, isAtHome = true) },
                            fill = ZorliftTheme.colors.food,
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.kitchen_tap),
                    color = ZorliftTheme.colors.mut,
                    modifier = Modifier.padding(top = Spacing.s),
                )
            }
            val byGroup = current.foods.groupBy { it.food.group }
            ShoppingGroup.entries.forEach { group ->
                byGroup[group]?.let { foods ->
                    val leaves = stringResource(R.string.kitchen_leaves, FRESH_DAYS).takeIf { group.isFresh }
                    SectionTitle(stringResource(group.label), leaves)
                    Chips { foods.forEach { FoodChip(it) { viewModel.change(it.food, !it.isAtHome) } } }
                }
            }
            Spacer(Modifier.height(Spacing.l))
        }
    }
}

@Composable
private fun Chips(content: @Composable () -> Unit) =
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) { content() }

@Composable
private fun FoodChip(
    inKitchen: FoodInKitchen,
    onClick: () -> Unit,
) {
    val tick: @Composable () -> Unit = {
        Icon(painterResource(R.drawable.ic_check), contentDescription = null, modifier = Modifier.size(20.dp))
    }
    ZorliftChip(
        text = inKitchen.food.name,
        selected = inKitchen.isAtHome,
        onClick = onClick,
        role = Role.Checkbox,
        icon = tick.takeIf { inKitchen.isAtHome },
    )
}
