package io.github.sameer745288.zorlift.nutrition

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType

@Composable
internal fun SearchField(
    field: TextFieldState,
    label: String,
    /** What can be typed, while it is empty. */
    example: String,
    modifier: Modifier = Modifier,
) = BasicTextField(
    state = field,
    textStyle = ZorliftType.sub.copy(color = ZorliftTheme.colors.ink),
    lineLimits = TextFieldLineLimits.SingleLine,
    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
    cursorBrush = SolidColor(ZorliftTheme.colors.hi),
    decorator = { typed ->
        Row(
            modifier = Modifier.heightIn(min = 54.dp).padding(horizontal = 18.dp, vertical = Spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_search),
                contentDescription = null,
                tint = ZorliftTheme.colors.mut,
                modifier = Modifier.size(22.dp),
            )
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (field.text.isEmpty()) {
                    Text(
                        text = example,
                        style = ZorliftType.sub,
                        color = ZorliftTheme.colors.mut,
                    )
                }
                typed()
            }
        }
    },
    modifier =
        modifier
            .fillMaxWidth()
            .background(ZorliftTheme.colors.card, CircleShape)
            .semantics { contentDescription = label },
)
