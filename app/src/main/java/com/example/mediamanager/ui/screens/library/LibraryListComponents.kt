package com.example.mediamanager.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.mediamanager.data.local.datastore.LibraryLayout
import com.example.mediamanager.domain.model.QualityProfile
import com.example.mediamanager.ui.components.adaptive.AdaptiveAlertDialog
import com.example.mediamanager.ui.components.adaptive.AdaptiveDropdownMenu
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.DividerColor
import com.example.mediamanager.ui.theme.Error
import com.example.mediamanager.ui.theme.Primary
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.Surface
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.TextSecondary

/** Large accessibility font scales switch poster grids to the list (iOS `isAccessibilitySize`). */
@Composable
fun isAccessibilityFontScale(): Boolean = LocalDensity.current.fontScale >= 1.5f

/** Effective layout: the saved choice unless the font scale forces the list. */
@Composable
fun effectiveLibraryLayout(saved: LibraryLayout): LibraryLayout =
    if (isAccessibilityFontScale()) LibraryLayout.LIST else saved

/** View options menu: sort, layout and refresh (iOS `viewOptionsMenu`). */
@Composable
fun <S> LibraryViewOptionsMenu(
    sortOptions: List<S>,
    selectedSort: S,
    sortLabel: (S) -> String,
    onSortSelected: (S) -> Unit,
    layout: LibraryLayout,
    onLayoutSelected: (LibraryLayout) -> Unit,
    onRefresh: () -> Unit,
    isRefreshing: Boolean
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(
                Icons.AutoMirrored.Filled.Sort,
                contentDescription = "View options, sorted by ${sortLabel(selectedSort)}",
                tint = Secondary
            )
        }
        AdaptiveDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            MenuHeader("Sort By")
            sortOptions.forEach { option ->
                DropdownMenuItem(
                    text = { Text(sortLabel(option)) },
                    trailingIcon = { if (option == selectedSort) Icon(Icons.Default.Check, null, tint = Primary) },
                    onClick = { expanded = false; onSortSelected(option) }
                )
            }
            HorizontalDivider(color = DividerColor)
            MenuHeader("Layout")
            DropdownMenuItem(
                text = { Text("Grid") },
                leadingIcon = { Icon(Icons.Default.GridView, null) },
                trailingIcon = { if (layout == LibraryLayout.GRID) Icon(Icons.Default.Check, null, tint = Primary) },
                onClick = { expanded = false; onLayoutSelected(LibraryLayout.GRID) }
            )
            DropdownMenuItem(
                text = { Text("List") },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.List, null) },
                trailingIcon = { if (layout == LibraryLayout.LIST) Icon(Icons.Default.Check, null, tint = Primary) },
                onClick = { expanded = false; onLayoutSelected(LibraryLayout.LIST) }
            )
            HorizontalDivider(color = DividerColor)
            DropdownMenuItem(
                text = { Text("Refresh Library") },
                leadingIcon = { Icon(Icons.Default.Refresh, null) },
                enabled = !isRefreshing,
                onClick = { expanded = false; onRefresh() }
            )
        }
    }
}

@Composable
private fun MenuHeader(text: String) {
    Text(
        text,
        style = AppTypography.Caption.copy(fontWeight = FontWeight.SemiBold),
        color = TextMuted,
        modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs)
    )
}

/** "Select" / "Done" toggle shown in library top bars. */
@Composable
fun SelectionToggleButton(selectionMode: Boolean, onToggle: () -> Unit) {
    TextButton(onClick = onToggle) {
        Text(
            if (selectionMode) "Done" else "Select",
            color = Secondary,
            style = AppTypography.Subheadline.copy(fontWeight = FontWeight.SemiBold)
        )
    }
}

/** Bottom bar with bulk actions for selected library items (iOS `bulkActionBar`). */
@Composable
fun LibraryBulkActionBar(
    selectedCount: Int,
    qualityProfiles: List<QualityProfile>,
    isWorking: Boolean,
    onMonitor: () -> Unit,
    onUnmonitor: () -> Unit,
    onSearch: () -> Unit,
    onQualityProfile: (QualityProfile) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    var qualityExpanded by remember { mutableStateOf(false) }
    Column(modifier = modifier.fillMaxWidth().background(Surface)) {
        HorizontalDivider(color = DividerColor)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.sm, vertical = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.xxs)
        ) {
            Text(
                "$selectedCount selected",
                style = AppTypography.Caption.copy(fontWeight = FontWeight.SemiBold),
                color = TextSecondary,
                modifier = Modifier.weight(1f).padding(start = Spacing.xs)
            )
            if (isWorking) {
                CircularProgressIndicator(Modifier.size(20.dp), color = Primary, strokeWidth = 2.dp)
            }
            val enabled = !isWorking && selectedCount > 0
            IconButton(onClick = onMonitor, enabled = enabled) {
                Icon(Icons.Default.Visibility, contentDescription = "Monitor", tint = if (enabled) Primary else TextMuted)
            }
            IconButton(onClick = onUnmonitor, enabled = enabled) {
                Icon(Icons.Default.VisibilityOff, contentDescription = "Unmonitor", tint = if (enabled) Primary else TextMuted)
            }
            IconButton(onClick = onSearch, enabled = enabled) {
                Icon(Icons.Default.Search, contentDescription = "Search", tint = if (enabled) Primary else TextMuted)
            }
            Box {
                val qualityEnabled = enabled && qualityProfiles.isNotEmpty()
                IconButton(onClick = { qualityExpanded = true }, enabled = qualityEnabled) {
                    Icon(Icons.Default.Tune, contentDescription = "Quality profile", tint = if (qualityEnabled) Primary else TextMuted)
                }
                AdaptiveDropdownMenu(expanded = qualityExpanded, onDismissRequest = { qualityExpanded = false }) {
                    qualityProfiles.forEach { profile ->
                        DropdownMenuItem(
                            text = { Text(profile.name) },
                            onClick = { qualityExpanded = false; onQualityProfile(profile) }
                        )
                    }
                }
            }
            IconButton(onClick = onDelete, enabled = enabled) {
                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = if (enabled) Error else TextMuted)
            }
        }
    }
}

/** Bulk delete confirmation: remove from the server only, or also delete files. */
@Composable
fun BulkDeleteDialog(
    noun: String,
    serviceName: String,
    count: Int,
    onDismiss: () -> Unit,
    onConfirm: (deleteFiles: Boolean) -> Unit
) {
    AdaptiveAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface,
        title = { Text("Delete selected $noun?", style = AppTypography.Title2, color = TextPrimary) },
        text = {
            Text(
                "$count selected. Choose whether to keep files on disk.",
                style = AppTypography.Body,
                color = TextSecondary
            )
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                TextButton(onClick = { onConfirm(false) }) { Text("Remove from $serviceName Only", color = Error) }
                TextButton(onClick = { onConfirm(true) }) { Text("Remove and Delete Files", color = Error) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) } }
    )
}
