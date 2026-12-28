package com.example.mediamanager.ui.screens.downloads

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mediamanager.domain.model.SabWarning
import com.example.mediamanager.domain.model.SabWarningLevel
import com.example.mediamanager.ui.components.LocalToastState
import com.example.mediamanager.ui.components.PlaceholderView
import com.example.mediamanager.ui.components.ToastStyle
import com.example.mediamanager.ui.components.adaptive.AdaptiveContent
import com.example.mediamanager.ui.components.adaptive.AdaptiveModalBottomSheet
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.Background
import com.example.mediamanager.ui.theme.CardBackground
import com.example.mediamanager.ui.theme.DividerColor
import com.example.mediamanager.ui.theme.Error
import com.example.mediamanager.ui.theme.Info
import com.example.mediamanager.ui.theme.Radius
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.Success
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.TextSecondary
import com.example.mediamanager.ui.theme.Warning
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

private val sabWarningDateFormatters = ConcurrentHashMap<Locale, DateTimeFormatter>()

private fun formatSabWarningTime(epochSeconds: Long, locale: Locale = Locale.getDefault()): String {
    val formatter = sabWarningDateFormatters.computeIfAbsent(locale) { loc ->
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT, FormatStyle.SHORT).withLocale(loc)
    }
    return formatter.format(Instant.ofEpochSecond(epochSeconds).atZone(ZoneId.systemDefault()))
}

/**
 * Full-screen SABnzbd warnings (route `sab_warnings`), linkable from Settings → Troubleshooting.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SabWarningsScreen(
    onBackClick: () -> Unit,
    viewModel: SabWarningsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel, state.isConfigured) { if (state.isConfigured) viewModel.load() }
    WarningsMessageEffect(state, viewModel::clearMessage)
    Scaffold(
        containerColor = Background,
        topBar = {
            TopAppBar(
                title = { Text("SABnzbd Warnings") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = { WarningsActions(state, onClear = viewModel::clearAll, onRefresh = viewModel::load) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Background)
            )
        }
    ) { padding ->
        AdaptiveContent(modifier = Modifier.padding(padding), maxWidth = 1000.dp) { contentModifier ->
            SabWarningsContent(state = state, onRetry = viewModel::load, modifier = contentModifier)
        }
    }
}

/**
 * "View Warnings" bottom sheet (iOS `WarningsSheetView`) shown from the Downloads overflow menu.
 * Clear All clears, displays the confirmation toast, and closes the sheet on success.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SabWarningsSheet(
    onDismiss: () -> Unit,
    viewModel: SabWarningsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var pendingDismissOnClear by remember { mutableStateOf(false) }
    val toast = LocalToastState.current
    LaunchedEffect(viewModel, state.isConfigured) {
        if (state.isConfigured) viewModel.load()
    }
    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        val isError = state.messageIsError
        toast.show(message, if (isError) ToastStyle.Error else ToastStyle.Success)
        viewModel.clearMessage()
        if (pendingDismissOnClear) {
            pendingDismissOnClear = false
            if (!isError) onDismiss()
        }
    }
    AdaptiveModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Background
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onDismiss) { Text("Close", color = Secondary) }
            Text(
                "SABnzbd Warnings",
                style = AppTypography.Headline,
                color = TextPrimary,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center
            )
            WarningsActions(
                state = state,
                onClear = {
                    pendingDismissOnClear = true
                    viewModel.clearAll()
                },
                onRefresh = viewModel::load
            )
        }
        SabWarningsContent(
            state = state,
            onRetry = viewModel::load,
            modifier = Modifier.fillMaxWidth().heightIn(min = 320.dp, max = 640.dp)
        )
    }
}

@Composable
private fun WarningsActions(state: SabWarningsUiState, onClear: () -> Unit, onRefresh: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (state.warnings.isNotEmpty()) {
            TextButton(onClick = onClear, enabled = !state.isClearing) { Text("Clear All", color = Error) }
        }
        IconButton(onClick = onRefresh, enabled = state.isConfigured && !state.isLoading) {
            Icon(Icons.Filled.Refresh, contentDescription = "Refresh warnings", tint = Secondary)
        }
    }
}

@Composable
private fun WarningsMessageEffect(state: SabWarningsUiState, onShown: () -> Unit) {
    val toast = LocalToastState.current
    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        toast.show(message, if (state.messageIsError) ToastStyle.Error else ToastStyle.Success)
        onShown()
    }
}

/** Shared body: loading, error with Retry, empty "No Warnings", or warning cards by level. */
@Composable
fun SabWarningsContent(
    state: SabWarningsUiState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when {
            !state.isConfigured -> PlaceholderView(
                icon = Icons.Filled.Settings,
                title = "SABnzbd Not Configured",
                subtitle = "Please configure SABnzbd in Settings first."
            )
            state.isLoading && state.warnings.isEmpty() -> CircularProgressIndicator(color = Secondary)
            state.error != null -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
                modifier = Modifier.padding(Spacing.lg)
            ) {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = Error, modifier = Modifier.size(40.dp))
                Text(state.error, style = AppTypography.Body, color = TextSecondary, textAlign = TextAlign.Center)
                OutlinedButton(onClick = onRetry) { Text("Retry", color = Secondary) }
            }
            state.warnings.isEmpty() && state.hasLoaded -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.md)
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Success, modifier = Modifier.size(40.dp))
                Text("No Warnings", style = AppTypography.Headline, color = TextPrimary)
                Text("SABnzbd has no active warnings.", style = AppTypography.Body, color = TextSecondary)
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = Spacing.md, vertical = Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                itemsIndexed(
                    items = state.warnings,
                    key = { index, warning -> "$index-${warning.time}" },
                    contentType = { _, _ -> "sab_warning" }
                ) { _, warning ->
                    SabWarningCard(warning)
                }
            }
        }
    }
}

private fun SabWarningLevel.color(): Color = when (this) {
    SabWarningLevel.ERROR -> Error
    SabWarningLevel.WARNING -> Warning
    SabWarningLevel.INFO -> Info
}

/** iOS `WarningCard`: level badge, timestamp and message. */
@Composable
fun SabWarningCard(warning: SabWarning, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(Radius.md)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CardBackground, shape)
            .border(1.dp, DividerColor, shape)
            .padding(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                warning.type.uppercase(),
                style = AppTypography.Caption.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
                modifier = Modifier
                    .clip(RoundedCornerShape(Radius.sm))
                    .background(warning.level.color())
                    .padding(horizontal = Spacing.xs, vertical = 2.dp)
            )
            Spacer(Modifier.weight(1f))
            if (warning.time > 0) {
                Text(
                    formatSabWarningTime(warning.time),
                    style = AppTypography.Caption,
                    color = TextMuted
                )
            }
        }
        Text(warning.text, style = AppTypography.Body, color = TextPrimary)
    }
}
