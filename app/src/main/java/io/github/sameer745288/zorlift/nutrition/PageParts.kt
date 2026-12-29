package io.github.sameer745288.zorlift.nutrition

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType

@Composable
internal fun ColumnScope.PageTitle(text: String) =
    Text(text, style = ZorliftType.title, modifier = Modifier.semantics { heading() })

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
