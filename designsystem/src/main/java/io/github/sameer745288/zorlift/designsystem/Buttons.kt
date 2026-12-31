package io.github.sameer745288.zorlift.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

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

/** The main action when it sits at the top of a screen, next to Back. */
@Composable
fun SmallMainButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) = SmallButton(text, onClick, ZorliftTheme.colors.acc, ZorliftTheme.colors.on, modifier)

/** The step before the main action, at the top of a screen. */
@Composable
fun SmallStrongButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) = SmallButton(text, onClick, ZorliftTheme.colors.ink, ZorliftTheme.colors.bg, modifier)

/** The second choice in a row of a coloured card, and at the top of a screen. */
@Composable
fun SmallCardButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fill: Color = ZorliftTheme.colors.card,
    /** Read out in place of [text]. */
    spoken: String? = null,
) = SmallButton(text, onClick, fill, ZorliftTheme.colors.ink, modifier, spoken)

/** The second choice in a row of a white card. */
@Composable
fun SmallQuietButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** Read out in place of [text]. */
    spoken: String? = null,
) = SmallButton(text, onClick, ZorliftTheme.colors.surf, ZorliftTheme.colors.ink, modifier, spoken)

@Composable
private fun SmallButton(
    text: String,
    onClick: () -> Unit,
    fill: Color,
    textColor: Color,
    modifier: Modifier,
    spoken: String? = null,
) = Surface(
    onClick = onClick,
    modifier = modifier.asButton(),
    shape = CircleShape,
    color = fill,
    contentColor = textColor,
) {
    Box(Modifier.heightIn(min = Sizes.chip).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
        Text(text, Modifier.spoken(spoken), style = ZorliftType.body, fontWeight = FontWeight.SemiBold)
    }
}

/** The main action where lime would be lost, for example below a lime area. */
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

/** On a lime card, which looks the same in light and dark. */
@Composable
fun OnLimeButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) = PillButton(
    text = text,
    onClick = onClick,
    fill = ZorliftTheme.colors.on,
    textColor = LightColors.bg,
    minHeight = Sizes.button,
    enabled = enabled,
    modifier = modifier,
)

/** The second choice on a lime card. */
@Composable
fun OnLimeQuietButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) = PillButton(
    text = text,
    onClick = onClick,
    fill = Color.White.copy(alpha = 0.5f),
    textColor = ZorliftTheme.colors.on,
    minHeight = Sizes.button,
    enabled = true,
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
    /** Read out in place of [text]. */
    spoken: String? = null,
) = PillButton(
    text = text,
    onClick = onClick,
    fill = ZorliftTheme.colors.surf,
    textColor = ZorliftTheme.colors.ink,
    minHeight = if (large) Sizes.buttonLarge else Sizes.button,
    enabled = enabled,
    modifier = modifier,
    spoken = spoken,
)

/** The second choice on a coloured card. */
@Composable
fun CardButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) = PillButton(
    text = text,
    onClick = onClick,
    fill = ZorliftTheme.colors.card,
    textColor = ZorliftTheme.colors.ink,
    minHeight = Sizes.button,
    enabled = enabled,
    modifier = modifier,
)

/** The last choice, without a shape around it. */
@Composable
fun PlainButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    /** Read out in place of [text]. */
    spoken: String? = null,
) = PillButton(
    text = text,
    onClick = onClick,
    fill = Color.Transparent,
    textColor = ZorliftTheme.colors.ink,
    minHeight = Sizes.button,
    enabled = enabled,
    modifier = modifier,
    spoken = spoken,
)

/** A clickable [Surface] does not say by itself that it is a button. */
fun Modifier.asButton(): Modifier = semantics { role = Role.Button }

@Composable
private fun PillButton(
    text: String,
    onClick: () -> Unit,
    fill: Color,
    textColor: Color,
    minHeight: Dp,
    enabled: Boolean,
    modifier: Modifier,
    spoken: String? = null,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = minHeight),
        enabled = enabled,
        shape = CircleShape,
        colors =
            ButtonDefaults.buttonColors(
                containerColor = fill,
                contentColor = textColor,
                // A button without a shape does not get one when it is off.
                disabledContainerColor = if (fill == Color.Transparent) fill else Color.Unspecified,
            ),
        contentPadding = PaddingValues(horizontal = Spacing.m, vertical = Spacing.xs),
    ) {
        Text(text, Modifier.spoken(spoken), style = ZorliftType.section, textAlign = TextAlign.Center)
    }
}
