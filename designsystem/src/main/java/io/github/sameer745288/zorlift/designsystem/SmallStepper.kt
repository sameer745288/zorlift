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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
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
    /** Quiet words below the name. */
    text: String? = null,
    /** Read out in place of [value]. */
    spokenValue: String = value,
    canDecrease: Boolean = true,
    canIncrease: Boolean = true,
    /** Of the two buttons. */
    fill: Color = ZorliftTheme.colors.line,
) {
    val steps: @Composable (Modifier) -> Unit = {
        Row(it, verticalAlignment = Alignment.CenterVertically) {
            // The value is without its own text, which would be read out as a second change.
            RoundStep("−", decreaseLabel, onDecrease, fill = fill, enabled = canDecrease)
            Text(
                text = value,
                style = ZorliftType.heading,
                textAlign = TextAlign.Center,
                modifier =
                    Modifier.weight(1f).clearAndSetSemantics {
                        contentDescription = "$name, $spokenValue"
                        liveRegion = LiveRegionMode.Polite
                    },
            )
            RoundStep("+", increaseLabel, onIncrease, fill = fill, enabled = canIncrease)
        }
    }
    val words: @Composable (Modifier) -> Unit = {
        // Read as one, or the quiet words would come after the buttons.
        Column(it.semantics(mergeDescendants = true) {}) {
            Text(name, style = ZorliftType.sub, fontWeight = FontWeight.SemiBold)
            text?.let { Text(it, color = ZorliftTheme.colors.mut) }
        }
    }
    if (isTight()) {
        Column(modifier.fillMaxWidth().padding(vertical = Spacing.s)) {
            words(Modifier)
            steps(Modifier.fillMaxWidth())
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth().heightIn(min = 66.dp).padding(vertical = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            words(Modifier.weight(1f))
            // The buttons stay at the ends, so they do not move when the value gets longer.
            steps(Modifier.width(184.dp))
        }
    }
}

/** One tap on − or +. It fades at the end of what is possible. */
@Composable
fun RoundStep(
    sign: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fill: Color = ZorliftTheme.colors.line,
    textColor: Color = ZorliftTheme.colors.ink,
    size: Dp = 48.dp,
    enabled: Boolean = true,
) = Surface(
    onClick = onClick,
    enabled = enabled,
    shape = CircleShape,
    color = fill,
    contentColor = textColor,
    modifier =
        modifier
            .alpha(if (enabled) 1f else 0.45f)
            .size(size)
            .asButton(),
) {
    Box(contentAlignment = Alignment.Center) {
        Text(sign, Modifier.spoken(label), style = ZorliftType.heading, fontWeight = FontWeight.Medium)
    }
}
