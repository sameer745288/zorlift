package io.github.sameer745288.zorlift.nutrition

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.sameer745288.zorlift.NumberInput
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.PageHeading
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType

@Composable
internal fun ColumnScope.PageTitle(text: String) = PageHeading(text)

@Composable
internal fun ColumnScope.PageText(text: String) =
    Text(
        text = text,
        style = ZorliftType.sub,
        color = ZorliftTheme.colors.mut,
        modifier = Modifier.padding(top = 6.dp),
    )

@Composable
internal fun SaveFailed() =
    ZorliftCard(
        color = ZorliftTheme.colors.food,
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Assertive },
    ) { Text(stringResource(R.string.past_not_saved)) }

@Composable
internal fun ChangeFailed(modifier: Modifier = Modifier) =
    ZorliftCard(
        color = ZorliftTheme.colors.food,
        modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Assertive },
    ) { Text(stringResource(R.string.change_failed)) }

/** Something to know before going on. */
@Composable
internal fun Notice(
    title: String,
    text: String,
    modifier: Modifier = Modifier,
) = ZorliftCard(
    color = ZorliftTheme.colors.food,
    modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
) {
    Column {
        Text(title, style = ZorliftType.section)
        Text(text, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
internal fun RowCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) = Column(
    modifier =
        modifier
            .fillMaxWidth()
            .background(ZorliftTheme.colors.card, RoundedCornerShape(Radius.cardLarge))
            .padding(horizontal = Spacing.xl, vertical = 4.dp),
    content = content,
)

@Composable
internal fun Line() = HorizontalDivider(color = ZorliftTheme.colors.line)

/** A name on the left, and a number to type on the right. */
@Composable
internal fun NumberRow(
    name: String,
    initial: String,
    unit: String,
    onTyped: (String) -> Unit,
    /** Where the short form is not a word. */
    spokenUnit: String = unit,
    decimals: Int = 0,
    isLast: Boolean = false,
) = NumberInput(
    initial = initial,
    label = stringResource(R.string.spoken_field_and_unit, name, spokenUnit),
    onTyped = onTyped,
    style = ZorliftType.section,
    decimals = decimals,
    isLast = isLast,
    modifier = Modifier.fillMaxWidth(),
) { number ->
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, style = ZorliftType.sub, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        number()
        Text(unit, style = ZorliftType.sub, color = ZorliftTheme.colors.mut, modifier = Modifier.widthIn(min = 34.dp))
    }
}
