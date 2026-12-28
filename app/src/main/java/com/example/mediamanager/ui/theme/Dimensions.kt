package com.example.mediamanager.ui.theme

import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.mediamanager.ui.util.LocalMediaWindowState
import com.example.mediamanager.ui.util.MediaWindowPosture
import com.example.mediamanager.ui.util.NavigationType
import com.example.mediamanager.ui.util.navigationTypeFor
import com.example.mediamanager.ui.util.shouldUseTwoPaneContent

/**
 * Width in dp occupied by visible side navigation chrome (rail or permanent sidebar) inside
 * AdaptiveScaffold. Null when composed outside AdaptiveScaffold so fallback policy applies.
 */
val LocalNavigationChromeWidthDp = compositionLocalOf<Float?> { null }

/**
 * Spacing values for consistent padding and margins throughout the app.
 */
object Spacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp
    val xxl = 48.dp
}

/**
 * Corner radius values for consistent rounded corners.
 */
object Radius {
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val pill = 999.dp  // For fully rounded pill shapes
}

/**
 * Common component sizes used throughout the app.
 * Base values are used for compact (phone) screens.
 */
object ComponentSize {
    // Media cards
    val MediaCardWidth = 120.dp
    val MediaCardHeight = 180.dp

    // Bookshelf cards
    val BookshelfCardHeight = 120.dp
    val BookshelfPosterWidth = 70.dp
    val BookshelfPosterHeight = 105.dp

    // Status badges
    val StatusDotSize = 10.dp
    val StatusDotSmall = 6.dp

    // Calendar
    val CalendarDayCellSize = 44.dp

    // Icons
    val IconSmall = 16.dp
    val IconMedium = 24.dp
    val IconLarge = 32.dp
    val IconXLarge = 48.dp
    val IconPlaceholder = 64.dp

    // Buttons
    val ButtonHeight = 48.dp
    val IconButtonSize = 32.dp

    // Progress
    val ProgressBarHeight = 8.dp
    val ProgressBarHeightSmall = 4.dp

    // Bottom nav
    val BottomNavHeight = 80.dp
}

/**
 * Adaptive dimensions that scale based on window size class.
 * These provide responsive sizing for foldables and tablets while
 * maintaining the original compact (phone) experience.
 */
object AdaptiveDimensions {

    /**
     * Returns the number of grid columns based on screen width.
     * Uses fewer columns to give BookshelfCards more horizontal space for text.
     * - Compact: 1 column (phones use list view, not grid)
     * - Medium: 2 columns (foldables, small tablets)
     * - Expanded: 3 columns (large tablets)
     */
    @Composable
    @ReadOnlyComposable
    fun gridColumns(windowSizeClass: WindowSizeClass): Int {
        return when (windowSizeClass.widthSizeClass) {
            WindowWidthSizeClass.Compact -> 1
            WindowWidthSizeClass.Medium -> 2
            WindowWidthSizeClass.Expanded -> 3
            else -> 1
        }
    }

    /**
     * Returns adaptive media card width based on screen size.
     */
    @Composable
    @ReadOnlyComposable
    fun mediaCardWidth(windowSizeClass: WindowSizeClass): Dp {
        return mediaCardWidthFor(windowSizeClass.widthSizeClass)
    }

    internal fun mediaCardWidthFor(widthSizeClass: WindowWidthSizeClass): Dp {
        return when (widthSizeClass) {
            WindowWidthSizeClass.Compact -> 120.dp
            WindowWidthSizeClass.Medium -> 98.dp
            WindowWidthSizeClass.Expanded -> 105.dp
            else -> 120.dp
        }
    }

    /**
     * Returns adaptive media card height based on screen size.
     */
    @Composable
    @ReadOnlyComposable
    fun mediaCardHeight(windowSizeClass: WindowSizeClass): Dp {
        return mediaCardHeightFor(windowSizeClass.widthSizeClass)
    }

    internal fun mediaCardHeightFor(widthSizeClass: WindowWidthSizeClass): Dp {
        return when (widthSizeClass) {
            WindowWidthSizeClass.Compact -> 180.dp
            WindowWidthSizeClass.Medium -> 147.dp
            WindowWidthSizeClass.Expanded -> 157.5.dp
            else -> 180.dp
        }
    }

    /**
     * Returns adaptive horizontal padding for content areas.
     */
    @Composable
    @ReadOnlyComposable
    fun contentHorizontalPadding(windowSizeClass: WindowSizeClass): Dp {
        return when (windowSizeClass.widthSizeClass) {
            WindowWidthSizeClass.Compact -> Spacing.md
            WindowWidthSizeClass.Medium -> Spacing.lg
            WindowWidthSizeClass.Expanded -> Spacing.xl
            else -> Spacing.md
        }
    }

    /**
     * Returns the detail screen poster width for horizontal layouts.
     * Portrait medium (foldable portrait) uses full-width vertical layout like phones.
     */
    @Composable
    fun detailPosterWidth(windowSizeClass: WindowSizeClass): Dp {
        val windowState = LocalMediaWindowState.current
        val availableWidth = availableContentWidth(windowSizeClass)
        return when {
            windowState.posture != MediaWindowPosture.FLAT -> 0.dp
            availableWidth < 720f -> 0.dp
            availableWidth >= 1000f -> 280.dp
            availableWidth >= 720f -> 200.dp
            else -> 0.dp
        }
    }

    /**
     * Returns whether detail screens should use horizontal layout.
     * Portrait medium (foldable portrait) uses vertical layout for better use of tall screen.
     */
    @Composable
    fun useHorizontalDetailLayout(windowSizeClass: WindowSizeClass): Boolean {
        val windowState = LocalMediaWindowState.current
        return windowState.posture != MediaWindowPosture.FLAT ||
            availableContentWidth(windowSizeClass) >= 720f
    }

    /**
     * Returns whether library screens should keep list and detail visible together.
     * Folded phones stay single-pane. Unfolded foldables and tablets get a
     * workspace layout, except medium portrait where a phone-like flow is less cramped.
     */
    @Composable
    fun useListDetailLayout(windowSizeClass: WindowSizeClass): Boolean {
        val windowState = LocalMediaWindowState.current
        return shouldUseTwoPaneContent(
            widthSizeClass = windowSizeClass.widthSizeClass,
            isLandscape = !windowState.isPortrait,
            hasVerticalSeparatingFold = windowState.hasVerticalSeparatingHinge,
            availableContentWidthDp = availableContentWidth(windowSizeClass),
            isTabletop = windowState.posture == MediaWindowPosture.TABLETOP
        )
    }

    @Composable
    private fun availableContentWidth(windowSizeClass: WindowSizeClass): Float {
        val windowState = LocalMediaWindowState.current
        val chromeWidth = LocalNavigationChromeWidthDp.current ?: run {
            val navigationType = navigationTypeFor(
                widthSizeClass = windowSizeClass.widthSizeClass,
                isPortrait = windowState.isPortrait,
                hasSeparatingFold = windowState.hasSeparatingHinge,
                availableWidthDp = windowState.widthDp,
                hasVerticalSeparatingFold = windowState.hasVerticalSeparatingHinge,
                isTabletop = windowState.posture == MediaWindowPosture.TABLETOP
            )
            when (navigationType) {
                NavigationType.NAVIGATION_RAIL -> 80f
                NavigationType.PERMANENT_NAVIGATION_DRAWER -> 184f
                else -> 0f
            }
        }
        return availableContentWidthFor(windowState.widthDp, chromeWidth)
    }

    internal fun availableContentWidthFor(windowWidthDp: Float, navigationChromeWidthDp: Float): Float =
        (windowWidthDp - navigationChromeWidthDp).coerceAtLeast(0f)

    /**
     * Returns the number of carousel items visible at once.
     */
    @Composable
    @ReadOnlyComposable
    fun carouselVisibleItems(windowSizeClass: WindowSizeClass): Int {
        return when (windowSizeClass.widthSizeClass) {
            WindowWidthSizeClass.Compact -> 3
            WindowWidthSizeClass.Medium -> 5
            WindowWidthSizeClass.Expanded -> 7
            else -> 3
        }
    }

    /**
     * Returns the dashboard section height for grid layouts.
     */
    @Composable
    @ReadOnlyComposable
    fun dashboardSectionHeight(windowSizeClass: WindowSizeClass): Dp {
        return when (windowSizeClass.widthSizeClass) {
            WindowWidthSizeClass.Compact -> 220.dp
            WindowWidthSizeClass.Medium -> 260.dp
            WindowWidthSizeClass.Expanded -> 280.dp
            else -> 220.dp
        }
    }
}
