package com.example.mediamanager.wear.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material.Colors
import androidx.wear.compose.material.MaterialTheme

/** Palette shared with the iOS watch app (WatchTheme in WatchDashboardView.swift). */
object WearPalette {
    val Background = Color(0xFF0D0D0F)
    val Card = Color(0xFF1F1F24)
    val Accent = Color(0xFF00D1F2)
    val Success = Color(0xFF1AB875)
    val Warning = Color(0xFFF29E1F)
    val Muted = Color(0xB3808080)
    val SecondaryText = Color(0xFFB0B0B8)
}

private val WearColors = Colors(
    primary = WearPalette.Accent,
    primaryVariant = Color(0xFF00A8C4),
    secondary = WearPalette.Success,
    secondaryVariant = Color(0xFF138A58),
    background = WearPalette.Background,
    surface = WearPalette.Card,
    error = Color(0xFFFF6B6B),
    onPrimary = Color.Black,
    onSecondary = Color.Black,
    onBackground = Color.White,
    onSurface = Color.White,
    onSurfaceVariant = WearPalette.SecondaryText,
    onError = Color.Black
)

@Composable
fun WearTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colors = WearColors,
        content = content
    )
}
