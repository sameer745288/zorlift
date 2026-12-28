package io.github.sameer745288.zorlift.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** How far the user is in a few screens that belong together. [description] is what TalkBack says. */
@Composable
fun StepDots(
    /** The first one is 1. */
    step: Int,
    count: Int,
    description: String,
    modifier: Modifier = Modifier,
) = Row(
    modifier =
        modifier.semantics {
            contentDescription = description
            role = Role.Image
        },
    horizontalArrangement = Arrangement.spacedBy(6.dp),
) {
    for (dot in 1..count) {
        val color = if (dot <= step) ZorliftTheme.colors.hi else ZorliftTheme.colors.surf
        Box(Modifier.size(width = if (dot == step) 28.dp else 10.dp, height = 10.dp).background(color, CircleShape))
    }
}
