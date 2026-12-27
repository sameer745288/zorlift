package io.github.sameer745288.zorlift.designsystem

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

val Rubik =
    FontFamily(
        Font(R.font.rubik_regular, FontWeight.Normal),
        Font(R.font.rubik_medium, FontWeight.Medium),
        Font(R.font.rubik_semibold, FontWeight.SemiBold),
        Font(R.font.rubik_bold, FontWeight.Bold),
    )

object ZorliftType {
    /** The rest countdown. */
    val timer = style(150.sp, FontWeight.SemiBold, lineHeight = 0.95.em, letterSpacing = (-0.025).em)

    /** Weight and reps while logging. */
    val setNumber = style(62.sp, FontWeight.SemiBold, lineHeight = 0.95.em, letterSpacing = (-0.025).em)

    /** For the only number on the screen, such as the reps of a push-up. */
    val soloNumber = style(96.sp, FontWeight.SemiBold, lineHeight = 0.95.em, letterSpacing = (-0.025).em)
    val bigNumber = style(40.sp, FontWeight.SemiBold, lineHeight = 1.1.em, letterSpacing = (-0.025).em)

    /** The numbers that sum up a workout. */
    val total = style(34.sp, FontWeight.SemiBold, lineHeight = 1.1.em, letterSpacing = (-0.025).em)

    /** One per screen. */
    val title = style(30.sp, FontWeight.SemiBold, lineHeight = 1.1.em, letterSpacing = (-0.015).em)
    val heading = style(24.sp, FontWeight.SemiBold, lineHeight = 1.2.em)
    val card = style(20.sp, FontWeight.SemiBold, lineHeight = 1.25.em)

    /** Section names and button text. */
    val section = style(17.sp, FontWeight.SemiBold)
    val sub = style(16.sp, FontWeight.Normal)
    val body = style(15.sp, FontWeight.Normal)
    val label = style(13.sp, FontWeight.Medium)

    /** Tabular figures keep a number from moving sideways when its digits change. */
    private fun style(
        size: TextUnit,
        weight: FontWeight,
        lineHeight: TextUnit = 1.35.em,
        letterSpacing: TextUnit = TextUnit.Unspecified,
    ) = TextStyle(
        fontFamily = Rubik,
        fontSize = size,
        fontWeight = weight,
        lineHeight = lineHeight,
        letterSpacing = letterSpacing,
        fontFeatureSettings = "tnum",
    )
}

internal val MaterialTypography =
    Typography(
        displayLarge = ZorliftType.setNumber,
        displayMedium = ZorliftType.bigNumber,
        displaySmall = ZorliftType.bigNumber,
        headlineLarge = ZorliftType.title,
        headlineMedium = ZorliftType.title,
        headlineSmall = ZorliftType.heading,
        titleLarge = ZorliftType.card,
        titleMedium = ZorliftType.section,
        titleSmall = ZorliftType.section,
        bodyLarge = ZorliftType.sub,
        bodyMedium = ZorliftType.body,
        bodySmall = ZorliftType.label,
        labelLarge = ZorliftType.section,
        labelMedium = ZorliftType.label,
        labelSmall = ZorliftType.label,
    )
