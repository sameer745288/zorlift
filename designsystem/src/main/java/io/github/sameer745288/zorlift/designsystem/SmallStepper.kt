package io.github.sameer745288.zorlift.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** A row in a card: a name on the left, and a value with − and + on the right. */
@Composable
fun SmallStepper(
    name: String,
    value: String,
    decreaseLabel: String,
    increaseLabel: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    modifier: Modifier = Modifier,
) = if (LocalDensity.current.fontScale > 1.3f) {
    Column(modifier.fillMaxWidth().padding(vertical = Spacing.s)) {
        Text(name, style = ZorliftType.sub, fontWeight = FontWeight.SemiBold)
        Steps(name, value, decreaseLabel, increaseLabel, onDecrease, onIncrease, Modifier.fillMaxWidth())
    }
} else {
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 66.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, style = ZorliftType.sub, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Steps(name, value, decreaseLabel, increaseLabel, onDecrease, onIncrease, Modifier.width(184.dp))
    }
}

/** The buttons stay at the ends, so they do not move when the value gets longer. */
@Composable
private fun Steps(
    name: String,
    value: String,
    decreaseLabel: String,
    increaseLabel: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    modifier: Modifier,
) = Row(modifier, verticalAlignment = Alignment.CenterVertically) {
    SmallStep("−", decreaseLabel, onDecrease)
    Text(
        text = value,
        style = ZorliftType.heading,
        textAlign = TextAlign.Center,
        modifier =
            Modifier.weight(1f).semantics {
                contentDescription = "$name, $value"
                liveRegion = LiveRegionMode.Polite
            },
    )
    SmallStep("+", increaseLabel, onIncrease)
}

@Composable
private fun SmallStep(
    sign: String,
    label: String,
    onClick: () -> Unit,
) = Surface(
    onClick = onClick,
    shape = CircleShape,
    color = ZorliftTheme.colors.surf,
    contentColor = ZorliftTheme.colors.ink,
    modifier = Modifier.size(48.dp).semantics { contentDescription = label },
) {
    Box(contentAlignment = Alignment.Center) { Text(sign, style = ZorliftType.heading, fontWeight = FontWeight.Medium) }
}
