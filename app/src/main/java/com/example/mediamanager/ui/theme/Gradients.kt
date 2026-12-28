package com.example.mediamanager.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Gradient brushes matching the iOS `ColorPalette` gradients.
 *
 * Linear "topLeading → bottomTrailing" gradients use [Offset.Zero] → [Offset.Infinite],
 * which Compose resolves against the drawn element's bounds.
 */
object AppGradients {
    /** Purple → dark purple (iOS `primaryGradient`). */
    val primary: Brush = Brush.linearGradient(
        colors = listOf(Primary, PrimaryDark),
        start = Offset.Zero,
        end = Offset.Infinite
    )

    /** Cyan → dark cyan (iOS `secondaryGradient`). */
    val secondary: Brush = Brush.linearGradient(
        colors = listOf(Secondary, SecondaryDark),
        start = Offset.Zero,
        end = Offset.Infinite
    )

    /** Purple → cyan brand gradient (iOS `heroGradient`). */
    val hero: Brush = Brush.linearGradient(
        colors = listOf(Primary, Secondary),
        start = Offset.Zero,
        end = Offset.Infinite
    )

    /** Horizontal purple → cyan, used for section underlines and progress accents. */
    val heroHorizontal: Brush = Brush.horizontalGradient(listOf(Primary, Secondary))

    /** Vertical page background (iOS `backgroundGradient`). */
    val background: Brush = Brush.verticalGradient(listOf(Background, Surface))

    /** Default card border: primary@0.25 → secondary@0.1. */
    val cardBorder: Brush = cardBorder()

    /** Card border brush with custom start/end alphas. */
    fun cardBorder(startAlpha: Float = 0.25f, endAlpha: Float = 0.1f): Brush = Brush.linearGradient(
        colors = listOf(Primary.copy(alpha = startAlpha), Secondary.copy(alpha = endAlpha)),
        start = Offset.Zero,
        end = Offset.Infinite
    )

    /** Soft purple/cyan tint used behind placeholder icons (both @0.2). */
    val heroTint: Brush = Brush.linearGradient(
        colors = listOf(Primary.copy(alpha = 0.2f), Secondary.copy(alpha = 0.2f)),
        start = Offset.Zero,
        end = Offset.Infinite
    )

    /** 1dp gradient [BorderStroke] for Material3 `Card(border = ...)`. */
    val cardBorderStroke: BorderStroke = BorderStroke(1.dp, cardBorder)

    /** Gradient [BorderStroke] with custom width and alphas. */
    fun cardBorderStroke(
        width: Dp = 1.dp,
        startAlpha: Float = 0.25f,
        endAlpha: Float = 0.1f
    ): BorderStroke = BorderStroke(width, cardBorder(startAlpha, endAlpha))
}
