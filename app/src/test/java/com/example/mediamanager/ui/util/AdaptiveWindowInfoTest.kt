package com.example.mediamanager.ui.util

import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveWindowInfoTest {

    @Test
    fun compactWindowsAlwaysUseBottomNavigation() {
        assertFalse(
            shouldUseNavigationRail(
                widthSizeClass = WindowWidthSizeClass.Compact,
                isPortrait = false,
                hasSeparatingFold = false
            )
        )
    }

    @Test
    fun narrowMediumPortraitUsesBottomNavigationButFoldEightWidthUsesRail() {
        assertFalse(
            shouldUseNavigationRail(
                widthSizeClass = WindowWidthSizeClass.Medium,
                isPortrait = true,
                hasSeparatingFold = false,
                availableWidthDp = 650f
            )
        )
        assertTrue(
            shouldUseNavigationRail(
                widthSizeClass = WindowWidthSizeClass.Medium,
                isPortrait = true,
                hasSeparatingFold = false,
                availableWidthDp = 778f
            )
        )
        assertTrue(
            shouldUseNavigationRail(
                widthSizeClass = WindowWidthSizeClass.Medium,
                isPortrait = false,
                hasSeparatingFold = false,
                availableWidthDp = 650f
            )
        )
    }

    @Test
    fun separatingFoldKeepsNavigationAwayFromHinge() {
        assertFalse(
            shouldUseNavigationRail(
                widthSizeClass = WindowWidthSizeClass.Expanded,
                isPortrait = false,
                hasSeparatingFold = true
            )
        )
    }

    @Test
    fun foldEightWideDisplayUsesRailWithoutSacrificingContentWidth() {
        assertEquals(
            NavigationType.NAVIGATION_RAIL,
            navigationTypeFor(
                widthSizeClass = WindowWidthSizeClass.Expanded,
                isPortrait = false,
                hasSeparatingFold = false,
                availableWidthDp = 1000f
            )
        )
    }

    @Test
    fun extraLargeWindowsUsePermanentLabeledNavigation() {
        assertEquals(
            NavigationType.PERMANENT_NAVIGATION_DRAWER,
            navigationTypeFor(
                widthSizeClass = WindowWidthSizeClass.Expanded,
                isPortrait = false,
                hasSeparatingFold = false,
                availableWidthDp = 1200f
            )
        )
    }

    @Test
    fun bookPostureUsesRailAndTabletopUsesBottomNavigation() {
        assertEquals(
            NavigationType.NAVIGATION_RAIL,
            navigationTypeFor(
                widthSizeClass = WindowWidthSizeClass.Expanded,
                isPortrait = true,
                hasSeparatingFold = true,
                hasVerticalSeparatingFold = true
            )
        )
        assertEquals(
            NavigationType.BOTTOM_NAVIGATION,
            navigationTypeFor(
                widthSizeClass = WindowWidthSizeClass.Expanded,
                isPortrait = false,
                hasSeparatingFold = true,
                isTabletop = true
            )
        )
    }

    @Test
    fun posturePolicyRecognizesBookTabletopAndFlatWindows() {
        assertEquals(MediaWindowPosture.FLAT, mediaWindowPostureFor(false, false))
        assertEquals(MediaWindowPosture.BOOK, mediaWindowPostureFor(false, true))
        assertEquals(MediaWindowPosture.TABLETOP, mediaWindowPostureFor(true, false))
        assertEquals(MediaWindowPosture.TABLETOP, mediaWindowPostureFor(true, true))
    }

    @Test
    fun posturePolicyTreatsOccludingHingesConsistently() {
        val verticalOccluding = MediaHingeInfo(
            bounds = Rect(400f, 0f, 424f, 1000f),
            isVertical = true,
            isSeparating = false,
            isOccluding = true,
            isHalfOpened = false
        )
        val horizontalOccluding = MediaHingeInfo(
            bounds = Rect(0f, 400f, 1000f, 424f),
            isVertical = false,
            isSeparating = false,
            isOccluding = true,
            isHalfOpened = false
        )
        val nonBlockingCrease = MediaHingeInfo(
            bounds = Rect(400f, 0f, 400f, 1000f),
            isVertical = true,
            isSeparating = false,
            isOccluding = false,
            isHalfOpened = false
        )
        assertEquals(MediaWindowPosture.BOOK, mediaWindowPostureForHinges(listOf(verticalOccluding)))
        assertEquals(MediaWindowPosture.TABLETOP, mediaWindowPostureForHinges(listOf(horizontalOccluding)))
        assertEquals(MediaWindowPosture.FLAT, mediaWindowPostureForHinges(listOf(nonBlockingCrease)))
    }

    @Test
    fun twoPaneContentCoversFoldablesAndLargeWindows() {
        assertFalse(
            shouldUseTwoPaneContent(
                widthSizeClass = WindowWidthSizeClass.Compact,
                isLandscape = false,
                hasVerticalSeparatingFold = false
            )
        )
        assertTrue(
            shouldUseTwoPaneContent(
                widthSizeClass = WindowWidthSizeClass.Medium,
                isLandscape = true,
                hasVerticalSeparatingFold = false
            )
        )
        assertTrue(
            shouldUseTwoPaneContent(
                widthSizeClass = WindowWidthSizeClass.Compact,
                isLandscape = false,
                hasVerticalSeparatingFold = false,
                isTabletop = true
            )
        )
        assertFalse(
            shouldUseTwoPaneContent(
                widthSizeClass = WindowWidthSizeClass.Expanded,
                isLandscape = true,
                hasVerticalSeparatingFold = false,
                availableContentWidthDp = 680f
            )
        )
        assertTrue(
            shouldUseTwoPaneContent(
                widthSizeClass = WindowWidthSizeClass.Expanded,
                isLandscape = false,
                hasVerticalSeparatingFold = false
            )
        )
        assertTrue(
            shouldUseTwoPaneContent(
                widthSizeClass = WindowWidthSizeClass.Compact,
                isLandscape = false,
                hasVerticalSeparatingFold = true
            )
        )
    }
}
