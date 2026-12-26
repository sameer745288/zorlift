package io.github.sameer745288.zorlift.designsystem

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/** Use the `food` or `water` colour for a notice. Avoid a card inside a card. */
@Composable
fun ZorliftCard(
    modifier: Modifier = Modifier,
    color: Color = ZorliftTheme.colors.card,
    contentColor: Color = ZorliftTheme.colors.ink,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(Radius.card),
        color = color,
        contentColor = contentColor,
    ) {
        Column(Modifier.padding(Spacing.xl), content = content)
    }
}
