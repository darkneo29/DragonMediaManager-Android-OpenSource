package com.example.mediamanager.wear.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.ScalingLazyListAnchorType
import androidx.wear.compose.foundation.lazy.ScalingLazyListScope
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.Vignette
import androidx.wear.compose.material.VignettePosition

/**
 * Shared watch list chrome so every scrollable screen exposes the current time,
 * edge treatment, and scroll position consistently.
 */
@Composable
internal fun WearListScreen(
    modifier: Modifier = Modifier,
    anchorType: ScalingLazyListAnchorType = ScalingLazyListAnchorType.ItemCenter,
    content: ScalingLazyListScope.() -> Unit
) {
    val listState = rememberScalingLazyListState()

    Scaffold(
        modifier = modifier,
        timeText = { TimeText() },
        vignette = { Vignette(vignettePosition = VignettePosition.TopAndBottom) },
        positionIndicator = { PositionIndicator(scalingLazyListState = listState) }
    ) {
        ScalingLazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            anchorType = anchorType,
            content = content
        )
    }
}
