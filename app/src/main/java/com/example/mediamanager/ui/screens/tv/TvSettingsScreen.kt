package com.example.mediamanager.ui.screens.tv

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Surface
import com.example.mediamanager.BuildConfig
import com.example.mediamanager.ui.screens.settings.SettingsViewModel
import com.example.mediamanager.ui.screens.settings.SettingsSaveFeedback
import com.example.mediamanager.ui.screens.settings.TestResult
import com.example.mediamanager.ui.screens.settings.TestingService
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.Background
import com.example.mediamanager.ui.theme.CardBackground
import com.example.mediamanager.ui.theme.Error
import com.example.mediamanager.ui.theme.Primary
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.Success
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.TextSecondary
import com.example.mediamanager.ui.theme.Warning
import kotlinx.coroutines.delay

/**
 * TV-optimized Settings screen with proper D-pad navigation.
 * Uses flat layout with focusable items instead of expandable sections.
 */
@Composable
fun TvSettingsScreen(
    onOpenArrManagement: () -> Unit = {},
    onOpenUnraid: () -> Unit = {},
    onOpenOperations: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsSaveFeedback(uiState, viewModel)
    val context = LocalContext.current

    // Dialog state for editing text fields
    var editingField by remember { mutableStateOf<EditingField?>(null) }
    var showClearConfirmation by remember { mutableStateOf(false) }
    var pendingEnableAlerts by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.updateAlertsEnabled(granted && pendingEnableAlerts)
        pendingEnableAlerts = false
    }

    // Auto-dismiss backup/restore message
    LaunchedEffect(uiState.backupRestoreMessage) {
        if (uiState.backupRestoreMessage != null) {
            delay(3000)
            viewModel.clearBackupRestoreMessage()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Spacing.xl,
                end = Spacing.xl,
                top = Spacing.lg,
                bottom = Spacing.xxl
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            // Header
            item {
                Text(
                    text = "Settings",
                    style = AppTypography.LargeTitle,
                    color = TextPrimary,
                    modifier = Modifier.padding(bottom = Spacing.md)
                )
            }

            // Media Services Section
            item {
                TvSettingsSectionHeader(title = "Media Services")
            }

            // Sonarr
            item {
                TvServiceCard(
                    icon = Icons.Default.LiveTv,
                    title = "Sonarr",
                    subtitle = "TV show management",
                    url = uiState.sonarrUrl,
                    apiKey = uiState.sonarrApiKey,
                    testResult = uiState.sonarrTestResult,
                    isTesting = uiState.isTesting == TestingService.SONARR,
                    onEditUrl = { editingField = EditingField.SonarrUrl(uiState.sonarrUrl) },
                    onEditApiKey = { editingField = EditingField.SonarrApiKey(uiState.sonarrApiKey) },
                    onTestConnection = viewModel::testSonarrConnection
                )
            }

            // Radarr
            item {
                TvServiceCard(
                    icon = Icons.Default.Movie,
                    title = "Radarr",
                    subtitle = "Movie management",
                    url = uiState.radarrUrl,
                    apiKey = uiState.radarrApiKey,
                    testResult = uiState.radarrTestResult,
                    isTesting = uiState.isTesting == TestingService.RADARR,
                    onEditUrl = { editingField = EditingField.RadarrUrl(uiState.radarrUrl) },
                    onEditApiKey = { editingField = EditingField.RadarrApiKey(uiState.radarrApiKey) },
                    onTestConnection = viewModel::testRadarrConnection
                )
            }

            item {
                TvActionButton(
                    icon = Icons.Default.Storage,
                    title = "Advanced Radarr & Sonarr",
                    subtitle = "Instances, collections, imports, indexers, and clients",
                    onClick = onOpenArrManagement
                )
            }

            // Bazarr
            item {
                TvServiceCard(
                    icon = Icons.Default.Subtitles,
                    title = "Bazarr",
                    subtitle = "Subtitle management",
                    url = uiState.bazarrUrl,
                    apiKey = uiState.bazarrApiKey,
                    testResult = uiState.bazarrTestResult,
                    isTesting = uiState.isTesting == TestingService.BAZARR,
                    onEditUrl = { editingField = EditingField.BazarrUrl(uiState.bazarrUrl) },
                    onEditApiKey = { editingField = EditingField.BazarrApiKey(uiState.bazarrApiKey) },
                    onTestConnection = viewModel::testBazarrConnection
                )
            }

            // SABnzbd
            item {
                TvServiceCard(
                    icon = Icons.Default.Download,
                    title = "SABnzbd",
                    subtitle = "Download client",
                    url = uiState.sabnzbdUrl,
                    apiKey = uiState.sabnzbdApiKey,
                    testResult = uiState.sabnzbdTestResult,
                    isTesting = uiState.isTesting == TestingService.SABNZBD,
                    onEditUrl = { editingField = EditingField.SabnzbdUrl(uiState.sabnzbdUrl) },
                    onEditApiKey = { editingField = EditingField.SabnzbdApiKey(uiState.sabnzbdApiKey) },
                    onTestConnection = viewModel::testSabnzbdConnection
                )
            }

            // Discovery Section
            item {
                Spacer(modifier = Modifier.height(Spacing.md))
                TvSettingsSectionHeader(title = "Discovery")
            }

            // TMDB
            item {
                TvTokenCard(
                    icon = Icons.Default.Search,
                    title = "TMDB",
                    subtitle = "The Movie Database",
                    token = uiState.tmdbToken,
                    testResult = uiState.tmdbTestResult,
                    isTesting = uiState.isTesting == TestingService.TMDB,
                    onEditToken = { editingField = EditingField.TmdbToken(uiState.tmdbToken) },
                    onTestConnection = viewModel::testTmdbConnection
                )
            }

            // Server Section
            item {
                Spacer(modifier = Modifier.height(Spacing.md))
                TvSettingsSectionHeader(title = "Server")
            }

            item {
                TvActionButton(
                    icon = Icons.Default.Storage,
                    title = "Unraid",
                    subtitle = "Connection, access and display preferences",
                    onClick = onOpenUnraid
                )
            }

            // Alerts Section
            item {
                Spacer(modifier = Modifier.height(Spacing.md))
                TvSettingsSectionHeader(title = "Alerts")
            }

            item {
                TvActionButton(
                    icon = Icons.Default.Notifications,
                    title = "Operations Center",
                    subtitle = "Health inbox, activity history, actions, and alert rules",
                    onClick = onOpenOperations
                )
            }

            item {
                TvActionButton(
                    icon = Icons.Default.Notifications,
                    title = if (uiState.alertsEnabled) "Background Alerts On" else "Background Alerts Off",
                    subtitle = if (uiState.alertsEnabled && !hasNotificationPermission(context)) {
                        "Permission required to deliver notifications"
                    } else {
                        "Individually configured Operations Center notifications"
                    },
                    onClick = {
                        val shouldEnable = !uiState.alertsEnabled
                        if (shouldEnable && !hasNotificationPermission(context)) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                pendingEnableAlerts = true
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                viewModel.updateAlertsEnabled(true)
                            }
                        } else {
                            pendingEnableAlerts = false
                            viewModel.updateAlertsEnabled(shouldEnable)
                        }
                    },
                    isActive = uiState.alertsEnabled
                )
            }

            item {
                Spacer(modifier = Modifier.height(Spacing.md))
                TvSettingsSectionHeader(title = "About")
            }

            // Data Section
            item {
                Spacer(modifier = Modifier.height(Spacing.md))
                TvSettingsSectionHeader(title = "Data")
            }

            // Clear All Settings
            item {
                TvActionButton(
                    icon = Icons.Default.Delete,
                    title = "Clear All Settings",
                    subtitle = "Remove all saved data",
                    onClick = { showClearConfirmation = true },
                    isDestructive = true
                )
            }

            // Backup/Restore Message
            if (uiState.backupRestoreMessage != null) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = Spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = if (uiState.backupRestoreMessage?.success == true) Success else Error,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = uiState.backupRestoreMessage?.message ?: "",
                            style = AppTypography.Body,
                            color = if (uiState.backupRestoreMessage?.success == true) Success else Error
                        )
                    }
                }
            }

            // Save Button
            item {
                Spacer(modifier = Modifier.height(Spacing.lg))
                TvPrimaryButton(
                    text = if (uiState.isSaving) "Saving..." else "Save Settings",
                    icon = Icons.Default.Save,
                    onClick = viewModel::saveSettings,
                    enabled = uiState.canSave,
                    isLoading = uiState.isSaving
                )
            }

            // App info footer
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = Spacing.xl),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "MediaManager",
                        style = AppTypography.Caption,
                        color = TextMuted
                    )
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME}",
                        style = AppTypography.Caption,
                        color = TextMuted
                    )
                }
            }
        }
    }

    // Edit Dialog
    editingField?.let { field ->
        TvEditDialog(
            title = field.title,
            value = field.value,
            isPassword = field.isPassword,
            placeholder = field.placeholder,
            onDismiss = { editingField = null },
            onConfirm = { newValue ->
                when (field) {
                    is EditingField.SonarrUrl -> viewModel.updateSonarrUrl(newValue)
                    is EditingField.SonarrApiKey -> viewModel.updateSonarrApiKey(newValue)
                    is EditingField.RadarrUrl -> viewModel.updateRadarrUrl(newValue)
                    is EditingField.RadarrApiKey -> viewModel.updateRadarrApiKey(newValue)
                    is EditingField.BazarrUrl -> viewModel.updateBazarrUrl(newValue)
                    is EditingField.BazarrApiKey -> viewModel.updateBazarrApiKey(newValue)
                    is EditingField.SabnzbdUrl -> viewModel.updateSabnzbdUrl(newValue)
                    is EditingField.SabnzbdApiKey -> viewModel.updateSabnzbdApiKey(newValue)
                    is EditingField.TmdbToken -> viewModel.updateTmdbToken(newValue)
                }
                editingField = null
            }
        )
    }

    if (showClearConfirmation) {
        TvConfirmDialog(
            title = "Clear All Settings?",
            message = "This removes all saved server URLs, API keys, and tokens from this TV. You will need to enter them again.",
            confirmText = "Clear All",
            onDismiss = { showClearConfirmation = false },
            onConfirm = {
                showClearConfirmation = false
                viewModel.clearAllSettings()
            }
        )
    }
}

/**
 * Sealed class representing fields that can be edited
 */
private sealed class EditingField(
    val title: String,
    val value: String,
    val isPassword: Boolean,
    val placeholder: String
) {
    class SonarrUrl(value: String) : EditingField("Sonarr URL", value, false, "http://10.123.45.100:8989")
    class SonarrApiKey(value: String) : EditingField("Sonarr API Key", value, true, "Enter API key")
    class RadarrUrl(value: String) : EditingField("Radarr URL", value, false, "http://10.123.45.100:7878")
    class RadarrApiKey(value: String) : EditingField("Radarr API Key", value, true, "Enter API key")
    class BazarrUrl(value: String) : EditingField("Bazarr URL", value, false, "http://10.123.45.100:6767")
    class BazarrApiKey(value: String) : EditingField("Bazarr API Key", value, true, "Enter API key")
    class SabnzbdUrl(value: String) : EditingField("SABnzbd URL", value, false, "http://10.123.45.100:8080")
    class SabnzbdApiKey(value: String) : EditingField("SABnzbd API Key", value, true, "Enter API key")
    class TmdbToken(value: String) : EditingField("TMDB Token", value, true, "Enter bearer token")
}

@Composable
private fun TvSettingsSectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        style = AppTypography.Caption,
        color = TextMuted,
        modifier = Modifier.padding(vertical = Spacing.xs)
    )
}

/**
 * TV-optimized service card with focusable edit buttons
 */
@Composable
private fun TvServiceCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    url: String,
    apiKey: String,
    testResult: TestResult?,
    isTesting: Boolean,
    onEditUrl: () -> Unit,
    onEditApiKey: () -> Unit,
    onTestConnection: () -> Unit
) {
    val connectionStatus = when {
        testResult?.success == true -> ConnectionStatus.CONNECTED
        testResult?.success == false -> ConnectionStatus.FAILED
        url.isNotBlank() && apiKey.isNotBlank() -> ConnectionStatus.UNTESTED
        else -> ConnectionStatus.NOT_CONFIGURED
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CardBackground)
            .padding(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        // Header row with icon, title, and status
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Background),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Secondary,
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(modifier = Modifier.width(Spacing.sm))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = AppTypography.Title2,
                    color = TextPrimary
                )
                Text(
                    text = subtitle,
                    style = AppTypography.Caption,
                    color = TextSecondary
                )
            }

            TvConnectionStatusBadge(status = connectionStatus)
        }

        HorizontalDivider(color = Background, thickness = 1.dp)

        // URL field
        TvEditableField(
            label = "URL",
            value = url.ifBlank { "Not configured" },
            isConfigured = url.isNotBlank(),
            onClick = onEditUrl
        )

        // API Key field
        TvEditableField(
            label = "API Key",
            value = if (apiKey.isNotBlank()) "••••••••••••" else "Not configured",
            isConfigured = apiKey.isNotBlank(),
            onClick = onEditApiKey
        )

        // Test connection button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TvSmallButton(
                text = if (isTesting) "Testing..." else "Test Connection",
                onClick = onTestConnection,
                enabled = url.isNotBlank() && apiKey.isNotBlank() && !isTesting,
                isLoading = isTesting
            )

            testResult?.let { result ->
                Text(
                    text = result.message,
                    style = AppTypography.Caption,
                    color = if (result.success) Success else Error
                )
            }
        }
    }
}

/**
 * TV-optimized token card (for TMDB which only needs a token)
 */
@Composable
private fun TvTokenCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    token: String,
    testResult: TestResult?,
    isTesting: Boolean,
    onEditToken: () -> Unit,
    onTestConnection: () -> Unit
) {
    val connectionStatus = when {
        testResult?.success == true -> ConnectionStatus.CONNECTED
        testResult?.success == false -> ConnectionStatus.FAILED
        token.isNotBlank() -> ConnectionStatus.UNTESTED
        else -> ConnectionStatus.NOT_CONFIGURED
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CardBackground)
            .padding(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        // Header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Background),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Secondary,
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(modifier = Modifier.width(Spacing.sm))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = AppTypography.Title2,
                    color = TextPrimary
                )
                Text(
                    text = subtitle,
                    style = AppTypography.Caption,
                    color = TextSecondary
                )
            }

            TvConnectionStatusBadge(status = connectionStatus)
        }

        HorizontalDivider(color = Background, thickness = 1.dp)

        // Token field
        TvEditableField(
            label = "Bearer Token",
            value = if (token.isNotBlank()) "••••••••••••" else "Not configured",
            isConfigured = token.isNotBlank(),
            onClick = onEditToken
        )

        // Test connection button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TvSmallButton(
                text = if (isTesting) "Testing..." else "Test Connection",
                onClick = onTestConnection,
                enabled = token.isNotBlank() && !isTesting,
                isLoading = isTesting
            )

            testResult?.let { result ->
                Text(
                    text = result.message,
                    style = AppTypography.Caption,
                    color = if (result.success) Success else Error
                )
            }
        }
    }
}

/**
 * Focusable field row that opens edit dialog
 */
@Composable
internal fun TvEditableField(
    label: String,
    value: String,
    isConfigured: Boolean,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(8.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Background,
            focusedContainerColor = Background
        ),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(2.dp, Secondary),
                shape = RoundedCornerShape(8.dp)
            )
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
        glow = ClickableSurfaceDefaults.glow(
            focusedGlow = Glow(
                elevationColor = Secondary.copy(alpha = 0.3f),
                elevation = 8.dp
            )
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.sm, vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = AppTypography.Caption,
                    color = TextMuted
                )
                Text(
                    text = value,
                    style = AppTypography.Body,
                    color = if (isConfigured) TextPrimary else TextMuted
                )
            }
            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = "Edit $label",
                tint = if (isFocused) Secondary else TextMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Small focusable button for actions like "Test Connection"
 */
@Composable
private fun TvSmallButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    isLoading: Boolean = false
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(8.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (enabled) Primary.copy(alpha = 0.2f) else Background,
            focusedContainerColor = if (enabled) Primary.copy(alpha = 0.4f) else Background,
            disabledContainerColor = Background
        ),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(2.dp, if (enabled) Secondary else TextMuted),
                shape = RoundedCornerShape(8.dp)
            )
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = if (enabled) 1.05f else 1f),
        glow = ClickableSurfaceDefaults.glow(
            focusedGlow = Glow(
                elevationColor = Secondary.copy(alpha = if (enabled) 0.4f else 0f),
                elevation = 8.dp
            )
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = Secondary
                )
            }
            Text(
                text = text,
                style = AppTypography.Subheadline,
                color = if (enabled) Secondary else TextMuted
            )
        }
    }
}

/**
 * Primary action button (like Save)
 */
@Composable
private fun TvPrimaryButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    enabled: Boolean = true,
    isLoading: Boolean = false
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(12.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (enabled) Primary else Primary.copy(alpha = 0.5f),
            focusedContainerColor = if (enabled) Primary.copy(alpha = 0.8f) else Primary.copy(alpha = 0.5f),
            disabledContainerColor = Primary.copy(alpha = 0.5f)
        ),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(3.dp, Secondary),
                shape = RoundedCornerShape(12.dp)
            )
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = if (enabled) 1.03f else 1f),
        glow = ClickableSurfaceDefaults.glow(
            focusedGlow = Glow(
                elevationColor = Primary.copy(alpha = 0.5f),
                elevation = 16.dp
            )
        )
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    strokeWidth = 2.dp,
                    color = TextPrimary
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = TextPrimary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(Spacing.sm))
                Text(
                    text = text,
                    style = AppTypography.Button,
                    color = TextPrimary
                )
            }
        }
    }
}

/**
 * Action button for data operations (backup, restore, clear)
 */
@Composable
private fun TvActionButton(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    isDestructive: Boolean = false,
    isActive: Boolean = false
) {
    val accentColor = when {
        isDestructive -> Error
        isActive -> Success
        else -> Secondary
    }

    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(12.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = CardBackground,
            focusedContainerColor = CardBackground
        ),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(2.dp, accentColor),
                shape = RoundedCornerShape(12.dp)
            )
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
        glow = ClickableSurfaceDefaults.glow(
            focusedGlow = Glow(
                elevationColor = accentColor.copy(alpha = 0.4f),
                elevation = 12.dp
            )
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isDestructive) Error.copy(alpha = 0.15f) else Background),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(modifier = Modifier.width(Spacing.sm))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = AppTypography.Headline,
                    color = if (isDestructive) Error else TextPrimary
                )
                Text(
                    text = subtitle,
                    style = AppTypography.Caption,
                    color = TextSecondary
                )
            }
        }
    }
}

private fun hasNotificationPermission(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return true
    }
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS
    ) == PackageManager.PERMISSION_GRANTED
}

/**
 * Connection status badge
 */
private enum class ConnectionStatus {
    CONNECTED, FAILED, UNTESTED, NOT_CONFIGURED
}

@Composable
private fun TvConnectionStatusBadge(status: ConnectionStatus) {
    val (color, label) = when (status) {
        ConnectionStatus.CONNECTED -> Success to "Connected"
        ConnectionStatus.FAILED -> Error to "Failed"
        ConnectionStatus.UNTESTED -> Warning to "Untested"
        ConnectionStatus.NOT_CONFIGURED -> TextMuted to "Not configured"
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xxs)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = AppTypography.Caption,
            color = color
        )
    }
}

/**
 * TV-optimized edit dialog for text input
 */
@Composable
internal fun TvEditDialog(
    title: String,
    value: String,
    isPassword: Boolean,
    placeholder: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember { mutableStateOf(value) }
    var showPassword by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(CardBackground)
                .padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            Text(
                text = title,
                style = AppTypography.Title2,
                color = TextPrimary
            )

            // Text input field
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Background)
                    .padding(Spacing.md),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester),
                    textStyle = AppTypography.Body.copy(color = TextPrimary),
                    singleLine = true,
                    visualTransformation = if (isPassword && !showPassword)
                        PasswordVisualTransformation()
                    else
                        VisualTransformation.None,
                    cursorBrush = SolidColor(Secondary),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (isPassword) KeyboardType.Password else KeyboardType.Uri,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { onConfirm(text) }
                    ),
                    decorationBox = { innerTextField ->
                        Box {
                            if (text.isEmpty()) {
                                Text(
                                    text = placeholder,
                                    style = AppTypography.Body,
                                    color = TextMuted
                                )
                            }
                            innerTextField()
                        }
                    }
                )

                if (isPassword) {
                    Spacer(modifier = Modifier.width(Spacing.sm))
                    TvIconButton(
                        icon = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        onClick = { showPassword = !showPassword },
                        contentDescription = if (showPassword) "Hide" else "Show"
                    )
                }
            }

            // Action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                TvDialogButton(
                    text = "Cancel",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    isPrimary = false
                )
                TvDialogButton(
                    text = "Save",
                    onClick = { onConfirm(text) },
                    modifier = Modifier.weight(1f),
                    isPrimary = true
                )
            }
        }
    }
}

@Composable
private fun TvIconButton(
    icon: ImageVector,
    onClick: () -> Unit,
    contentDescription: String?
) {
    var isFocused by remember { mutableStateOf(false) }

    Surface(
        onClick = onClick,
        modifier = Modifier
            .size(40.dp)
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = CardBackground,
            focusedContainerColor = CardBackground
        ),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(2.dp, Secondary),
                shape = CircleShape
            )
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (isFocused) Secondary else TextMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun TvConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val cancelFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        cancelFocusRequester.requestFocus()
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(CardBackground)
                .padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            Text(
                text = title,
                style = AppTypography.Title2,
                color = TextPrimary
            )
            Text(
                text = message,
                style = AppTypography.Body,
                color = TextSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                TvDialogButton(
                    text = "Cancel",
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(cancelFocusRequester),
                    isPrimary = false
                )
                TvDialogButton(
                    text = confirmText,
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f),
                    isPrimary = true,
                    isDestructive = true
                )
            }
        }
    }
}

@Composable
private fun TvDialogButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPrimary: Boolean,
    isDestructive: Boolean = false
) {
    val container = when {
        isDestructive -> Error
        isPrimary -> Primary
        else -> Background
    }
    val focusedContainer = when {
        isDestructive -> Error.copy(alpha = 0.85f)
        isPrimary -> Primary.copy(alpha = 0.8f)
        else -> Background
    }

    Surface(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(8.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = container,
            focusedContainerColor = focusedContainer
        ),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(2.dp, if (isDestructive) Error else Secondary),
                shape = RoundedCornerShape(8.dp)
            )
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
        glow = ClickableSurfaceDefaults.glow(
            focusedGlow = Glow(
                elevationColor = (if (isDestructive) Error else Secondary).copy(alpha = 0.3f),
                elevation = 8.dp
            )
        )
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = AppTypography.Button,
                color = if (isPrimary || isDestructive) TextPrimary else TextSecondary
            )
        }
    }
}
