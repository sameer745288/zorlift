package io.github.sameer745288.zorlift.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop

/** What a screen reader says for each part of a [NumberStepper]. */
data class StepperLabels(
    val decrease: String,
    val increase: String,
    val type: String,
)

/** Makes the numbers larger, for a phone that lies on the floor. They still shrink to fit. */
val LocalNumberScale = compositionLocalOf { 1f }

/**
 * A big number with − and + beside it. Hold a button to repeat, or tap the number to type.
 *
 * [onTyped] is called after every keystroke, so a number is never lost by pressing another button before the
 * keyboard closes. The caller decides what is valid and ignores the rest.
 */
@Composable
fun NumberStepper(
    value: String,
    unit: String?,
    labels: StepperLabels,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    onTyped: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** Read out in place of [value]. */
    spokenValue: String? = null,
    keyboardType: KeyboardType = KeyboardType.Number,
    style: TextStyle = ZorliftType.setNumber,
) {
    var typing by remember { mutableStateOf(false) }
    var hasTyped by remember { mutableStateOf(false) }
    val largest = style.fontSize * LocalNumberScale.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepButton(plus = false, label = labels.decrease) {
            typing = false
            onDecrease()
        }
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .heightIn(min = Sizes.stepperButton)
                    .clip(RoundedCornerShape(Radius.card))
                    .then(
                        if (typing) {
                            Modifier
                        } else {
                            Modifier.clickable(onClickLabel = labels.type, role = Role.Button) {
                                typing = true
                                hasTyped = true
                            }
                        },
                    ),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Alone it stands in the middle, however small it is.
            val besideUnit = if (unit == null) Modifier else Modifier.alignByBaseline()
            if (typing) {
                NumberField(
                    initial = value,
                    label = labels.type,
                    keyboardType = keyboardType,
                    onTyped = onTyped,
                    onDone = { typing = false },
                    modifier = besideUnit,
                )
            } else {
                BasicText(
                    text = value,
                    style = style.copy(color = ZorliftTheme.colors.ink, fontSize = largest),
                    maxLines = 1,
                    softWrap = false,
                    // Large text settings and long numbers shrink to fit instead of being cut off.
                    autoSize =
                        TextAutoSize.StepBased(
                            minFontSize = 20.sp,
                            maxFontSize = largest,
                        ),
                    modifier =
                        Modifier
                            .weight(1f, fill = false)
                            .then(besideUnit)
                            // The number is a new text after typing, and is read out as one.
                            .then(if (hasTyped) Modifier.spokenOnChange() else Modifier.spokenOnChangeOf(value))
                            .spoken(spokenValue),
                )
            }
            unit?.let {
                Text(
                    text = it,
                    style = ZorliftType.section,
                    fontWeight = FontWeight.Normal,
                    color = ZorliftTheme.colors.mut,
                    modifier = Modifier.alignByBaseline(),
                )
            }
        }
        StepButton(plus = true, label = labels.increase) {
            typing = false
            onIncrease()
        }
    }
}

@Composable
private fun NumberField(
    initial: String,
    label: String,
    keyboardType: KeyboardType,
    onTyped: (String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier,
) {
    val field = rememberTextFieldState(initial, TextRange(0, initial.length))
    val typed by rememberUpdatedState(onTyped)
    var hadFocus by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    // A text field cannot shrink its text to fit, so this ignores the font scale. The number is already 62 dp high.
    val size = with(LocalDensity.current) { 62.dp.toSp() }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    LaunchedEffect(field) {
        snapshotFlow { field.text.toString() }.drop(1).collect { typed(it) }
    }
    BasicTextField(
        state = field,
        modifier =
            modifier
                .width(IntrinsicSize.Min)
                .focusRequester(focusRequester)
                .onFocusChanged {
                    if (it.isFocused) {
                        hadFocus = true
                    } else if (hadFocus) {
                        onDone()
                    }
                }.semantics { contentDescription = label },
        textStyle =
            ZorliftType.setNumber.copy(
                color = ZorliftTheme.colors.ink,
                fontSize = size,
                textAlign = TextAlign.Center,
            ),
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Done),
        onKeyboardAction = { onDone() },
        cursorBrush = SolidColor(ZorliftTheme.colors.hi),
    )
}

@Composable
private fun StepButton(
    plus: Boolean,
    label: String,
    onStep: () -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val step by rememberUpdatedState(onStep)
    var repeated by remember { mutableStateOf(false) }

    LaunchedEffect(pressed) {
        if (!pressed) {
            repeated = false
            return@LaunchedEffect
        }
        delay(HOLD_DELAY_MS)
        while (true) {
            repeated = true
            step()
            delay(REPEAT_MS)
        }
    }

    Surface(
        shape = CircleShape,
        color = ZorliftTheme.colors.card,
        contentColor = ZorliftTheme.colors.ink,
        modifier =
            Modifier
                .size(Sizes.stepperButton)
                .clip(CircleShape)
                .clickable(
                    interactionSource = interactions,
                    indication = ripple(),
                    role = Role.Button,
                    // Letting go after a hold is not one more step.
                    onClick = { if (!repeated) step() },
                ).semantics { contentDescription = label },
    ) {
        Box(contentAlignment = Alignment.Center) {
            val ink = ZorliftTheme.colors.ink
            Canvas(Modifier.size(15.dp)) {
                val stroke = 3.dp.toPx()
                val middle = size.width / 2
                drawLine(ink, Offset(0f, middle), Offset(size.width, middle), stroke, StrokeCap.Butt)
                if (plus) drawLine(ink, Offset(middle, 0f), Offset(middle, size.height), stroke, StrokeCap.Butt)
            }
        }
    }
}

private const val HOLD_DELAY_MS = 450L
private const val REPEAT_MS = 90L
