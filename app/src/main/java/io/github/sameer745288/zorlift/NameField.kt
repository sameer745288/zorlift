package io.github.sameer745288.zorlift

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType

/** A large line of text for a name of up to 40 characters. */
@Composable
fun NameField(
    label: String,
    name: String,
    onName: (String) -> Unit,
    startsTyping: Boolean,
    /** Used as the name while the field is empty. */
    placeholder: String? = null,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (startsTyping) focus.requestFocus() }
    Text(label, color = ZorliftTheme.colors.mut, modifier = Modifier.semantics { heading() })
    NameInput(
        label,
        name,
        onName,
        ZorliftType.title,
        Modifier.padding(vertical = 4.dp).focusRequester(focus),
        placeholder,
    )
    HorizontalDivider(thickness = 2.dp, color = ZorliftTheme.colors.line)
}

/** The same in a white box, for a form that asks for more than a name. */
@Composable
fun NameBox(
    label: String,
    name: String,
    onName: (String) -> Unit,
) {
    // The field says it too.
    Text(label, color = ZorliftTheme.colors.mut, modifier = Modifier.clearAndSetSemantics {})
    Surface(shape = CircleShape, color = ZorliftTheme.colors.card, modifier = Modifier.padding(top = 6.dp)) {
        NameInput(label, name, onName, ZorliftType.section, Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
    }
}

@Composable
private fun NameInput(
    label: String,
    name: String,
    onName: (String) -> Unit,
    style: TextStyle,
    modifier: Modifier,
    placeholder: String? = null,
) {
    val field = rememberTextFieldState(name)
    val latest by rememberUpdatedState(onName)
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect { latest(it) } }
    BasicTextField(
        state = field,
        inputTransformation = InputTransformation.maxLengthTrim(40),
        textStyle = style.copy(color = ZorliftTheme.colors.ink),
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
        decorator = { typed ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (field.text.isEmpty() && placeholder != null) {
                    Text(placeholder, style = style, color = ZorliftTheme.colors.mut)
                }
                typed()
            }
        },
        cursorBrush = SolidColor(ZorliftTheme.colors.hi),
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .then(modifier)
                .semantics { contentDescription = label },
    )
}
