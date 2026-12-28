package com.example.mediamanager.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mediamanager.domain.library.MediaFileRecovery
import com.example.mediamanager.domain.library.MediaFileRecoveryState
import com.example.mediamanager.domain.library.MediaFileTarget
import com.example.mediamanager.domain.library.RecoveryStepStatus
import com.example.mediamanager.domain.model.Episode
import com.example.mediamanager.domain.model.displayTitle
import com.example.mediamanager.domain.model.episodeCode
import com.example.mediamanager.ui.components.GlowingButton
import com.example.mediamanager.ui.components.GlowingButtonVariant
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
import com.example.mediamanager.ui.theme.Success
import com.example.mediamanager.ui.theme.Surface
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.TextSecondary
import com.example.mediamanager.ui.theme.Warning

private enum class FileAction { DELETE_ONLY, REPLACE }

/**
 * File management sheet (iOS `MediaFileManagementSheet`): Delete & Search Again (with optional
 * blocklisting of the exact original release), Manual Search (keep file) and Delete File Only,
 * each confirmed first, with step-by-step progress and resumable retries.
 *
 * @param onManualSearchMovie Opens the movie manual search (movie targets)
 * @param onManualSearchEpisode Opens manual search for one episode in the file (episode targets)
 * @param onFileDeleted Called once the file deletion is confirmed by the server
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaFileManagementSheet(
    target: MediaFileTarget,
    onDismiss: () -> Unit,
    onFileDeleted: () -> Unit,
    onManualSearchMovie: () -> Unit,
    onManualSearchEpisode: (Episode) -> Unit,
    viewModel: MediaFileManagementViewModel = hiltViewModel(key = "media-file-management")
) {
    LaunchedEffect(target) { viewModel.start(target) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val current = state?.takeIf { viewModel.target == target }
    val working = current?.isWorking == true
    var blockBadRelease by remember(target) { mutableStateOf(true) }
    var pendingAction by remember(target) { mutableStateOf<FileAction?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = { !working })

    AdaptiveModalBottomSheet(
        onDismissRequest = { if (!working) onDismiss() },
        sheetState = sheetState,
        containerColor = Background
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Manage File", style = AppTypography.Title2, color = TextPrimary, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss, enabled = !working) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSecondary)
                }
            }

            GradientBorderCard(cornerRadius = Radius.md, contentPadding = PaddingValues(Spacing.md)) {
                Text(target.title, style = AppTypography.Headline, color = TextPrimary)
                Text(target.fileName, style = AppTypography.Subheadline, color = TextSecondary)
                if (current != null && current.episodes.isNotEmpty()) {
                    Text(
                        "Episodes in this file: " + current.episodes.joinToString(", ") { it.episodeCode },
                        style = AppTypography.Caption,
                        color = TextMuted
                    )
                }
            }

            when {
                current == null || current.isPreparing -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = Primary, strokeWidth = 2.dp)
                    Spacer(Modifier.width(Spacing.sm))
                    Text("Checking file and download history…", style = AppTypography.Body, color = TextSecondary)
                }
                current.completed -> CompletedSection(target, current, onDismiss)
                else -> {
                    if (!current.hasStarted) {
                        ActionSections(
                            target = target,
                            state = current,
                            blockBadRelease = blockBadRelease,
                            onBlockChange = { blockBadRelease = it },
                            onRecheck = viewModel::recheckHistory,
                            onReplace = { pendingAction = FileAction.REPLACE },
                            onDeleteOnly = { pendingAction = FileAction.DELETE_ONLY },
                            onManualSearchMovie = onManualSearchMovie,
                            onManualSearchEpisode = onManualSearchEpisode
                        )
                    } else {
                        StepProgress(current)
                    }
                    current.errorMessage?.let { error ->
                        Text(error, style = AppTypography.Body, color = Error)
                        GlowingButton(
                            text = "Retry Unfinished Steps",
                            onClick = { viewModel.recover(blockRelease = false, search = false, onFileDeleted = onFileDeleted) },
                            enabled = !working
                        )
                    }
                    if (working) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(18.dp), color = Primary, strokeWidth = 2.dp)
                            Spacer(Modifier.width(Spacing.sm))
                            Text("Updating ${target.serviceName}…", style = AppTypography.Body, color = TextSecondary)
                        }
                    }
                }
            }
            Spacer(Modifier.size(Spacing.lg))
        }
    }

    val action = pendingAction
    if (action != null && current != null) {
        val replace = action == FileAction.REPLACE
        AdaptiveAlertDialog(
            onDismissRequest = { pendingAction = null },
            containerColor = Surface,
            title = { Text("Remove this file?", style = AppTypography.Title2, color = TextPrimary) },
            text = {
                Text(
                    MediaFileRecovery.confirmationMessage(target, current, replace, blockBadRelease),
                    style = AppTypography.Body,
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingAction = null
                    viewModel.recover(
                        blockRelease = replace && blockBadRelease && current.matchedRelease != null,
                        search = replace,
                        onFileDeleted = onFileDeleted
                    )
                }) {
                    Text(if (replace) "Delete & Search Again" else "Delete File Only", color = Error)
                }
            },
            dismissButton = { TextButton(onClick = { pendingAction = null }) { Text("Cancel", color = TextSecondary) } }
        )
    }
}

@Composable
private fun ActionSections(
    target: MediaFileTarget,
    state: MediaFileRecoveryState,
    blockBadRelease: Boolean,
    onBlockChange: (Boolean) -> Unit,
    onRecheck: () -> Unit,
    onReplace: () -> Unit,
    onDeleteOnly: () -> Unit,
    onManualSearchMovie: () -> Unit,
    onManualSearchEpisode: (Episode) -> Unit
) {
    SheetSection("Replace a bad copy") {
        state.matchedRelease?.let { release ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Blocklist the original release",
                    style = AppTypography.Body,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = blockBadRelease,
                    onCheckedChange = onBlockChange,
                    colors = SwitchDefaults.colors(checkedTrackColor = Primary)
                )
            }
            Text(release.sourceTitle, style = AppTypography.Caption, color = TextSecondary)
            Text(
                "Blocklisting avoids this release. Your server may also start its own replacement search.",
                style = AppTypography.Caption,
                color = TextMuted
            )
        }
        state.preparationMessage?.let { message ->
            Text(message, style = AppTypography.Caption, color = TextMuted)
            TextButton(onClick = onRecheck) { Text("Recheck Download History", color = Secondary) }
        }
        GlowingButton(
            text = "Delete & Search Again",
            onClick = onReplace,
            variant = GlowingButtonVariant.Destructive,
            enabled = state.canSearch
        )
    }

    SheetSection("Choose a replacement yourself") {
        Text(
            "Keep the current file while you choose another release. Importing its replacement is handled by ${target.serviceName}.",
            style = AppTypography.Caption,
            color = TextMuted
        )
        if (target.kind == MediaFileTarget.Kind.MOVIE) {
            GlowingButton(text = "Manual Search", onClick = onManualSearchMovie, variant = GlowingButtonVariant.Secondary)
        } else {
            state.episodes.forEach { episode ->
                TextButton(onClick = { onManualSearchEpisode(episode) }) {
                    Text("Search ${episode.displayTitle}", color = Secondary)
                }
            }
            if (state.episodes.isEmpty()) {
                Text("Refresh the show to load the episodes in this file.", style = AppTypography.Caption, color = TextMuted)
            }
        }
    }

    SheetSection("Remove the file") {
        GlowingButton(text = "Delete File Only", onClick = onDeleteOnly, variant = GlowingButtonVariant.Destructive)
        Text(
            "Keeps the movie or show in your library. To stop future automatic downloads, unmonitor it in Edit first.",
            style = AppTypography.Caption,
            color = TextMuted
        )
    }
}

@Composable
private fun StepProgress(state: MediaFileRecoveryState) {
    SheetSection("Progress") {
        state.steps.forEach { step ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                when (step.status) {
                    RecoveryStepStatus.RUNNING ->
                        CircularProgressIndicator(Modifier.size(18.dp), color = Primary, strokeWidth = 2.dp)
                    RecoveryStepStatus.DONE ->
                        Icon(Icons.Default.CheckCircle, contentDescription = "Done", tint = Success, modifier = Modifier.size(18.dp))
                    RecoveryStepStatus.FAILED ->
                        Icon(Icons.Default.ErrorOutline, contentDescription = "Failed", tint = Error, modifier = Modifier.size(18.dp))
                    RecoveryStepStatus.PENDING ->
                        Icon(Icons.Default.RadioButtonUnchecked, contentDescription = "Pending", tint = TextMuted, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(Spacing.sm))
                Text(
                    step.kind.label,
                    style = AppTypography.Body,
                    color = if (step.status == RecoveryStepStatus.PENDING) TextMuted else TextPrimary
                )
            }
        }
    }
}

@Composable
private fun CompletedSection(target: MediaFileTarget, state: MediaFileRecoveryState, onDismiss: () -> Unit) {
    SheetSection(if (state.searchQueued) "Replacement search requested" else "File deleted") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.CheckCircle,
                contentDescription = null,
                tint = Success,
                modifier = Modifier.size(22.dp).clip(CircleShape).background(Success.copy(alpha = 0.1f))
            )
            Spacer(Modifier.width(Spacing.sm))
            Text(
                if (state.searchQueued) "Replacement search requested" else "File deleted",
                style = AppTypography.Headline.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary
            )
        }
        Text(
            if (state.searchQueued) {
                "${target.serviceName} will look for a release using your quality profile. A search does not guarantee a download; check Downloads for progress."
            } else {
                "The title remains in your library. Review monitoring to control future automatic downloads."
            },
            style = AppTypography.Body,
            color = TextSecondary
        )
        if (state.releaseBlocked) {
            Text("The original release was marked failed and blocklisted.", style = AppTypography.Caption, color = Warning)
        }
        GlowingButton(text = "Done", onClick = onDismiss)
    }
}

@Composable
private fun SheetSection(title: String, content: @Composable () -> Unit) {
    GradientBorderCard(cornerRadius = Radius.lg, contentPadding = PaddingValues(Spacing.md)) {
        Text(title.uppercase(), style = AppTypography.Caption.copy(fontWeight = FontWeight.SemiBold), color = TextMuted)
        Spacer(Modifier.size(Spacing.xs))
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) { content() }
    }
}
