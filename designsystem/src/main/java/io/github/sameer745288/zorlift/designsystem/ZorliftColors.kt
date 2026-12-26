package io.github.sameer745288.zorlift.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class ZorliftColors(
    /** Screen background. */
    val bg: Color,
    /** Quiet button, unselected area. */
    val surf: Color,
    /** Raised card, list group. */
    val card: Color,
    /** Divider inside a card. */
    val line: Color,
    /** Main text, and the fill of a selected chip. */
    val ink: Color,
    /** Quiet text. */
    val mut: Color,
    /** Links, progress, the first plate, a switch that is on. */
    val hi: Color,
    /** Main button, selected tile, done. A fill only: on a light background it is too pale for text or lines. */
    val acc: Color,
    /** Text and icons on [acc]. */
    val on: Color,
    /** Decoration only, such as the other plates. */
    val bar: Color,
    val water: Color,
    /** Food, tips and gentle warnings. */
    val food: Color,
    val chartProtein: Color,
    val chartCarbs: Color,
    val chartFat: Color,
    val workingMuscle: Color,
)

internal val LightColors =
    ZorliftColors(
        bg = Color(0xFFF1F5EC),
        surf = Color(0xFFE2EADB),
        card = Color(0xFFFFFFFF),
        line = Color(0xFFDAE3D3),
        ink = Color(0xFF1B2E24),
        mut = Color(0xFF55685C),
        hi = Color(0xFF2F6B4A),
        acc = Color(0xFFCDEB7A),
        on = Color(0xFF1B2E24),
        bar = Color(0xFFA9B9AC),
        water = Color(0xFFCFE6F2),
        food = Color(0xFFFFDCC6),
        chartProtein = Color(0xFF2F6B4A),
        chartCarbs = Color(0xFFC9713F),
        chartFat = Color(0xFF3B7FA3),
        workingMuscle = Color(0xFFF08A5D),
    )

internal val DarkColors =
    ZorliftColors(
        bg = Color(0xFF18211C),
        surf = Color(0xFF26322B),
        card = Color(0xFF222D27),
        line = Color(0xFF33413A),
        ink = Color(0xFFEEF4EA),
        mut = Color(0xFFA9B8AE),
        hi = Color(0xFFCDEB7A),
        acc = Color(0xFFCDEB7A),
        on = Color(0xFF1B2E24),
        bar = Color(0xFF5E7066),
        water = Color(0xFF2B4552),
        food = Color(0xFF4B382C),
        chartProtein = Color(0xFFCDEB7A),
        chartCarbs = Color(0xFFE3A67E),
        chartFat = Color(0xFF8CC7E3),
        workingMuscle = Color(0xFFF08A5D),
    )

internal val LocalZorliftColors = staticCompositionLocalOf { LightColors }
