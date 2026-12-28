package com.example.mediamanager.ui.util

import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.material3.adaptive.collectFoldingFeaturesAsState
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.currentWindowDpSize
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toComposeRect
import androidx.window.layout.FoldingFeature

/** The meaningful postures used by MediaManager's adaptive layouts. */
enum class MediaWindowPosture {
    FLAT,
    BOOK,
    TABLETOP
}

/** Immutable, testable representation of a fold or physical hinge. */
@Immutable
data class MediaHingeInfo(
    val bounds: Rect,
    val isVertical: Boolean,
    val isSeparating: Boolean,
    val isOccluding: Boolean,
    val isHalfOpened: Boolean
)

/**
 * One source of truth for window size, posture, and exact hinge geometry.
 *
 * Device names are intentionally absent. The Fold8 cover display, unfolded display,
 * split-screen windows, and future foldables all resolve from their current window.
 */
@Immutable
data class MediaWindowState(
    val widthDp: Float,
    val heightDp: Float,
    val posture: MediaWindowPosture,
    val hinges: List<MediaHingeInfo>,
    val adaptiveInfo: WindowAdaptiveInfo
) {
    val isPortrait: Boolean get() = heightDp >= widthDp

    val verticalSeparatingHinge: MediaHingeInfo?
        get() = hinges.firstOrNull {
            it.isVertical && (it.isSeparating || it.isOccluding || it.isHalfOpened)
        }

    val horizontalSeparatingHinge: MediaHingeInfo?
        get() = hinges.firstOrNull {
            !it.isVertical && (it.isSeparating || it.isOccluding || it.isHalfOpened)
        }

    val activeSeparatingHinge: MediaHingeInfo?
        get() = when (posture) {
            MediaWindowPosture.BOOK -> verticalSeparatingHinge
            MediaWindowPosture.TABLETOP -> horizontalSeparatingHinge
            MediaWindowPosture.FLAT -> hinges.firstOrNull { it.isSeparating || it.isOccluding }
        }

    val hasVerticalSeparatingHinge: Boolean get() = verticalSeparatingHinge != null
    val hasHorizontalSeparatingHinge: Boolean get() = horizontalSeparatingHinge != null
    val hasSeparatingHinge: Boolean get() = activeSeparatingHinge != null
}

internal fun mediaWindowPostureFor(
    hasHorizontalHalfOpenedOrSeparating: Boolean,
    hasVerticalHalfOpenedOrSeparating: Boolean
): MediaWindowPosture = when {
    hasHorizontalHalfOpenedOrSeparating -> MediaWindowPosture.TABLETOP
    hasVerticalHalfOpenedOrSeparating -> MediaWindowPosture.BOOK
    else -> MediaWindowPosture.FLAT
}

internal fun mediaWindowPostureForHinges(hinges: List<MediaHingeInfo>): MediaWindowPosture =
    mediaWindowPostureFor(
        hasHorizontalHalfOpenedOrSeparating = hinges.any {
            !it.isVertical && (it.isHalfOpened || it.isSeparating || it.isOccluding)
        },
        hasVerticalHalfOpenedOrSeparating = hinges.any {
            it.isVertical && (it.isHalfOpened || it.isSeparating || it.isOccluding)
        }
    )

val LocalMediaWindowState = compositionLocalOf<MediaWindowState> {
    error("No MediaWindowState provided. Wrap content with ProvideAdaptiveWindowInfo.")
}

/** Provides the Activity decorView so separate overlay windows (Dialog/BottomSheet) can align hinges. */
val LocalActivityDecorView = compositionLocalOf<View?> { null }

/** Compatibility bridge for screens still consuming the Material 3 width-size API. */
val LocalFoldingFeature = compositionLocalOf<FoldingFeature?> { null }

/**
 * Provides both the modern Material adaptive model and the existing width-size-class bridge.
 * The Material API observes window metrics and every folding feature, so this updates for
 * cover/main display changes, resize events, book posture, and tabletop posture.
 */
@OptIn(
    ExperimentalMaterial3WindowSizeClassApi::class,
    ExperimentalMaterial3AdaptiveApi::class
)
@Composable
fun ProvideAdaptiveWindowInfo(
    activity: ComponentActivity,
    isTvDevice: Boolean = false,
    content: @Composable () -> Unit
) {
    val legacyWindowSizeClass = calculateWindowSizeClass(activity)
    val adaptiveInfo = currentWindowAdaptiveInfo(supportLargeAndXLargeWidth = true)
    val windowSize = currentWindowDpSize()
    val foldingFeatures = collectFoldingFeaturesAsState().value
    val hinges = foldingFeatures.map { feature ->
        MediaHingeInfo(
            bounds = feature.bounds.toComposeRect(),
            isVertical = feature.orientation == FoldingFeature.Orientation.VERTICAL,
            isSeparating = feature.isSeparating,
            isOccluding = feature.occlusionType == FoldingFeature.OcclusionType.FULL,
            isHalfOpened = feature.state == FoldingFeature.State.HALF_OPENED
        )
    }
    val posture = mediaWindowPostureForHinges(hinges)
    val mediaWindowState = MediaWindowState(
        widthDp = windowSize.width.value,
        heightDp = windowSize.height.value,
        posture = posture,
        hinges = hinges,
        adaptiveInfo = adaptiveInfo
    )

    CompositionLocalProvider(
        LocalWindowSizeClass provides legacyWindowSizeClass,
        LocalFoldingFeature provides foldingFeatures.firstOrNull(),
        LocalMediaWindowState provides mediaWindowState,
        LocalActivityDecorView provides activity.window?.decorView,
        LocalIsTvDevice provides isTvDevice,
        content = content
    )
}

val FoldingFeature?.isVerticalSeparatingFold: Boolean
    get() = this?.isSeparating == true && orientation == FoldingFeature.Orientation.VERTICAL

val FoldingFeature?.isHorizontalSeparatingFold: Boolean
    get() = this?.isSeparating == true && orientation == FoldingFeature.Orientation.HORIZONTAL

/** Pure navigation policy used by Compose and unit tests. */
internal fun navigationTypeFor(
    widthSizeClass: WindowWidthSizeClass,
    isPortrait: Boolean,
    hasSeparatingFold: Boolean,
    availableWidthDp: Float = when (widthSizeClass) {
        WindowWidthSizeClass.Compact -> 599f
        WindowWidthSizeClass.Medium -> 720f
        WindowWidthSizeClass.Expanded -> 1000f
        else -> 599f
    },
    hasVerticalSeparatingFold: Boolean = false,
    isTabletop: Boolean = false
): NavigationType {
    if (isTabletop) return NavigationType.BOTTOM_NAVIGATION
    if (hasVerticalSeparatingFold) return NavigationType.NAVIGATION_RAIL
    if (hasSeparatingFold) return NavigationType.BOTTOM_NAVIGATION
    if (availableWidthDp >= 1200f) return NavigationType.PERMANENT_NAVIGATION_DRAWER

    return when (widthSizeClass) {
        WindowWidthSizeClass.Compact -> NavigationType.BOTTOM_NAVIGATION
        WindowWidthSizeClass.Medium -> if (!isPortrait || availableWidthDp >= 720f) {
            NavigationType.NAVIGATION_RAIL
        } else {
            NavigationType.BOTTOM_NAVIGATION
        }
        WindowWidthSizeClass.Expanded -> NavigationType.NAVIGATION_RAIL
        else -> NavigationType.BOTTOM_NAVIGATION
    }
}

internal fun shouldUseNavigationRail(
    widthSizeClass: WindowWidthSizeClass,
    isPortrait: Boolean,
    hasSeparatingFold: Boolean,
    availableWidthDp: Float = when (widthSizeClass) {
        WindowWidthSizeClass.Compact -> 599f
        WindowWidthSizeClass.Medium -> 720f
        WindowWidthSizeClass.Expanded -> 1000f
        else -> 599f
    },
    hasVerticalSeparatingFold: Boolean = false,
    isTabletop: Boolean = false
): Boolean = navigationTypeFor(
    widthSizeClass = widthSizeClass,
    isPortrait = isPortrait,
    hasSeparatingFold = hasSeparatingFold,
    availableWidthDp = availableWidthDp,
    hasVerticalSeparatingFold = hasVerticalSeparatingFold,
    isTabletop = isTabletop
) == NavigationType.NAVIGATION_RAIL

/** Pure content policy used by Compose and unit tests. */
internal fun shouldUseTwoPaneContent(
    widthSizeClass: WindowWidthSizeClass,
    isLandscape: Boolean,
    hasVerticalSeparatingFold: Boolean,
    availableContentWidthDp: Float = when (widthSizeClass) {
        WindowWidthSizeClass.Compact -> 599f
        WindowWidthSizeClass.Medium -> if (isLandscape) 720f else 600f
        WindowWidthSizeClass.Expanded -> 900f
        else -> 599f
    },
    isTabletop: Boolean = false
): Boolean {
    if (hasVerticalSeparatingFold || isTabletop) return true
    return availableContentWidthDp >= 720f
}
