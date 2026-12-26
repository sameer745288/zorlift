package io.github.sameer745288.zorlift.designsystem

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp

/** The one main action of a screen. */
@Composable
fun MainButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    large: Boolean = false,
    enabled: Boolean = true,
) = PillButton(
    text = text,
    onClick = onClick,
    fill = ZorliftTheme.colors.acc,
    textColor = ZorliftTheme.colors.on,
    minHeight = if (large) Sizes.buttonLarge else Sizes.button,
    enabled = enabled,
    modifier = modifier,
)

/** Used where lime is already the background. */
@Composable
fun StrongButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    large: Boolean = false,
    enabled: Boolean = true,
) = PillButton(
    text = text,
    onClick = onClick,
    fill = ZorliftTheme.colors.ink,
    textColor = ZorliftTheme.colors.bg,
    minHeight = if (large) Sizes.buttonLarge else Sizes.button,
    enabled = enabled,
    modifier = modifier,
)

/** The second choice next to a main action. */
@Composable
fun QuietButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    large: Boolean = false,
    enabled: Boolean = true,
) = PillButton(
    text = text,
    onClick = onClick,
    fill = ZorliftTheme.colors.surf,
    textColor = ZorliftTheme.colors.ink,
    minHeight = if (large) Sizes.buttonLarge else Sizes.button,
    enabled = enabled,
    modifier = modifier,
)

@Composable
private fun PillButton(
    text: String,
    onClick: () -> Unit,
    fill: Color,
    textColor: Color,
    minHeight: Dp,
    enabled: Boolean,
    modifier: Modifier,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = minHeight),
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = fill, contentColor = textColor),
        contentPadding = PaddingValues(horizontal = Spacing.m, vertical = Spacing.xs),
    ) {
        Text(text, style = ZorliftType.section, textAlign = TextAlign.Center)
    }
}
