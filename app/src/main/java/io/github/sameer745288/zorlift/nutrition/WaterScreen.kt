package io.github.sameer745288.zorlift.nutrition

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.UndoBar
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftChip
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.food.Drink
import io.github.sameer745288.zorlift.reminders.text
import io.github.sameer745288.zorlift.routine.EditorPage
import java.time.ZoneId

/** What was drunk today, to add to and to correct. */
@Composable
fun WaterScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WaterViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(modifier.fillMaxSize()) {
        val current = state ?: return@Surface
        EditorPage(
            onBack = onBack,
            action = {},
            button = {
                if (current.removedMillilitres > 0) {
                    UndoBar(
                        text = stringResource(R.string.water_removed, litres(current.removedMillilitres)),
                        undo = stringResource(R.string.undo),
                        onUndo = viewModel::undo,
                        onGone = viewModel::forgetRemoved,
                    )
                }
            },
        ) {
            PageTitle(stringResource(R.string.water))
            PageText(stringResource(R.string.logged_today))
            Total(current)
            if (current.changeFailed) ChangeFailed(Modifier.padding(top = Spacing.m))
            Title(stringResource(R.string.water_add))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                ZorliftChip(
                    text = stringResource(R.string.water_glass, litres(GLASS)),
                    selected = false,
                    onClick = { viewModel.add(GLASS) },
                )
                ZorliftChip(
                    text = stringResource(R.string.water_bottle, litres(BOTTLE)),
                    selected = false,
                    onClick = { viewModel.add(BOTTLE) },
                )
                ZorliftChip(litres(LITRE), selected = false, onClick = { viewModel.add(LITRE) })
            }
            if (current.drinks.isEmpty()) NothingDrunk() else Drinks(current.drinks, viewModel::remove)
        }
    }
}

@Composable
private fun Total(state: WaterState) =
    ZorliftCard(color = ZorliftTheme.colors.water, modifier = Modifier.fillMaxWidth().padding(top = 18.dp)) {
        FlowRow(
            modifier = Modifier.semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(litres(state.totalMillilitres), Modifier.alignByBaseline(), style = ZorliftType.bigNumber)
            Text(waterGoalText(state.targetMillilitres), Modifier.alignByBaseline(), style = ZorliftType.sub)
        }
        state.targetMillilitres?.let {
            WaterBar(state.totalMillilitres, it, Modifier.padding(top = Spacing.m))
        }
    }

@Composable
private fun Drinks(
    drinks: List<Drink>,
    onRemove: (Drink) -> Unit,
) {
    Title(stringResource(R.string.water_drinks))
    RowCard {
        drinks.forEachIndexed { index, drink ->
            if (index > 0) Line()
            val amount = litres(drink.millilitres)
            val time =
                drink.drunkAt
                    .atZone(ZoneId.systemDefault())
                    .toLocalTime()
                    .text(LocalContext.current)
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 62.dp).padding(vertical = Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                    Text(amount, style = ZorliftType.sub, fontWeight = FontWeight.SemiBold)
                    Text(time, color = ZorliftTheme.colors.mut)
                }
                // Moved out, so that the cross and not the space around it ends where the line ends.
                IconButton(onClick = { onRemove(drink) }, modifier = Modifier.offset(x = 12.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.water_remove, amount, time),
                        tint = ZorliftTheme.colors.mut,
                    )
                }
            }
        }
    }
}

@Composable
private fun NothingDrunk() =
    ZorliftCard(Modifier.fillMaxWidth().padding(top = Spacing.xl)) {
        Text(stringResource(R.string.water_nothing), style = ZorliftType.section)
        Text(
            text = stringResource(R.string.water_nothing_text),
            color = ZorliftTheme.colors.mut,
            modifier = Modifier.padding(top = 4.dp),
        )
    }

@Composable
private fun Title(text: String) =
    Text(
        text = text,
        style = ZorliftType.section,
        modifier = Modifier.padding(top = Spacing.xl, bottom = Spacing.s).semantics { heading() },
    )

/** What stands next to the amount: "of 2 L", or "today" without a goal. */
@Composable
internal fun waterGoalText(targetMillilitres: Int?): String =
    if (targetMillilitres == null) {
        stringResource(R.string.home_water_today)
    } else {
        stringResource(R.string.home_water_of, litres(targetMillilitres))
    }

@Composable
internal fun WaterBar(
    millilitres: Int,
    targetMillilitres: Int,
    modifier: Modifier = Modifier,
) = Box(modifier.fillMaxWidth().height(10.dp).background(ZorliftTheme.colors.card, CircleShape)) {
    // A round dot is the least that still looks like a bar.
    if (millilitres > 0) {
        Box(
            Modifier
                .fillMaxWidth((millilitres.toFloat() / targetMillilitres).coerceIn(0.08f, 1f))
                .height(10.dp)
                .background(ZorliftTheme.colors.chartFat, CircleShape),
        )
    }
}

private const val BOTTLE = 500
private const val LITRE = 1_000
