package com.example.mediamanager.ui.util

import android.content.pm.PackageManager
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.WindowHeightSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * CompositionLocal for providing WindowSizeClass throughout the app.
 * This allows any composable to access the current window size class.
 */
val LocalWindowSizeClass = compositionLocalOf<WindowSizeClass> {
    error("No WindowSizeClass provided. Make sure to wrap your content with CompositionLocalProvider.")
}

/**
 * CompositionLocal for indicating whether the app is running on Android TV.
 * This is static since it won't change during runtime.
 */
val LocalIsTvDevice = staticCompositionLocalOf { false }

/**
 * Detects if the device is an Android TV.
 * Uses PackageManager to check for the Leanback feature.
 */
fun PackageManager.isTvDevice(): Boolean {
    return hasSystemFeature(PackageManager.FEATURE_LEANBACK)
}

/**
 * Helper extension to check if the current window is in compact width mode (phones).
 */
val WindowSizeClass.isCompactWidth: Boolean
    get() = widthSizeClass == WindowWidthSizeClass.Compact

/**
 * Helper extension to check if the current window is in medium width mode (small tablets, foldables).
 */
val WindowSizeClass.isMediumWidth: Boolean
    get() = widthSizeClass == WindowWidthSizeClass.Medium

/**
 * Helper extension to check if the current window is in expanded width mode (large tablets, foldables unfolded).
 */
val WindowSizeClass.isExpandedWidth: Boolean
    get() = widthSizeClass == WindowWidthSizeClass.Expanded

/**
 * Helper extension to check if we should use an expanded layout (medium or larger).
 * This is useful for determining when to show side-by-side layouts.
 */
val WindowSizeClass.shouldUseExpandedLayout: Boolean
    get() = widthSizeClass != WindowWidthSizeClass.Compact

/**
 * Helper extension to check if we should show navigation rail instead of bottom bar.
 */
val WindowSizeClass.shouldShowNavigationRail: Boolean
    get() = widthSizeClass != WindowWidthSizeClass.Compact

/**
 * Enum representing the navigation type based on window size and device type.
 */
enum class NavigationType {
    BOTTOM_NAVIGATION,
    NAVIGATION_RAIL,
    PERMANENT_NAVIGATION_DRAWER,
    TV_NAVIGATION_DRAWER  // For Android TV with D-pad focus navigation
}

/**
 * Determine the appropriate navigation type based on window size class.
 */
fun WindowSizeClass.getNavigationType(): NavigationType {
    return when (widthSizeClass) {
        WindowWidthSizeClass.Compact -> NavigationType.BOTTOM_NAVIGATION
        WindowWidthSizeClass.Medium -> NavigationType.NAVIGATION_RAIL
        WindowWidthSizeClass.Expanded -> NavigationType.NAVIGATION_RAIL
        else -> NavigationType.BOTTOM_NAVIGATION
    }
}

/**
 * Returns true when the device has medium width in portrait orientation.
 * This typically indicates a foldable phone unfolded in portrait mode,
 * where phone-like layouts (bottom navigation, vertical detail) feel
 * more natural than tablet-style layouts.
 */
@Composable
fun isPortraitMediumWidth(): Boolean {
    val windowSizeClass = LocalWindowSizeClass.current
    val windowState = LocalMediaWindowState.current
    return windowSizeClass.widthSizeClass == WindowWidthSizeClass.Medium &&
            windowState.isPortrait
}

/**
 * Orientation-aware navigation type that accounts for foldable phones.
 * Medium width in portrait (e.g. Fold 7 unfolded upright) uses bottom
 * navigation for a phone-like feel, while medium width in landscape
 * uses a navigation rail.
 */
@Composable
fun adaptiveNavigationType(): NavigationType {
    val windowSizeClass = LocalWindowSizeClass.current
    val windowState = LocalMediaWindowState.current

    return navigationTypeFor(
        widthSizeClass = windowSizeClass.widthSizeClass,
        isPortrait = windowState.isPortrait,
        hasSeparatingFold = windowState.hasSeparatingHinge,
        availableWidthDp = windowState.widthDp,
        hasVerticalSeparatingFold = windowState.hasVerticalSeparatingHinge,
        isTabletop = windowState.posture == MediaWindowPosture.TABLETOP
    )
}

/**
 * Enum representing the content layout type.
 */
enum class ContentType {
    SINGLE_PANE,
    DUAL_PANE
}

/**
 * Determine the appropriate content type based on window size class.
 */
fun WindowSizeClass.getContentType(): ContentType {
    return when (widthSizeClass) {
        WindowWidthSizeClass.Compact -> ContentType.SINGLE_PANE
        WindowWidthSizeClass.Medium -> ContentType.SINGLE_PANE
        WindowWidthSizeClass.Expanded -> ContentType.DUAL_PANE
        else -> ContentType.SINGLE_PANE
    }
}
