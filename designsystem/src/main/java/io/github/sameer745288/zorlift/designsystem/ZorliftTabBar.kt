package io.github.sameer745288.zorlift.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

data class ZorliftTab(
    val label: String,
    @param:DrawableRes val icon: Int,
)

@Composable
fun ZorliftTabBar(
    tabs: List<ZorliftTab>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(topStart = Radius.tabBarTop, topEnd = Radius.tabBarTop)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .dropShadow(shape, Shadow(radius = 24.dp, color = ShadowColor, offset = DpOffset(0.dp, (-6).dp)))
                .background(ZorliftTheme.colors.card, shape)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .heightIn(min = Sizes.tabBarHeight)
                .selectableGroup(),
    ) {
        tabs.forEachIndexed { index, tab ->
            Tab(tab, selected = index == selected, onClick = { onSelect(index) }, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun Tab(
    tab: ZorliftTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val colors = ZorliftTheme.colors
    val interactions = remember { MutableInteractionSource() }
    Column(
        modifier =
            modifier
                .selectable(
                    selected = selected,
                    interactionSource = interactions,
                    indication = null,
                    role = Role.Tab,
                    onClick = onClick,
                ).padding(vertical = Spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier =
                Modifier
                    .size(Sizes.tabPillWidth, Sizes.tabPillHeight)
                    .clip(CircleShape)
                    .background(if (selected) colors.acc else Color.Transparent)
                    .indication(interactions, ripple()),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(tab.icon),
                contentDescription = null,
                tint = if (selected) colors.on else colors.mut,
                modifier = Modifier.size(Sizes.icon),
            )
        }
        Text(
            text = tab.label,
            style = ZorliftType.label,
            fontSize = tabLabelSize(),
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) colors.ink else colors.mut,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(top = 3.dp),
        )
    }
}

/** Five labels share the width of a phone, so they stop growing before "Nutrition" would be cut off. */
@Composable
private fun tabLabelSize() =
    with(LocalDensity.current) {
        minOf(ZorliftType.label.fontSize.toDp(), 15.dp).toSp()
    }

private val ShadowColor = Color(0x1A101E16)
