package com.example.mediamanager.ui.screens.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.mediamanager.domain.model.MovieRelease
import com.example.mediamanager.ui.components.GradientBorderCard
import com.example.mediamanager.ui.components.adaptive.AdaptiveAlertDialog
import com.example.mediamanager.ui.components.adaptive.AdaptiveModalBottomSheet
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.Background
import com.example.mediamanager.ui.theme.Error
import com.example.mediamanager.ui.theme.Primary
import com.example.mediamanager.ui.theme.Radius
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.Surface
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.TextSecondary
import com.example.mediamanager.ui.theme.Warning
import com.example.mediamanager.util.formatFileSize

/**
 * Manual search sheet: shows rejection reasons and requires explicit confirmation (with
 * "Download Despite Rejections" for rejected releases) before grabbing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReleaseSearchSheet(
    state: ReleaseSearchState,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onGrab: (MovieRelease) -> Unit
) {
    var pending by remember { mutableStateOf<MovieRelease?>(null) }
    val busy = state.grabbingGuid != null
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { !busy }
    )

    AdaptiveModalBottomSheet(
        onDismissRequest = { if (!busy) onDismiss() },
        sheetState = sheetState,
        containerColor = Background
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Manual Search", style = AppTypography.Title2, color = TextPrimary, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss, enabled = !busy) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSecondary)
                }
            }
            Text(state.title, style = AppTypography.Headline, color = TextPrimary)
            Text(
                "Choose a release to send to your download client. The server controls importing and replacing existing files.",
                style = AppTypography.Caption,
                color = TextSecondary
            )
            Spacer(Modifier.size(Spacing.md))

            when {
                state.isLoading -> Box(Modifier.fillMaxWidth().heightIn(min = 200.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = Primary)
                        Spacer(Modifier.size(Spacing.sm))
                        Text("Searching indexers…", style = AppTypography.Body, color = TextSecondary)
                    }
                }
                state.error != null -> Column(Modifier.fillMaxWidth().padding(vertical = Spacing.md)) {
                    Text(state.error, style = AppTypography.Body, color = Error)
                    TextButton(onClick = onRetry) { Text("Retry Search", color = Primary) }
                }
                else -> {
                    state.grabError?.let {
                        Text(it, style = AppTypography.Caption, color = Error, modifier = Modifier.padding(bottom = Spacing.xs))
                    }
                    if (state.releases.isEmpty()) {
                        Text(
                            "No matching releases were returned.",
                            style = AppTypography.Body,
                            color = TextMuted,
                            modifier = Modifier.padding(vertical = Spacing.lg)
                        )
                    }
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 520.dp),
                        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                        contentPadding = PaddingValues(bottom = Spacing.sm)
                    ) {
                        itemsIndexed(
                            items = state.releases,
                            key = { index, it -> "$index-${it.guid}-${it.indexerId}" },
                            contentType = { _, _ -> "release" }
                        ) { _, release ->
                            ReleaseResultRow(
                                release = release,
                                isGrabbing = state.grabbingGuid == release.guid,
                                enabled = !busy,
                                onGrab = { pending = release }
                            )
                        }
                    }
                    TextButton(onClick = onRetry, enabled = !busy) { Text("Refresh Results", color = Primary) }
                }
            }
            Spacer(Modifier.size(Spacing.lg))
        }
    }

    pending?.let { release ->
        AdaptiveAlertDialog(
            onDismissRequest = { pending = null },
            containerColor = Surface,
            title = { Text("Download this release?", style = AppTypography.Title2, color = TextPrimary) },
            text = { Text(ReleaseRules.confirmationMessage(release), style = AppTypography.Body, color = TextSecondary) },
            confirmButton = {
                TextButton(onClick = { pending = null; onGrab(release) }) {
                    Text(ReleaseRules.confirmButtonLabel(release), color = if (release.rejected) Warning else Primary)
                }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancel", color = TextSecondary) } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReleaseResultRow(release: MovieRelease, isGrabbing: Boolean, enabled: Boolean, onGrab: () -> Unit) {
    GradientBorderCard(cornerRadius = Radius.md, contentPadding = PaddingValues(Spacing.sm)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                Text(
                    release.title,
                    style = AppTypography.Subheadline.copy(fontWeight = FontWeight.SemiBold),
                    color = TextPrimary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xxs), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                    QualityPill(release.quality)
                    CodecPill(release.size.formatFileSize())
                    CodecPill(if (release.age <= 0) "Today" else "${release.age}d")
                    release.seeders?.takeIf { release.protocol.equals("torrent", ignoreCase = true) }?.let {
                        CodecPill("$it seeds")
                    }
                    if (release.customFormatScore != 0) CodecPill("CF ${release.customFormatScore}")
                }
            }
            IconButton(onClick = onGrab, enabled = enabled && ReleaseRules.canGrab(release)) {
                if (isGrabbing) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = Primary, strokeWidth = 2.dp)
                } else {
                    Icon(
                        Icons.Default.Download,
                        contentDescription = "Download ${release.title}",
                        tint = if (release.rejected) TextMuted else Primary
                    )
                }
            }
        }
        if (release.indexer.isNotBlank()) {
            Text(release.indexer, style = AppTypography.Caption, color = Secondary)
        }
        if (release.rejected) {
            Text(
                ReleaseRules.rejectionSummary(release).ifBlank { "Rejected by the server." },
                style = AppTypography.Caption,
                color = Warning
            )
        }
    }
}
