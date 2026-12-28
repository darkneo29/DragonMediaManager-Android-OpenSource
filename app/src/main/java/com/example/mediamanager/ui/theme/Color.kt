package com.example.mediamanager.ui.theme

import androidx.compose.ui.graphics.Color

// Primary Colors
val Primary = Color(0xFF6B5CE7)        // Purple
val PrimaryDark = Color(0xFF5847C7)
val PrimaryLight = Color(0xFF8B7FF5)
val Secondary = Color(0xFF00D9FF)      // Cyan
val SecondaryDark = Color(0xFF00B8D9)
val SecondaryLight = Color(0xFF33E3FF)

// Background Colors
val Background = Color(0xFF0D0D0F)
val Surface = Color(0xFF1A1A1E)
val CardBackground = Color(0xFF242428)
val CardElevated = Color(0xFF2C2C32)

// Text Colors
val TextPrimary = Color(0xFFFFFFFF)
val TextSecondary = Color(0xFFB4B4B8)
val TextMuted = Color(0xFF707078)
val TextDisabled = Color(0xFF4A4A52)

// Status Colors
val Success = Color(0xFF10B981)
val Warning = Color(0xFFF59E0B)
val Error = Color(0xFFEF4444)
val Info = Color(0xFF3B82F6)

// Semantic aliases for easy access
val MovieAccent = Primary              // Purple for movies
val TVShowAccent = Secondary           // Cyan for TV shows

// Status dot colors
val StatusAvailable = Success          // Green - file exists
val StatusDownloading = Secondary      // Cyan - in progress
val StatusMissing = Warning            // Yellow - not downloaded
val StatusUnmonitored = TextMuted      // Gray - not monitored

// Divider / overlays (iOS parity)
val DividerColor = Color(0x1AFFFFFF)
val OverlayColor = Color(0x99000000)
val LaunchBackground = Color(0xFF050810)

// Status variants (iOS parity)
val SuccessDark = Color(0xFF059669)
val SuccessLight = Color(0xFF34D399)
val WarningDark = Color(0xFFD97706)
val WarningLight = Color(0xFFFBBF24)
val ErrorDark = Color(0xFFDC2626)
val ErrorLight = Color(0xFFF87171)
val InfoDark = Color(0xFF2563EB)
val InfoLight = Color(0xFF60A5FA)

// Component surfaces (iOS parity)
val LoadingBoxBackground = Color(0xFF1A1A2E)   // LoadingOverlay spinner box
val PosterCapsuleBackground = Color(0xB8000000) // black @ 0.72 behind poster status capsules
