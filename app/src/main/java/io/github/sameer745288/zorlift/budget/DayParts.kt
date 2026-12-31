package io.github.sameer745288.zorlift.budget

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.asButton
import io.github.sameer745288.zorlift.designsystem.isTight
import io.github.sameer745288.zorlift.domain.food.Way
import io.github.sameer745288.zorlift.shopping.SectionTitle

/** How far something reaches, and what it is short of. */
@Composable
internal fun Gauge(
    /** From 0 to 1. */
    part: Float,
    number: String,
    short: String,
) = Column(Modifier.fillMaxWidth().padding(top = Spacing.xl).semantics(mergeDescendants = true) {}) {
    val colors = ZorliftTheme.colors
    // A short bar still has to hold its number, and a long one leaves no room for the text beside it.
    val isBeside = part <= MOST_BESIDE && !isTight()
    Box(
        modifier = Modifier.fillMaxWidth().clip(CircleShape).background(colors.surf),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth(part.coerceIn(LEAST_BAR, MOST_BAR))
                    .heightIn(min = 84.dp)
                    .background(colors.acc, CircleShape)
                    .padding(horizontal = 26.dp),
            contentAlignment = Alignment.CenterStart,
        ) { Text(number, style = ZorliftType.total, color = colors.on, maxLines = 1) }
        if (isBeside) Text(short, Modifier.align(Alignment.CenterEnd).padding(end = 18.dp), color = colors.mut)
    }
    if (!isBeside) Text(short, Modifier.align(Alignment.End).padding(top = Spacing.xs), color = colors.mut)
}

/** What the user can change, each with a title and a text. */
@Composable
internal fun Ways(
    @StringRes title: Int,
    ways: List<Way>,
    onChoose: (Way) -> Unit,
    text: @Composable (Way) -> Pair<String, String>,
) {
    SectionTitle(stringResource(title))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ways.forEach {
            val (name, detail) = text(it)
            WayCard(name, detail, onClick = { onChoose(it) })
        }
    }
}

/** A white card of its own that leads somewhere. */
@Composable
internal fun WayCard(
    title: String,
    text: String,
    onClick: () -> Unit,
    /** At the other end, or below the text when large text needs the width. */
    value: String? = null,
) = Surface(
    onClick = onClick,
    shape = RoundedCornerShape(Radius.card),
    color = ZorliftTheme.colors.card,
    contentColor = ZorliftTheme.colors.ink,
    modifier = Modifier.fillMaxWidth().asButton(),
) {
    Row(
        modifier = Modifier.padding(horizontal = Spacing.xl, vertical = Spacing.m),
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val isLargeText = isTight()
        val quiet = ZorliftTheme.colors.mut
        Column(Modifier.weight(1f)) {
            Text(title, style = ZorliftType.sub, fontWeight = FontWeight.SemiBold)
            Text(text, color = quiet)
            value?.takeIf { isLargeText }?.let { Text(it, color = quiet) }
        }
        value?.takeIf { !isLargeText }?.let { Text(it, color = quiet) }
        Icon(painterResource(R.drawable.ic_forward), contentDescription = null, tint = ZorliftTheme.colors.mut)
    }
}

private const val LEAST_BAR = 0.35f
private const val MOST_BAR = 0.96f
private const val MOST_BESIDE = 0.78f
