package com.example.mediamanager.ui.screens.server

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mediamanager.domain.model.UnraidDiskInfo
import com.example.mediamanager.domain.model.UnraidDiskType
import com.example.mediamanager.domain.model.UnraidDockerContainer
import com.example.mediamanager.ui.components.CompactDiskCard
import com.example.mediamanager.ui.components.DockerContainerCard
import com.example.mediamanager.ui.components.GlowingButton
import com.example.mediamanager.ui.components.GradientSpinner
import com.example.mediamanager.ui.components.LocalToastState
import com.example.mediamanager.ui.components.StorageOverviewCard
import com.example.mediamanager.ui.components.SystemStatusCard
import com.example.mediamanager.ui.components.ToastStyle
import com.example.mediamanager.ui.components.UnraidAccessSummary
import com.example.mediamanager.ui.components.UnraidCacheStorageCard
import com.example.mediamanager.ui.components.UnraidMetricsCard
import com.example.mediamanager.ui.components.UnraidParityCard
import com.example.mediamanager.ui.components.UnraidSectionMessage
import com.example.mediamanager.ui.components.VMCard
import com.example.mediamanager.ui.components.adaptive.AdaptiveAlertDialog
import com.example.mediamanager.ui.components.adaptive.AdaptiveContent
import com.example.mediamanager.ui.components.adaptive.AdaptiveSupportingPaneLayout
import com.example.mediamanager.ui.components.formatClockTime
import com.example.mediamanager.ui.components.serverFocus
import com.example.mediamanager.ui.theme.AppGradients
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.CardElevated
import com.example.mediamanager.ui.theme.Info
import com.example.mediamanager.ui.util.LocalIsTvDevice
import com.example.mediamanager.ui.theme.Background
import com.example.mediamanager.ui.theme.Error
import com.example.mediamanager.ui.theme.Primary
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.TextSecondary
import com.example.mediamanager.ui.util.LocalMediaWindowState
import com.example.mediamanager.ui.util.MediaWindowPosture

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServerScreen(
    onSettingsClick: () -> Unit = {},
    onBackClick: () -> Unit = {},
    showBackButton: Boolean = true,
    viewModel: ServerViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val toast = LocalToastState.current

    // Refresh only while visible and the app is in the foreground.
    LifecycleStartEffect(viewModel) {
        viewModel.onScreenActive()
        onStopOrDispose { viewModel.onScreenInactive() }
    }

    LaunchedEffect(uiState.successMessage) {
        uiState.successMessage?.let {
            toast.show(it, ToastStyle.Success)
            viewModel.clearSuccessMessage()
        }
    }

    Scaffold(
        containerColor = Background,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Server", style = AppTypography.Headline, color = TextPrimary) },
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(onClick = onBackClick, modifier = Modifier.serverFocus(readOnly = false)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                        }
                    }
                },
                actions = {
                    if (uiState.isConfigured) {
                        IconButton(
                            onClick = { viewModel.refresh(force = true, userInitiated = true) },
                            enabled = !uiState.isLoading,
                            modifier = Modifier.padding(end = Spacing.xs).size(44.dp).background(CardElevated, CircleShape).serverFocus(readOnly = false)
                        ) {
                            if (uiState.isLoading) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Secondary)
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = Secondary)
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Background)
            )
        }
    ) { padding ->
        when {
            !uiState.settingsLoaded -> ConnectingView(Modifier.padding(padding))
            !uiState.isConfigured -> AdaptiveContent(modifier = Modifier.padding(padding), maxWidth = 1200.dp) { contentModifier ->
                Column(
                    modifier = contentModifier.fillMaxSize().padding(horizontal = Spacing.xl),
                    verticalArrangement = Arrangement.spacedBy(Spacing.lg, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.Dns, contentDescription = null, tint = TextMuted, modifier = Modifier.size(80.dp))
                    Text("Unraid Not Configured", style = AppTypography.Title2, color = TextPrimary, textAlign = TextAlign.Center)
                    val setup = remember { FocusRequester() }
                    if (LocalIsTvDevice.current) LaunchedEffect(setup) { setup.requestFocus() }
                    Button(
                        onClick = onSettingsClick,
                        modifier = Modifier.focusRequester(setup).serverFocus(readOnly = false),
                        colors = ButtonDefaults.buttonColors(containerColor = Info)
                    ) {
                        Text("Set Up Unraid", style = AppTypography.Body, color = TextPrimary)
                    }
                    Text(
                        "Go to Settings to add your Unraid server URL and API key.",
                        style = AppTypography.Body,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
            uiState.snapshot == null && uiState.error == null -> AdaptiveContent(modifier = Modifier.padding(padding), maxWidth = 1200.dp) { contentModifier ->
                ConnectingView(contentModifier)
            }
            uiState.snapshot == null -> AdaptiveContent(modifier = Modifier.padding(padding), maxWidth = 1200.dp) { contentModifier ->
                ConnectionErrorView(
                    message = uiState.error.orEmpty(),
                    onSettings = onSettingsClick,
                    onRetry = { viewModel.refresh(force = true, userInitiated = true) },
                    modifier = contentModifier
                )
            }
            LocalIsTvDevice.current -> ServerContent(uiState, viewModel, Modifier.fillMaxSize().padding(padding))
            else -> PullToRefreshBox(
                isRefreshing = uiState.isManualRefreshing,
                onRefresh = { viewModel.refresh(force = true, userInitiated = true) },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                ServerContent(uiState = uiState, viewModel = viewModel, modifier = Modifier.fillMaxSize())
            }
        }
    }

    uiState.pendingForceStop?.let { vm ->
        AdaptiveAlertDialog(
            onDismissRequest = viewModel::cancelForceStop,
            title = { Text("Force Stop VM") },
            text = { Text("Force stopping ${vm.name} immediately cuts its power. Unsaved data may be lost.") },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmForceStop(vm) }, enabled = uiState.canForceStop(vm)) {
                    Text("Force Stop", color = Error)
                }
            },
            dismissButton = { TextButton(onClick = viewModel::cancelForceStop) { Text("Cancel") } }
        )
    }
    uiState.commandError?.let { message ->
        AdaptiveAlertDialog(
            onDismissRequest = viewModel::clearCommandError,
            title = { Text("Unraid command failed") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = viewModel::clearCommandError) { Text("OK") } }
        )
    }
    uiState.commandNotice?.let { message ->
        AdaptiveAlertDialog(
            onDismissRequest = viewModel::clearCommandNotice,
            title = { Text("VM command accepted") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = viewModel::clearCommandNotice) { Text("OK") } }
        )
    }
    uiState.selectedContainer?.let { container ->
        UnraidContainerDiagnosticsSheet(container = container, onDismiss = viewModel::dismissDiagnostics)
    }
}

@Composable
private fun ConnectingView(modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GradientSpinner()
        Spacer(Modifier.size(Spacing.md))
        Text("Connecting to server...", style = AppTypography.Body, color = TextSecondary)
    }
}

@Composable
private fun ConnectionErrorView(message: String, onRetry: () -> Unit, onSettings: () -> Unit, modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Default.Warning, contentDescription = null, tint = Error, modifier = Modifier.size(48.dp))
        Text("Connection Error", style = AppTypography.Title2, color = TextPrimary)
        Text(message, style = AppTypography.Body, color = TextSecondary)
        GlowingButton(text = "Try Again", onClick = onRetry, fillMaxWidth = false)
        TextButton(onClick = onSettings) { Text("Unraid Settings", color = Secondary) }
    }
}

/** Health on the left and workload on the right on wide windows; stacked on compact. */
@Composable
private fun ServerContent(uiState: ServerUiState, viewModel: ServerViewModel, modifier: Modifier = Modifier) {
    val windowState = LocalMediaWindowState.current
    val isTv = LocalIsTvDevice.current
    val disks = uiState.snapshot?.disks?.value?.disks.orEmpty()
    BoxWithConstraints(modifier = modifier) {
        val useTwoPanes = !isTv && (windowState.posture != MediaWindowPosture.FLAT || maxWidth >= 720.dp)
        if (useTwoPanes) {
            AdaptiveSupportingPaneLayout(
                modifier = Modifier.fillMaxSize(),
                primaryWeight = 0.5f,
                supportingWeight = 0.5f,
                primaryPane = { paneModifier ->
                    BoxWithConstraints(paneModifier) {
                        val diskColumns = diskColumnCount(maxWidth, isTv)
                        val diskRows = remember(disks, diskColumns) { disks.chunked(diskColumns) }
                        ServerPane(Modifier.fillMaxSize()) { healthItems(uiState, diskColumns, diskRows) }
                    }
                },
                supportingPane = { paneModifier ->
                    ServerPane(paneModifier) { workloadItems(uiState, viewModel) }
                }
            )
        } else {
            AdaptiveContent(modifier = Modifier.fillMaxSize(), maxWidth = 1200.dp) { contentModifier ->
                BoxWithConstraints(contentModifier) {
                    val diskColumns = diskColumnCount(maxWidth, isTv)
                    val diskRows = remember(disks, diskColumns) { disks.chunked(diskColumns) }
                    ServerPane(Modifier.fillMaxSize()) {
                        healthItems(uiState, diskColumns, diskRows)
                        workloadItems(uiState, viewModel, stacked = true)
                    }
                }
            }
        }
    }
}

/** The phone grid adapts at 120 dp per disk. TV fits six across when space allows. */
internal fun diskColumnCount(width: Dp, isTv: Boolean): Int {
    val available = width - Spacing.md * 2
    val minimum = 120.dp
    val fitting = ((available + Spacing.sm) / (minimum + Spacing.sm)).toInt().coerceAtLeast(1)
    return if (isTv) fitting.coerceAtMost(6) else fitting
}

@Composable
private fun ServerPane(modifier: Modifier, content: LazyListScope.() -> Unit) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md, top = Spacing.xs, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        content = content
    )
}

private fun LazyListScope.healthItems(
    uiState: ServerUiState,
    diskColumns: Int,
    diskRows: List<List<UnraidDiskInfo>>
) {
    val snapshot = uiState.snapshot ?: return
    val prefs = uiState.preferences
    val overview = snapshot.overview
    val storage = uiState.storage
    val systemInfo = uiState.systemInfo
    uiState.error?.let { error ->
        sectionMessage("Server", error, uiState.lastRefreshMillis)
    }
    if (systemInfo != null) {
        item(key = "system", contentType = "system_status") {
            SystemStatusCard(
                systemInfo = systemInfo,
                arrayState = storage?.takeIf { overview.storage.error == null && uiState.error == null }?.state ?: com.example.mediamanager.domain.model.UnraidArrayState.UNKNOWN,
                useFahrenheit = prefs.useFahrenheit
            )
        }
    } else {
        val metrics = overview.metrics.value
        if (metrics != null && overview.metrics.error == null) {
            item(key = "metrics", contentType = "metrics_card") { UnraidMetricsCard(metrics) }
        }
    }
    sectionMessage("System", overview.system.error, overview.system.updatedAt)
    sectionMessage("Metrics", overview.metrics.error, overview.metrics.updatedAt)

    if (storage != null) {
        item(key = "storage", contentType = "storage_overview") {
            StorageOverviewCard(
                storage = storage,
                warningThresholdPercent = prefs.storageWarningPercent,
                diskInventory = if (snapshot.disks.error == null) snapshot.disks.value?.disks else null,
                modifier = Modifier.padding(top = Spacing.sm),
                readingsCurrent = overview.storage.error == null && uiState.error == null
            )
        }
    }
    sectionMessage("Storage", overview.storage.error, overview.storage.updatedAt)

    val disks = snapshot.disks.value?.disks.orEmpty()
    val disksCurrent = uiState.error == null && snapshot.disks.error == null &&
        (storage?.state ?: snapshot.disks.value?.state)?.isOnline == true
    if (disks.isNotEmpty()) {
        if (disks.any { it.type == UnraidDiskType.CACHE }) {
            item(key = "cache", contentType = "cache_storage") {
                UnraidCacheStorageCard(disks, prefs.storageWarningPercent, Modifier.padding(top = Spacing.sm), current = disksCurrent)
            }
        }
        item(key = "disks-title", contentType = "section_title") { SectionTitle("Disks", Modifier.padding(top = Spacing.sm)) }
        itemsIndexed(
            items = diskRows,
            key = { index, row -> "disk-row-$index-${row.firstOrNull()?.id ?: ""}" },
            contentType = { _, _ -> "disk_row" }
        ) { _, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.fillMaxWidth()) {
                row.forEach { disk ->
                    CompactDiskCard(
                        disk = disk,
                        useFahrenheit = prefs.useFahrenheit,
                        warningThresholdPercent = prefs.storageWarningPercent,
                        readingsCurrent = disksCurrent,
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(diskColumns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
    sectionMessage("Disks", snapshot.disks.error, snapshot.disks.updatedAt)

    snapshot.parity.value?.let { parity ->
        item(key = "parity", contentType = "parity_card") { UnraidParityCard(parity, Modifier.padding(top = Spacing.sm)) }
    }
    sectionMessage("Parity", snapshot.parity.error, snapshot.parity.updatedAt)
}

private fun LazyListScope.workloadItems(uiState: ServerUiState, viewModel: ServerViewModel, stacked: Boolean = false) {
    val snapshot = uiState.snapshot ?: return
    val vms = uiState.vms
    val vmStateAvailable = uiState.vmStateAvailable
    item(key = "vms-header", contentType = "group_header") {
        Row(
            Modifier.padding(start = Spacing.xs, end = Spacing.xs, top = if (stacked) Spacing.sm else 0.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
        ) {
            Icon(Icons.Default.ViewInAr, contentDescription = null, tint = Primary, modifier = Modifier.size(16.dp))
            Text(
                "Virtual Machines",
                style = AppTypography.Caption.copy(fontWeight = FontWeight.SemiBold),
                color = TextSecondary,
                modifier = Modifier.weight(1f)
            )
            Text(
                if (vmStateAvailable) "${vms.count { it.state.isRunning }}/${vms.size} running" else "Status unavailable",
                style = AppTypography.Caption.copy(fontSize = 11.sp),
                color = TextMuted
            )
        }
    }
    items(vms, key = { "vm-${it.id}" }, contentType = { "vm_card" }) { vm ->
        VMCard(
            vm = vm,
            capabilities = uiState.capabilities,
            isBusy = vm.id in uiState.busyVmIds,
            isRestarting = vm.id in uiState.restartingVmIds,
            onStart = { viewModel.startVm(vm) },
            onStop = { viewModel.stopVm(vm) },
            onRestart = { viewModel.restartVm(vm) },
            stateAvailable = vmStateAvailable,
            onRequestForceStop = { viewModel.requestForceStop(vm) },
            onPause = { viewModel.pauseVm(vm) },
            onResume = { viewModel.resumeVm(vm) }
        )
    }
    sectionMessage("Virtual machines", snapshot.vms.error, snapshot.vms.updatedAt)
    if (vms.isEmpty() && vmStateAvailable) {
        item(key = "no-vms", contentType = "muted_text") { MutedText("No virtual machines") }
    }

    val groups = uiState.containerGroups
    item(key = "docker-header", contentType = "section_title") {
        Row(
            modifier = Modifier.padding(top = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionTitle("Docker Containers", Modifier.weight(1f))
            Text(
                if (uiState.containerStateAvailable) "${groups.runningCount}/${groups.all.size} running" else "Status unavailable",
                style = AppTypography.Caption,
                color = TextMuted
            )
        }
    }
    fun containerGroupItems(keyPrefix: String, title: String, containers: List<UnraidDockerContainer>, showHeader: Boolean) {
        if (containers.isEmpty()) return
        if (showHeader) {
            val runningCount = containers.count { it.state.isRunning }
            item(key = "$keyPrefix-header", contentType = "group_header") {
                Row(Modifier.padding(horizontal = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title,
                        style = AppTypography.Caption.copy(fontWeight = FontWeight.SemiBold),
                        color = TextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        if (uiState.containerStateAvailable) "$runningCount/${containers.size} running" else "Status unavailable",
                        style = AppTypography.Caption.copy(fontSize = 11.sp),
                        color = TextMuted
                    )
                }
            }
        }
        items(containers, key = { "$keyPrefix-${it.id}" }, contentType = { "container_card" }) { container ->
            DockerContainerCard(
                container = container,
                capabilities = uiState.capabilities,
                isBusy = container.id in uiState.busyContainerIds,
                isRestarting = container.id in uiState.restartingContainerIds,
                stateAvailable = uiState.containerStateAvailable,
                onInspect = { viewModel.showDiagnostics(container) },
                onStart = { viewModel.startContainer(container) },
                onStop = { viewModel.stopContainer(container) },
                onRestart = { viewModel.restartContainer(container) }
            )
        }
    }
    if (uiState.preferences.mediaStackFirst) {
        containerGroupItems("media-stack", "MEDIA STACK", groups.mediaStack, showHeader = true)
        containerGroupItems("other-containers", "OTHER CONTAINERS", groups.other, showHeader = true)
    } else {
        containerGroupItems("all-containers", "CONTAINERS", groups.all, showHeader = false)
    }
    sectionMessage("Containers", snapshot.containers.error, snapshot.containers.updatedAt)
    if (groups.all.isEmpty() && uiState.containerStateAvailable) {
        item(key = "no-containers", contentType = "muted_text") { MutedText("No containers") }
    }

    item(key = "access", contentType = "access_summary") { UnraidAccessSummary(uiState.capabilities, Modifier.padding(top = Spacing.sm)) }
    uiState.lastRefreshMillis?.let { millis ->
        item(key = "last-updated", contentType = "last_updated") {
            Box(Modifier.fillMaxWidth().padding(top = Spacing.sm), contentAlignment = Alignment.CenterEnd) {
                Text(
                    "Last updated: ${formatClockTime(millis, withSeconds = false)}",
                    style = AppTypography.Caption,
                    color = TextMuted
                )
            }
        }
    }
}

private fun LazyListScope.sectionMessage(title: String, error: String?, updatedAt: Long?) {
    if (error == null) return
    item(key = "message-$title", contentType = "section_message") { UnraidSectionMessage(title, error, updatedAt) }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Box(Modifier.size(3.dp, 20.dp).background(AppGradients.cardBorder(1f, 1f), CircleShape))
        Text(text, style = AppTypography.Headline, color = TextPrimary)
    }
}

@Composable
private fun MutedText(text: String) {
    Text(text, style = AppTypography.Subheadline, color = TextMuted)
}
