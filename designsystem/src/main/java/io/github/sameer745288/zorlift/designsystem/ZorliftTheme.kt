package io.github.sameer745288.zorlift.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

/** Android's wallpaper colours are left out on purpose, so the app always looks like Zorlift. */
@Composable
fun ZorliftTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkColors else LightColors
    CompositionLocalProvider(LocalZorliftColors provides colors) {
        MaterialTheme(
            colorScheme = colors.toMaterial(darkTheme),
            typography = MaterialTypography,
        ) {
            ProvideTextStyle(ZorliftType.body, content)
        }
    }
}

object ZorliftTheme {
    val colors: ZorliftColors
        @Composable @ReadOnlyComposable
        get() = LocalZorliftColors.current
}

/** The nearest Material roles, so that built-in components match ours. */
private fun ZorliftColors.toMaterial(dark: Boolean): ColorScheme =
    (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = hi,
        onPrimary = if (dark) on else bg,
        primaryContainer = acc,
        onPrimaryContainer = on,
        secondary = hi,
        onSecondary = if (dark) on else bg,
        secondaryContainer = surf,
        onSecondaryContainer = ink,
        tertiaryContainer = acc,
        onTertiaryContainer = on,
        background = bg,
        onBackground = ink,
        surface = bg,
        onSurface = ink,
        surfaceVariant = surf,
        onSurfaceVariant = mut,
        surfaceTint = card,
        surfaceContainerLowest = bg,
        surfaceContainerLow = card,
        surfaceContainer = card,
        surfaceContainerHigh = card,
        surfaceContainerHighest = surf,
        inverseSurface = ink,
        inverseOnSurface = bg,
        outline = mut,
        outlineVariant = line,
    )
