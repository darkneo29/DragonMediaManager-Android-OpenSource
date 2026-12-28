package com.example.mediamanager.ui.components.adaptive

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import com.example.mediamanager.ui.util.MediaHingeInfo
import com.example.mediamanager.ui.util.MediaWindowPosture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptivePaneGeometryTest {

    @Test
    fun nestedBookLayoutTranslatesAnOffCenterWindowHinge() {
        val partition = calculatePanePartition(
            rootWidthPx = 900f,
            rootHeightPx = 1200f,
            originX = 80f,
            originY = 160f,
            hinge = hinge(Rect(500f, 0f, 524f, 1400f), isVertical = true)
        )

        assertTrue(partition.hasVerticalSplit)
        assertEquals(420f, partition.startWidthPx)
        assertEquals(444f, partition.endStartPx)
        assertFalse(partition.hasHorizontalSplit)
    }

    @Test
    fun tabletopLayoutTranslatesAppBarOffsetAndPreservesHingeHeight() {
        val partition = calculatePanePartition(
            rootWidthPx = 1000f,
            rootHeightPx = 1300f,
            originX = 0f,
            originY = 120f,
            hinge = hinge(Rect(0f, 720f, 1000f, 752f), isVertical = false)
        )

        assertTrue(partition.hasHorizontalSplit)
        assertEquals(600f, partition.topHeightPx)
        assertEquals(632f, partition.bottomStartPx)
        assertFalse(partition.hasVerticalSplit)
    }

    @Test
    fun hingeOutsideNestedLayoutDoesNotSplitIt() {
        val partition = calculatePanePartition(
            rootWidthPx = 400f,
            rootHeightPx = 800f,
            originX = 600f,
            originY = 0f,
            hinge = hinge(Rect(500f, 0f, 520f, 900f), isVertical = true)
        )

        assertFalse(partition.hasVerticalSplit)
        assertEquals(400f, partition.startWidthPx)
        assertEquals(400f, partition.endStartPx)
    }

    @Test
    fun overlayOriginTranslatesDialogCoordinatesIntoSplitScreenActivitySpace() {
        val translated = translateOriginToActivityWindow(
            positionInOwnWindow = Offset(1000f, 120f),
            ownWindowOriginOnScreen = Offset(0f, 0f),
            activityWindowOriginOnScreen = Offset(1000f, 40f)
        )
        assertEquals(Offset(0f, 80f), translated)
    }

    @Test
    fun tabletopPopupMaxHeightUsesActualHorizontalHingeBounds() {
        val bounded = adaptivePopupMaxHeightDp(
            windowHeightDp = 900f,
            posture = MediaWindowPosture.TABLETOP,
            horizontalHingeTopDp = 320f,
            horizontalHingeBottomDp = 352f
        )
        // Smaller physical half is top (320dp) minus 32dp clearance = 288dp
        assertEquals(288.dp, bounded)

        val flat = adaptivePopupMaxHeightDp(
            windowHeightDp = 800f,
            posture = MediaWindowPosture.FLAT
        )
        assertEquals(520.dp, flat)
    }

    private fun hinge(bounds: Rect, isVertical: Boolean) = MediaHingeInfo(
        bounds = bounds,
        isVertical = isVertical,
        isSeparating = true,
        isOccluding = true,
        isHalfOpened = true
    )
}
