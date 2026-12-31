package io.github.sameer745288.zorlift.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.sameer745288.zorlift.LocalUnits
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.isTight
import io.github.sameer745288.zorlift.domain.training.records
import io.github.sameer745288.zorlift.symbol
import io.github.sameer745288.zorlift.weightNumber

/** Up to three numbers. One that says nothing yet is left out. */
@Composable
internal fun Tiles(state: ProfileState) {
    val colors = ZorliftTheme.colors
    val tiles =
        buildList<@Composable (Modifier) -> Unit> {
            state.weightGrams?.let {
                add { modifier ->
                    val unit = LocalUnits.current.weights.symbol()
                    Tile(weightNumber(it, decimals = 1), unit, colors.food, modifier)
                }
            }
            state.weeksInARow.takeIf { it > 0 }?.let {
                add { modifier ->
                    Tile(it.toString(), pluralStringResource(R.plurals.profile_weeks, it), colors.water, modifier)
                }
            }
            state.records.takeIf { it > 0 }?.let {
                add { modifier ->
                    Tile(it.toString(), pluralStringResource(R.plurals.profile_records, it), colors.card, modifier)
                }
            }
        }
    if (tiles.isEmpty()) return
    if (isTight()) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) { tiles.forEach { it(Modifier.fillMaxWidth()) } }
    } else {
        Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            tiles.forEach { it(Modifier.weight(1f).fillMaxHeight()) }
        }
    }
}

@Composable
private fun Tile(
    number: String,
    text: String,
    color: Color,
    modifier: Modifier,
) = Surface(
    shape = RoundedCornerShape(Radius.cardLarge),
    color = color,
    contentColor = ZorliftTheme.colors.ink,
    modifier = modifier.semantics(mergeDescendants = true) {},
) {
    Column(Modifier.padding(horizontal = Spacing.l, vertical = Spacing.m)) {
        Text(number, style = ZorliftType.heading)
        Text(text)
    }
}
