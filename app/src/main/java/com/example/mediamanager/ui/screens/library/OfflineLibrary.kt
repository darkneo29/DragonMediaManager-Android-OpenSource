package com.example.mediamanager.ui.screens.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.mediamanager.domain.model.Movie
import com.example.mediamanager.domain.model.Series
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.TextSecondary
import com.example.mediamanager.util.formatFileSize

@Composable
internal fun LibraryWarning(message: String, refreshing: Boolean, retry: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(message, Modifier.weight(1f), color = TextSecondary, style = AppTypography.Caption)
        TextButton(onClick = retry, enabled = !refreshing) { Text("Retry") }
    }
}

internal data class SavedTitle(val title: String, val summary: String, val overview: String)

internal fun Movie.savedTitle() = SavedTitle(
    title,
    listOfNotNull(year.takeIf { it > 0 }?.toString(), runtime.takeIf { it > 0 }?.let { "$it min" },
        if (hasFile) "Available" else "Missing", sizeOnDisk.takeIf { it > 0 }?.formatFileSize()).joinToString(" · "),
    overview
)

internal fun Series.savedTitle() = SavedTitle(
    title,
    listOfNotNull(year.takeIf { it > 0 }?.toString(), network.takeIf { it.isNotBlank() },
        "$episodeFileCount/$episodeCount episodes", sizeOnDisk.takeIf { it > 0 }?.formatFileSize()).joinToString(" · "),
    overview
)

@Composable
internal fun SavedTitleDialog(item: SavedTitle, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(item.title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(item.summary)
                if (item.overview.isNotBlank()) Text(item.overview, Modifier.padding(top = Spacing.md))
                Text("Offline · Reconnect to manage this title.", Modifier.padding(top = Spacing.md))
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Close") } }
    )
}
