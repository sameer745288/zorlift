package io.github.sameer745288.zorlift

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType

/** The whole row can be tapped, not only the switch. */
@Composable
fun SwitchRow(
    title: String,
    text: String,
    isOn: Boolean,
    onChange: (Boolean) -> Unit,
) = Row(
    modifier =
        Modifier
            .fillMaxWidth()
            .toggleable(isOn, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = Spacing.xl, vertical = Spacing.s),
    horizontalArrangement = Arrangement.spacedBy(Spacing.l),
    verticalAlignment = Alignment.CenterVertically,
) {
    val colors = ZorliftTheme.colors
    Column(Modifier.weight(1f)) {
        Text(title, style = ZorliftType.sub, fontWeight = FontWeight.SemiBold)
        Text(text, color = colors.mut)
    }
    Switch(
        checked = isOn,
        onCheckedChange = null,
        colors =
            SwitchDefaults.colors(
                checkedThumbColor = colors.bg,
                checkedTrackColor = colors.hi,
                uncheckedThumbColor = colors.bg,
                uncheckedTrackColor = colors.mut,
                uncheckedBorderColor = Color.Transparent,
            ),
    )
}
