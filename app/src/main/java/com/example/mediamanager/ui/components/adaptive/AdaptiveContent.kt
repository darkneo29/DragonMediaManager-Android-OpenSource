package com.example.mediamanager.ui.components.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.mediamanager.ui.theme.LocalNavigationChromeWidthDp
import com.example.mediamanager.ui.util.LocalActivityDecorView
import com.example.mediamanager.ui.util.LocalMediaWindowState
import com.example.mediamanager.ui.util.MediaWindowPosture
import kotlin.math.abs

enum class AdaptivePanePreference {
    START,
    END,
    TOP,
    BOTTOM,
    LARGEST,
    CONTROLS
}

private data class PaneGeometry(
    val width: Dp,
    val height: Dp,
    val startWidth: Dp,
    val endWidth: Dp,
    val topHeight: Dp,
    val bottomHeight: Dp,
    val verticalHingeWidth: Dp,
    val horizontalHingeHeight: Dp,
    val hasVerticalSplit: Boolean,
    val hasHorizontalSplit: Boolean
)

private data class SafePane(
    val x: Dp,
    val y: Dp,
    val width: Dp,
    val height: Dp
)

internal data class PanePartition(
    val startWidthPx: Float,
    val endStartPx: Float,
    val topHeightPx: Float,
    val bottomStartPx: Float,
    val hasVerticalSplit: Boolean,
    val hasHorizontalSplit: Boolean
)

/** Pure coordinate translation used by the layout and exercised by unit tests. */
internal fun calculatePanePartition(
    rootWidthPx: Float,
    rootHeightPx: Float,
    originX: Float,
    originY: Float,
    hinge: com.example.mediamanager.ui.util.MediaHingeInfo?
): PanePartition {
    val hingeLeft = (hinge?.bounds?.left ?: 0f) - originX
    val hingeRight = (hinge?.bounds?.right ?: 0f) - originX
    val hingeTop = (hinge?.bounds?.top ?: 0f) - originY
    val hingeBottom = (hinge?.bounds?.bottom ?: 0f) - originY
    val isPhysicalSplit = hinge != null &&
        (hinge.isSeparating || hinge.isOccluding || hinge.isHalfOpened)
    val verticalIntersects = hinge?.isVertical == true && isPhysicalSplit &&
        hingeRight > 0f && hingeLeft < rootWidthPx
    val horizontalIntersects = hinge?.isVertical == false && isPhysicalSplit &&
        hingeBottom > 0f && hingeTop < rootHeightPx

    return PanePartition(
        startWidthPx = if (verticalIntersects) hingeLeft.coerceIn(0f, rootWidthPx) else rootWidthPx,
        endStartPx = if (verticalIntersects) hingeRight.coerceIn(0f, rootWidthPx) else rootWidthPx,
        topHeightPx = if (horizontalIntersects) hingeTop.coerceIn(0f, rootHeightPx) else rootHeightPx,
        bottomStartPx = if (horizontalIntersects) hingeBottom.coerceIn(0f, rootHeightPx) else rootHeightPx,
        hasVerticalSplit = verticalIntersects,
        hasHorizontalSplit = horizontalIntersects
    )
}

/**
 * Centers and caps single-pane content. A screen that has no meaningful secondary
 * pane stays fully usable in one physical pane instead of straddling a hinge.
 */
@Composable
fun AdaptiveContent(
    modifier: Modifier = Modifier,
    maxWidth: Dp = 1200.dp,
    panePreference: AdaptivePanePreference = AdaptivePanePreference.LARGEST,
    content: @Composable BoxScope.(Modifier) -> Unit
) {
    HingeAwareBox(modifier = modifier.fillMaxSize()) { geometry ->
        val pane = geometry.safePane(panePreference)
        Box(
            modifier = Modifier
                .offset(x = pane.x, y = pane.y)
                .width(pane.width)
                .height(pane.height),
            contentAlignment = Alignment.TopCenter
        ) {
            content(
                Modifier
                    .widthIn(max = maxWidth)
                    .fillMaxWidth()
                    .fillMaxHeight()
            )
        }
    }
}

/**
 * Exact book-posture split. The physical hinge's actual window bounds determine
 * both pane widths; an off-centre hinge is never approximated with equal weights.
 */
@Composable
fun AdaptivePaneRow(
    firstPane: @Composable (Modifier) -> Unit,
    secondPane: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
    firstWeight: Float = 0.4f,
    secondWeight: Float = 0.6f,
    gutter: Dp = 0.dp
) {
    HingeAwareBox(modifier = modifier) { geometry ->
        if (geometry.hasVerticalSplit) {
            firstPane(
                Modifier
                    .width(geometry.startWidth)
                    .fillMaxHeight()
            )
            secondPane(
                Modifier
                    .offset(x = geometry.startWidth + geometry.verticalHingeWidth)
                    .width(geometry.endWidth)
                    .fillMaxHeight()
            )
        } else {
            Row(modifier = Modifier.fillMaxSize()) {
                firstPane(Modifier.weight(firstWeight).fillMaxHeight())
                if (gutter > 0.dp) {
                    Box(Modifier.width(gutter).fillMaxHeight())
                }
                secondPane(Modifier.weight(secondWeight).fillMaxHeight())
            }
        }
    }
}

/** Exact tabletop split with the upper and lower physical areas kept independent. */
@Composable
fun AdaptivePaneColumn(
    firstPane: @Composable (Modifier) -> Unit,
    secondPane: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
    firstWeight: Float = 0.5f,
    secondWeight: Float = 0.5f,
    gutter: Dp = 0.dp
) {
    HingeAwareBox(modifier = modifier) { geometry ->
        if (geometry.hasHorizontalSplit) {
            firstPane(
                Modifier
                    .fillMaxWidth()
                    .height(geometry.topHeight)
            )
            secondPane(
                Modifier
                    .offset(y = geometry.topHeight + geometry.horizontalHingeHeight)
                    .fillMaxWidth()
                    .height(geometry.bottomHeight)
            )
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                firstPane(Modifier.weight(firstWeight).fillMaxWidth())
                if (gutter > 0.dp) {
                    Box(Modifier.height(gutter).fillMaxWidth())
                }
                secondPane(Modifier.weight(secondWeight).fillMaxWidth())
            }
        }
    }
}

/**
 * Canonical supporting layout used by feature screens. Book posture uses left/right,
 * tabletop uses content above and controls below, and flat wide windows use a row.
 */
@Composable
fun AdaptiveSupportingPaneLayout(
    primaryPane: @Composable (Modifier) -> Unit,
    supportingPane: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
    useSideBySideWhenFlat: Boolean = true,
    primaryWeight: Float = 0.6f,
    supportingWeight: Float = 0.4f,
    gutter: Dp = 16.dp
) {
    when (LocalMediaWindowState.current.posture) {
        MediaWindowPosture.BOOK -> AdaptivePaneRow(
            modifier = modifier,
            firstPane = primaryPane,
            secondPane = supportingPane,
            firstWeight = primaryWeight,
            secondWeight = supportingWeight
        )
        MediaWindowPosture.TABLETOP -> AdaptivePaneColumn(
            modifier = modifier,
            firstPane = primaryPane,
            secondPane = supportingPane,
            firstWeight = primaryWeight,
            secondWeight = supportingWeight
        )
        MediaWindowPosture.FLAT -> if (useSideBySideWhenFlat) {
            AdaptivePaneRow(
                modifier = modifier,
                firstPane = primaryPane,
                secondPane = supportingPane,
                firstWeight = primaryWeight,
                secondWeight = supportingWeight,
                gutter = gutter
            )
        } else {
            AdaptivePaneColumn(
                modifier = modifier,
                firstPane = primaryPane,
                secondPane = supportingPane,
                firstWeight = primaryWeight,
                secondWeight = supportingWeight,
                gutter = gutter
            )
        }
    }
}

/** Wrap-content variant for headers, filters, and sheet contents. */
@Composable
fun AdaptiveInlineContent(
    modifier: Modifier = Modifier,
    maxWidth: Dp = 1000.dp,
    panePreference: AdaptivePanePreference = AdaptivePanePreference.LARGEST,
    content: @Composable BoxScope.(Modifier) -> Unit
) {
    HingeAwareBox(modifier = modifier.fillMaxWidth()) { geometry ->
        val pane = geometry.safePane(panePreference)
        Box(
            modifier = Modifier
                .offset(x = pane.x)
                .width(pane.width),
            contentAlignment = Alignment.TopCenter
        ) {
            content(Modifier.widthIn(max = maxWidth).fillMaxWidth())
        }
    }
}

/**
 * Detail layouts become visual/details rows on flat wide displays, left/right panes
 * in book posture, and content/controls columns in tabletop posture.
 */
@Composable
fun AdaptiveDetailPaneRow(
    firstPaneWidth: Dp,
    firstPane: @Composable (Modifier) -> Unit,
    secondPane: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier
) {
    when (LocalMediaWindowState.current.posture) {
        MediaWindowPosture.BOOK -> AdaptivePaneRow(
            firstPane = firstPane,
            secondPane = secondPane,
            modifier = modifier,
            firstWeight = 1f,
            secondWeight = 1f
        )
        MediaWindowPosture.TABLETOP -> AdaptivePaneColumn(
            firstPane = firstPane,
            secondPane = secondPane,
            modifier = modifier,
            firstWeight = 1f,
            secondWeight = 1f
        )
        MediaWindowPosture.FLAT -> Row(modifier = modifier) {
            firstPane(Modifier.width(firstPaneWidth).fillMaxHeight())
            secondPane(Modifier.weight(1f).fillMaxHeight())
        }
    }
}

/** Keeps modal-sheet controls in the reachable Fold8 pane. */
@Composable
fun AdaptiveSheetContent(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.(Modifier) -> Unit
) {
    HingeAwareBox(modifier = modifier.fillMaxWidth()) { geometry ->
        val pane = geometry.safePane(AdaptivePanePreference.CONTROLS)
        val maxHeight = if (geometry.hasHorizontalSplit) pane.height else geometry.height
        Box(
            modifier = Modifier
                .offset(x = pane.x)
                .width(pane.width)
                .heightIn(max = maxHeight),
            contentAlignment = Alignment.TopCenter
        ) {
            content(Modifier.fillMaxWidth())
        }
    }
}

/**
 * Translates a composable's origin inside its own window (e.g., a DialogWindow or ModalBottomSheet)
 * into the Activity window coordinate space used by `FoldingFeature.bounds`.
 */
internal fun translateOriginToActivityWindow(
    positionInOwnWindow: Offset,
    ownWindowOriginOnScreen: Offset,
    activityWindowOriginOnScreen: Offset
): Offset = Offset(
    x = positionInOwnWindow.x + (ownWindowOriginOnScreen.x - activityWindowOriginOnScreen.x),
    y = positionInOwnWindow.y + (ownWindowOriginOnScreen.y - activityWindowOriginOnScreen.y)
)

/** Pure popup height calculation so tabletop menus stay within a single physical half. */
internal fun adaptivePopupMaxHeightDp(
    windowHeightDp: Float,
    posture: MediaWindowPosture,
    horizontalHingeTopDp: Float? = null,
    horizontalHingeBottomDp: Float? = null
): Dp {
    return if (posture == MediaWindowPosture.TABLETOP) {
        val hingeBoundedHalfDp = if (horizontalHingeTopDp != null && horizontalHingeBottomDp != null) {
            val topHalf = horizontalHingeTopDp.coerceAtLeast(0f)
            val bottomHalf = (windowHeightDp - horizontalHingeBottomDp).coerceAtLeast(0f)
            val usableHalf = when {
                topHalf > 0f && bottomHalf > 0f -> minOf(topHalf, bottomHalf)
                else -> maxOf(topHalf, bottomHalf)
            }
            (usableHalf - 32f).coerceAtLeast(160f)
        } else {
            (windowHeightDp / 2f - 40f).coerceAtLeast(160f)
        }
        hingeBoundedHalfDp.dp
    } else {
        (windowHeightDp * 0.65f).coerceIn(240f, 520f).dp
    }
}

/** Conservative maximum that prevents long menus from spanning a tabletop crease. */
@Composable
fun adaptivePopupMaxHeight(): Dp {
    val windowState = LocalMediaWindowState.current
    val density = LocalDensity.current
    val horizontalHinge = windowState.horizontalSeparatingHinge
    val hingeTopDp = horizontalHinge?.let { with(density) { it.bounds.top.toDp().value } }
    val hingeBottomDp = horizontalHinge?.let { with(density) { it.bounds.bottom.toDp().value } }
    return adaptivePopupMaxHeightDp(
        windowHeightDp = windowState.heightDp,
        posture = windowState.posture,
        horizontalHingeTopDp = hingeTopDp,
        horizontalHingeBottomDp = hingeBottomDp
    )
}

@Composable
private fun HingeAwareBox(
    modifier: Modifier,
    content: @Composable BoxScope.(PaneGeometry) -> Unit
) {
    val windowState = LocalMediaWindowState.current
    val density = LocalDensity.current
    val hostView = LocalView.current
    val activityDecorView = LocalActivityDecorView.current
    val isOverlayWindow = activityDecorView != null && hostView.rootView !== activityDecorView.rootView
    val initialOriginX = if (isOverlayWindow) {
        0f
    } else {
        with(density) { (LocalNavigationChromeWidthDp.current ?: 0f).dp.toPx() }
    }
    var origin by remember(isOverlayWindow, initialOriginX) {
        mutableStateOf(Offset(x = initialOriginX, y = 0f))
    }
    val hostScreen = remember { IntArray(2) }
    val activityScreen = remember { IntArray(2) }

    BoxWithConstraints(
        modifier = modifier.onGloballyPositioned { coordinates ->
            val localInWindow = coordinates.positionInWindow()
            val updated = if (isOverlayWindow) {
                hostView.rootView.getLocationOnScreen(hostScreen)
                activityDecorView!!.rootView.getLocationOnScreen(activityScreen)
                translateOriginToActivityWindow(
                    positionInOwnWindow = localInWindow,
                    ownWindowOriginOnScreen = Offset(hostScreen[0].toFloat(), hostScreen[1].toFloat()),
                    activityWindowOriginOnScreen = Offset(activityScreen[0].toFloat(), activityScreen[1].toFloat())
                )
            } else {
                localInWindow
            }
            if (abs(updated.x - origin.x) > 0.5f || abs(updated.y - origin.y) > 0.5f) {
                origin = updated
            }
        }
    ) {
        val rootWidthPx = with(density) { maxWidth.toPx() }
        val rootHeightPx = with(density) { maxHeight.toPx() }
        val hinge = windowState.activeSeparatingHinge
        val partition = calculatePanePartition(
            rootWidthPx = rootWidthPx,
            rootHeightPx = rootHeightPx,
            originX = origin.x,
            originY = origin.y,
            hinge = hinge
        )
        val geometry = PaneGeometry(
            width = maxWidth,
            height = maxHeight,
            startWidth = with(density) { partition.startWidthPx.toDp() },
            endWidth = with(density) { (rootWidthPx - partition.endStartPx).coerceAtLeast(0f).toDp() },
            topHeight = with(density) { partition.topHeightPx.toDp() },
            bottomHeight = with(density) { (rootHeightPx - partition.bottomStartPx).coerceAtLeast(0f).toDp() },
            verticalHingeWidth = with(density) {
                (partition.endStartPx - partition.startWidthPx).coerceAtLeast(0f).toDp()
            },
            horizontalHingeHeight = with(density) {
                (partition.bottomStartPx - partition.topHeightPx).coerceAtLeast(0f).toDp()
            },
            hasVerticalSplit = partition.hasVerticalSplit,
            hasHorizontalSplit = partition.hasHorizontalSplit
        )
        content(geometry)
    }
}

private fun PaneGeometry.safePane(preference: AdaptivePanePreference): SafePane {
    if (hasVerticalSplit) {
        val useEnd = when (preference) {
            AdaptivePanePreference.END,
            AdaptivePanePreference.BOTTOM,
            AdaptivePanePreference.CONTROLS -> true
            AdaptivePanePreference.LARGEST -> endWidth > startWidth
            else -> false
        }
        return if (useEnd) {
            SafePane(
                x = startWidth + verticalHingeWidth,
                y = 0.dp,
                width = endWidth,
                height = height
            )
        } else {
            SafePane(0.dp, 0.dp, startWidth, height)
        }
    }
    if (hasHorizontalSplit) {
        val useBottom = when (preference) {
            AdaptivePanePreference.BOTTOM,
            AdaptivePanePreference.END,
            AdaptivePanePreference.CONTROLS -> true
            AdaptivePanePreference.LARGEST -> bottomHeight > topHeight
            else -> false
        }
        return if (useBottom) {
            SafePane(
                x = 0.dp,
                y = topHeight + horizontalHingeHeight,
                width = width,
                height = bottomHeight
            )
        } else {
            SafePane(0.dp, 0.dp, width, topHeight)
        }
    }
    return SafePane(0.dp, 0.dp, width, height)
}
