package com.example.mediamanager.ui.screens.radarr

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddToPhotos
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mediamanager.domain.model.RadarrCollection
import com.example.mediamanager.ui.components.GlowingButton
import com.example.mediamanager.ui.components.GlowingButtonVariant
import com.example.mediamanager.ui.components.GradientBorderCard
import com.example.mediamanager.ui.components.LocalToastState
import com.example.mediamanager.ui.components.PlaceholderView
import com.example.mediamanager.ui.components.ToastStyle
import com.example.mediamanager.ui.components.adaptive.AdaptiveAlertDialog
import com.example.mediamanager.ui.components.adaptive.AdaptiveContent
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.Background
import com.example.mediamanager.ui.theme.Primary
import com.example.mediamanager.ui.theme.Radius
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.Success
import com.example.mediamanager.ui.theme.Surface
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.TextSecondary
import com.example.mediamanager.ui.theme.Warning

/** Radarr collections with monitoring toggles (iOS `RadarrCollectionsView`). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RadarrCollectionsScreen(
    onBackClick: () -> Unit,
    viewModel: RadarrCollectionsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val toast = LocalToastState.current

    LaunchedEffect(uiState.message) {
        uiState.message?.let {
            toast.show(it, ToastStyle.Success)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        containerColor = Background,
        topBar = {
            TopAppBar(
                title = { Text("Collections", style = AppTypography.Title2, color = TextPrimary) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Background)
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                uiState.isLoading && uiState.collections.isEmpty() -> AdaptiveContent(maxWidth = 800.dp) { contentModifier ->
                    Box(contentModifier, contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = Primary)
                            Text("Loading collections…", style = AppTypography.Body, color = TextSecondary)
                        }
                    }
                }
                uiState.collections.isEmpty() -> AdaptiveContent(maxWidth = 800.dp) { contentModifier ->
                    PlaceholderView(
                        icon = Icons.Default.CollectionsBookmark,
                        title = "No Collections",
                        subtitle = "Collections created by Radarr will appear here.",
                        actionText = "Refresh",
                        onAction = viewModel::load,
                        modifier = contentModifier
                    )
                }
                else -> PullToRefreshBox(isRefreshing = uiState.isLoading, onRefresh = viewModel::load) {
                    AdaptiveContent(maxWidth = 800.dp) { contentModifier ->
                        LazyColumn(
                            modifier = contentModifier,
                            contentPadding = PaddingValues(Spacing.md),
                            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
                        ) {
                            items(
                                items = uiState.collections,
                                key = { it.id },
                                contentType = { "collection" }
                            ) { collection ->
                                CollectionCard(
                                    collection = collection,
                                    isUpdating = uiState.updatingId == collection.id,
                                    enabled = uiState.updatingId == null,
                                    onMonitored = { viewModel.setMonitored(collection, it) },
                                    onSearchOnAdd = { viewModel.setSearchOnAdd(collection, it) },
                                    onMonitorMissing = { viewModel.monitorMissingMovies(collection) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    uiState.error?.let { error ->
        AdaptiveAlertDialog(
            onDismissRequest = viewModel::clearError,
            containerColor = Surface,
            title = { Text("Collection Error", color = TextPrimary) },
            text = { Text(error, color = TextSecondary) },
            confirmButton = { TextButton(onClick = viewModel::clearError) { Text("OK", color = Primary) } }
        )
    }
}

@Composable
private fun CollectionCard(
    collection: RadarrCollection,
    isUpdating: Boolean,
    enabled: Boolean,
    onMonitored: (Boolean) -> Unit,
    onSearchOnAdd: (Boolean) -> Unit,
    onMonitorMissing: () -> Unit
) {
    GradientBorderCard(cornerRadius = Radius.md, contentPadding = PaddingValues(Spacing.md)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(collection.displayTitle, style = AppTypography.Headline, color = TextPrimary)
                Text(
                    collection.missingLabel(),
                    style = AppTypography.Caption,
                    color = if (collection.missingMovies > 0) Warning else Success
                )
            }
            if (isUpdating) CircularProgressIndicator(Modifier.size(20.dp), color = Primary, strokeWidth = 2.dp)
        }
        ToggleRow("Monitor Collection", collection.monitored, enabled, onMonitored)
        ToggleRow("Search New Movies on Add", collection.searchOnAdd, enabled, onSearchOnAdd)
        if (collection.missingMovies > 0) {
            GlowingButton(
                text = "Monitor Missing Collection Movies",
                onClick = onMonitorMissing,
                icon = Icons.Default.AddToPhotos,
                variant = GlowingButtonVariant.Secondary,
                enabled = enabled
            )
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.padding(vertical = Spacing.xxs), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = AppTypography.Body, color = TextPrimary, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(checkedTrackColor = Primary)
        )
    }
}
