package io.github.sameer745288.zorlift

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.isTight
import io.github.sameer745288.zorlift.designsystem.spoken

/** A row of a card that leads to another screen, or that only says something without [onClick]. */
@Composable
fun LinkRow(
    @DrawableRes icon: Int?,
    title: String,
    text: String,
    onClick: (() -> Unit)?,
    /** Read out in place of [text]. */
    spoken: String? = null,
) = Row(
    modifier =
        Modifier
            .fillMaxWidth()
            .then(
                onClick?.let { Modifier.clickable(role = Role.Button, onClick = it) }
                    ?: Modifier.semantics(mergeDescendants = true) {},
            ).padding(horizontal = Spacing.xl, vertical = Spacing.s),
    horizontalArrangement = Arrangement.spacedBy(Spacing.l),
    verticalAlignment = Alignment.CenterVertically,
) {
    // Large text needs the room, or long words break in the middle.
    if (icon != null && !isTight()) {
        Box(
            modifier = Modifier.size(48.dp).background(ZorliftTheme.colors.surf, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(painterResource(icon), contentDescription = null) }
    }
    Column(Modifier.weight(1f)) {
        Text(title, style = ZorliftType.sub, fontWeight = FontWeight.SemiBold)
        Text(text, Modifier.spoken(spoken), color = ZorliftTheme.colors.mut)
    }
    if (onClick != null) {
        Icon(painterResource(R.drawable.ic_forward), contentDescription = null, tint = ZorliftTheme.colors.mut)
    }
}
