package io.github.sameer745288.zorlift.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Drawn 44 dp high. [Surface] widens the touch target to 48 dp. */
@Composable
fun ZorliftChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fill: Color = ZorliftTheme.colors.card,
    enabled: Boolean = true,
) {
    val colors = ZorliftTheme.colors
    Surface(
        selected = selected,
        onClick = onClick,
        // What is chosen stays easy to read.
        modifier = modifier.alpha(if (enabled || selected) 1f else 0.45f),
        enabled = enabled,
        shape = CircleShape,
        color = if (selected) colors.ink else fill,
        contentColor = if (selected) colors.bg else colors.ink,
    ) {
        Box(
            modifier = Modifier.heightIn(min = Sizes.chip).padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(text, style = ZorliftType.body, fontWeight = FontWeight.SemiBold)
        }
    }
}
