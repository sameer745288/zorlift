package io.github.sameer745288.zorlift

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.nutrition.NO_NUMBER
import kotlinx.coroutines.flow.drop

/**
 * A number to type in place. Nothing typed is no number, which is not the same as 0, so it shows a dash.
 * [content] puts the number among its words. All of it can be tapped.
 */
@Composable
internal fun NumberInput(
    /** Only looked at when the field appears. */
    initial: String,
    /** All that is read out next to the number. */
    label: String,
    onTyped: (String) -> Unit,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = ZorliftTheme.colors.ink,
    decimals: Int = 0,
    isLast: Boolean = false,
    content: @Composable (number: @Composable () -> Unit) -> Unit,
) {
    val field = rememberTextFieldState(initial)
    val latest by rememberUpdatedState(onTyped)
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.drop(1).collect { latest(it) } }
    BasicTextField(
        state = field,
        inputTransformation =
            InputTransformation {
                val typed = asCharSequence()
                val point = typed.indexOfFirst { it == '.' || it == ',' }
                val whole = if (point < 0) typed else typed.subSequence(0, point)
                val rest = if (point < 0) "" else typed.subSequence(point + 1, typed.length)
                val isNumber = whole.all { it.isDigit() } && rest.all { it.isDigit() }
                if (!isNumber || whole.length > MOST_DIGITS || rest.length > decimals ||
                    (point >= 0 && decimals == 0)
                ) {
                    revertAllChanges()
                }
            },
        textStyle = style.copy(color = color),
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions =
            KeyboardOptions(
                keyboardType = if (decimals > 0) KeyboardType.Decimal else KeyboardType.Number,
                imeAction = if (isLast) ImeAction.Done else ImeAction.Next,
            ),
        cursorBrush = SolidColor(color),
        decorator = { typed ->
            Box(Modifier.clearAndSetSemantics {}, propagateMinConstraints = true) {
                content {
                    Box(Modifier.width(IntrinsicSize.Min), contentAlignment = Alignment.CenterStart) {
                        if (field.text.isEmpty()) Text(NO_NUMBER, style = style, color = color.copy(alpha = 0.6f))
                        typed()
                    }
                }
            }
        },
        modifier = modifier.semantics { contentDescription = label },
    )
}

private const val MOST_DIGITS = 5
