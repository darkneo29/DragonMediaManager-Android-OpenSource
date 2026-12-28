package com.example.mediamanager.ui.components.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.mediamanager.ui.theme.Surface
import com.example.mediamanager.ui.util.ContentType
import com.example.mediamanager.ui.util.LocalMediaWindowState
import com.example.mediamanager.ui.util.MediaWindowPosture

/**
 * A responsive list-detail layout that adapts based on content type.
 *
 * - SINGLE_PANE (phones): Only shows the list content. Detail navigation is handled externally.
 * - DUAL_PANE (tablets/foldables): Shows list and detail side by side.
 *
 * @param contentType The content type determining single or dual pane layout.
 * @param listContent The list content composable (e.g., movie/TV show grid).
 * @param detailContent The detail content composable (e.g., movie/show detail view).
 * @param hasSelection Whether an item is currently selected for the detail view.
 * @param listPaneWeight The weight/proportion of the list pane in dual pane mode.
 * @param detailPaneWeight The weight/proportion of the detail pane in dual pane mode.
 */
@Composable
fun ListDetailLayout(
    contentType: ContentType,
    listContent: @Composable () -> Unit,
    detailContent: @Composable () -> Unit,
    hasSelection: Boolean,
    modifier: Modifier = Modifier,
    listPaneWeight: Float = 0.4f,
    detailPaneWeight: Float = 0.6f,
    emptyDetailContent: @Composable () -> Unit = { DefaultEmptyDetailPane() }
) {
    when (contentType) {
        ContentType.SINGLE_PANE -> {
            // Single pane: just show the list, detail is handled by navigation
            Box(modifier = modifier.fillMaxSize()) {
                listContent()
            }
        }

        ContentType.DUAL_PANE -> {
            when (LocalMediaWindowState.current.posture) {
                MediaWindowPosture.BOOK -> AdaptivePaneRow(
                    modifier = modifier.fillMaxSize(),
                    firstWeight = listPaneWeight,
                    secondWeight = detailPaneWeight,
                    firstPane = { paneModifier ->
                        Box(modifier = paneModifier) { listContent() }
                    },
                    secondPane = { paneModifier ->
                        DetailPane(
                            modifier = paneModifier,
                            hasSelection = hasSelection,
                            detailContent = detailContent,
                            emptyDetailContent = emptyDetailContent
                        )
                    }
                )
                MediaWindowPosture.TABLETOP -> AdaptivePaneColumn(
                    modifier = modifier.fillMaxSize(),
                    firstPane = { paneModifier ->
                        DetailPane(
                            modifier = paneModifier,
                            hasSelection = hasSelection,
                            detailContent = detailContent,
                            emptyDetailContent = emptyDetailContent
                        )
                    },
                    secondPane = { paneModifier ->
                        Box(modifier = paneModifier) { listContent() }
                    }
                )
                MediaWindowPosture.FLAT -> AdaptivePaneRow(
                    modifier = modifier.fillMaxSize(),
                    firstWeight = listPaneWeight,
                    secondWeight = detailPaneWeight,
                    firstPane = { paneModifier ->
                        Box(modifier = paneModifier) { listContent() }
                    },
                    secondPane = { paneModifier ->
                        DetailPane(
                            modifier = paneModifier,
                            hasSelection = hasSelection,
                            detailContent = detailContent,
                            emptyDetailContent = emptyDetailContent
                        )
                    }
                )
            }
        }
    }
}

/**
 * A simpler dual-pane layout for screens that always have content on both sides
 * (e.g., Dashboard with trending + server widget).
 */
@Composable
fun TwoPaneLayout(
    contentType: ContentType,
    primaryContent: @Composable () -> Unit,
    secondaryContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    primaryWeight: Float = 0.6f,
    secondaryWeight: Float = 0.4f
) {
    when (contentType) {
        ContentType.SINGLE_PANE -> {
            // Single pane: stack content vertically (handled by the caller)
            Box(modifier = modifier.fillMaxSize()) {
                primaryContent()
            }
        }

        ContentType.DUAL_PANE -> {
            when (LocalMediaWindowState.current.posture) {
                MediaWindowPosture.BOOK -> AdaptivePaneRow(
                    modifier = modifier.fillMaxSize(),
                    firstWeight = primaryWeight,
                    secondWeight = secondaryWeight,
                    firstPane = { paneModifier -> Box(paneModifier) { primaryContent() } },
                    secondPane = { paneModifier -> Box(paneModifier) { secondaryContent() } }
                )
                MediaWindowPosture.TABLETOP -> AdaptivePaneColumn(
                    modifier = modifier.fillMaxSize(),
                    firstWeight = primaryWeight,
                    secondWeight = secondaryWeight,
                    firstPane = { paneModifier -> Box(paneModifier) { primaryContent() } },
                    secondPane = { paneModifier -> Box(paneModifier) { secondaryContent() } }
                )
                MediaWindowPosture.FLAT -> AdaptivePaneRow(
                    modifier = modifier.fillMaxSize(),
                    firstWeight = primaryWeight,
                    secondWeight = secondaryWeight,
                    gutter = 16.dp,
                    firstPane = { paneModifier -> Box(paneModifier) { primaryContent() } },
                    secondPane = { paneModifier -> Box(paneModifier) { secondaryContent() } }
                )
            }
        }
    }
}

@Composable
private fun DetailPane(
    modifier: Modifier,
    hasSelection: Boolean,
    detailContent: @Composable () -> Unit,
    emptyDetailContent: @Composable () -> Unit
) {
    Box(modifier = modifier.background(Surface)) {
        if (hasSelection) {
            detailContent()
        } else {
            emptyDetailContent()
        }
    }
}

@Composable
private fun DefaultEmptyDetailPane() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.material3.Text(
            text = "Select an item to view details",
            style = com.example.mediamanager.ui.theme.AppTypography.Body,
            color = com.example.mediamanager.ui.theme.TextMuted
        )
    }
}
