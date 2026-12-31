package io.github.sameer745288.zorlift.nutrition

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.isTight
import io.github.sameer745288.zorlift.domain.food.Nutrition

/** A meal or a food with its calories and protein. */
@Composable
internal fun EatenRow(
    name: String,
    text: String,
    nutrition: Nutrition,
    /** Null when there is nothing to open. */
    onClick: (() -> Unit)?,
    /** In front of the name. */
    mark: (@Composable () -> Unit)? = null,
) = Row(
    modifier =
        Modifier
            .fillMaxWidth()
            .then(if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick))
            .padding(vertical = Spacing.m),
    horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    verticalAlignment = Alignment.CenterVertically,
) {
    val protein = proteinText(nutrition.proteinMilligrams)
    val isStacked = isTight()
    val numbers: @Composable (TextAlign) -> Unit = { align ->
        Text(kcalText(nutrition.kcalTenths), fontWeight = FontWeight.SemiBold, textAlign = align)
        Text(protein, color = ZorliftTheme.colors.mut, textAlign = align)
    }
    mark?.invoke()
    Column(Modifier.weight(1f)) {
        Text(name, style = ZorliftType.sub, fontWeight = FontWeight.SemiBold)
        Text(text, color = ZorliftTheme.colors.mut)
        if (isStacked) numbers(TextAlign.Start)
    }
    if (!isStacked) Column(horizontalAlignment = Alignment.End) { numbers(TextAlign.End) }
    if (onClick != null) {
        Icon(painterResource(R.drawable.ic_forward), contentDescription = null, tint = ZorliftTheme.colors.mut)
    }
}
