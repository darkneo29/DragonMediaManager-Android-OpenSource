package com.example.mediamanager.ui.theme

import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class AdaptiveDimensionsTest {

    @Test
    fun compactMediaCardsKeepPhoneSize() {
        assertEquals(
            120.dp,
            AdaptiveDimensions.mediaCardWidthFor(WindowWidthSizeClass.Compact)
        )
        assertEquals(
            180.dp,
            AdaptiveDimensions.mediaCardHeightFor(WindowWidthSizeClass.Compact)
        )
    }

    @Test
    fun unfoldedMediaCardsAreThirtyPercentSmaller() {
        assertEquals(
            98.dp,
            AdaptiveDimensions.mediaCardWidthFor(WindowWidthSizeClass.Medium)
        )
        assertEquals(
            147.dp,
            AdaptiveDimensions.mediaCardHeightFor(WindowWidthSizeClass.Medium)
        )
        assertEquals(
            105.dp,
            AdaptiveDimensions.mediaCardWidthFor(WindowWidthSizeClass.Expanded)
        )
        assertEquals(
            157.5.dp,
            AdaptiveDimensions.mediaCardHeightFor(WindowWidthSizeClass.Expanded)
        )
    }

    @Test
    fun availableContentWidthOnlySubtractsVisibleNavigationChrome() {
        assertEquals(760f, AdaptiveDimensions.availableContentWidthFor(760f, 0f))
        assertEquals(680f, AdaptiveDimensions.availableContentWidthFor(760f, 80f))
        assertEquals(1016f, AdaptiveDimensions.availableContentWidthFor(1200f, 184f))
        assertEquals(0f, AdaptiveDimensions.availableContentWidthFor(40f, 80f))
    }
}
