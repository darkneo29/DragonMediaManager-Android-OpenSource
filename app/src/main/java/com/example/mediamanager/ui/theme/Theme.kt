package com.example.mediamanager.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Media Manager uses a dark-only theme with a purple/cyan color palette (matches the iOS app).
 */
private val MediaManagerColorScheme = darkColorScheme(
    // Primary colors
    primary = Primary,
    onPrimary = TextPrimary,
    primaryContainer = PrimaryDark,
    onPrimaryContainer = TextPrimary,

    // Secondary colors
    secondary = Secondary,
    onSecondary = Background,
    secondaryContainer = SecondaryDark,
    onSecondaryContainer = TextPrimary,

    // Tertiary colors
    tertiary = Info,
    onTertiary = TextPrimary,

    // Background colors
    background = Background,
    onBackground = TextPrimary,

    // Surface colors
    surface = Surface,
    onSurface = TextPrimary,
    surfaceVariant = CardBackground,
    onSurfaceVariant = TextSecondary,
    surfaceTint = Primary,

    // Inverse colors
    inverseSurface = TextPrimary,
    inverseOnSurface = Background,
    inversePrimary = PrimaryDark,

    // Error colors
    error = Error,
    onError = TextPrimary,
    errorContainer = Error.copy(alpha = 0.2f),
    onErrorContainer = Error,

    // Outline
    outline = TextMuted,
    outlineVariant = CardElevated,

    // Scrim
    scrim = Color.Black.copy(alpha = 0.5f)
)

@Composable
fun MediaManagerTheme(
    content: @Composable () -> Unit
) {
    val colorScheme = MediaManagerColorScheme

    // Ensure dark system bar icons; transparent edge-to-edge colors are configured in MainActivity.
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
