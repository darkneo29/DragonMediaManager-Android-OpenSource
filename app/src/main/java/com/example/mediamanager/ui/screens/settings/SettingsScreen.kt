package com.example.mediamanager.ui.screens.settings

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.withFrameNanos
import com.example.mediamanager.ui.components.LocalToastState
import com.example.mediamanager.ui.components.ToastStyle
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import com.example.mediamanager.ui.components.adaptive.AdaptiveModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import com.example.mediamanager.domain.model.LogRecord
import com.example.mediamanager.domain.model.ServiceBackup
import com.example.mediamanager.ui.components.adaptive.AdaptiveAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.core.content.ContextCompat
import com.example.mediamanager.BuildConfig
import com.example.mediamanager.domain.model.WhatsNewCatalog
import com.example.mediamanager.ui.components.adaptive.AdaptiveContent
import com.example.mediamanager.ui.components.adaptive.AdaptiveSupportingPaneLayout
import com.example.mediamanager.ui.util.LocalMediaWindowState
import com.example.mediamanager.ui.util.MediaWindowPosture
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.Background
import com.example.mediamanager.ui.theme.CardBackground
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
import com.example.mediamanager.data.backup.BackupError
import com.example.mediamanager.data.backup.BackupException
import com.example.mediamanager.data.backup.SettingsBackupCodec
import com.example.mediamanager.ui.components.ApiKeyGuideService
import com.example.mediamanager.ui.components.ApiKeyGuideSheet
import com.example.mediamanager.ui.components.ApiKeyHelpIconButton
import com.example.mediamanager.util.PendingBackupImport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    initialService: ApiKeyGuideService? = null,
    onBackClick: () -> Unit = {},
    onOpenArrManagement: () -> Unit = {},
    onOpenUnraid: () -> Unit = {},
    onOpenOperations: () -> Unit = {},
    onOpenWhatsNew: () -> Unit = {},
    onOpenAddDefaults: () -> Unit = {},
    onOpenSabWarnings: () -> Unit = {},
    showBackButton: Boolean = true,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val windowState = LocalMediaWindowState.current
    var showClearSettingsDialog by rememberSaveable { mutableStateOf(false) }
    var showBackupWarningDialog by rememberSaveable { mutableStateOf(false) }
    var showWearSetupSheet by rememberSaveable { mutableStateOf(false) }
    var showNotifications by rememberSaveable { mutableStateOf(false) }
    if (showNotifications) NotificationDialog(viewModel.push) { showNotifications = false }
    var pendingEnableAlerts by rememberSaveable { mutableStateOf(false) }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        val passphrase = viewModel.consumePendingExportPassphrase()
        uri?.let {
            scope.launch {
                try {
                    val json = viewModel.exportEncryptedBackup(passphrase)
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri, "wt")?.use { outputStream ->
                            outputStream.write(json.toByteArray())
                        } ?: error("Unable to open backup destination")
                    }
                    viewModel.setBackupRestoreMessage(
                        BackupRestoreMessage(success = true, message = "Encrypted backup saved")
                    )
                } catch (e: BackupException) {
                    viewModel.setBackupRestoreMessage(BackupRestoreMessage(false, e.message ?: e.error.message))
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    viewModel.setBackupRestoreMessage(
                        BackupRestoreMessage(success = false, message = "Failed to save backup")
                    )
                }
            }
        }
    }

    val importBackupFromUri: (Uri) -> Unit = { uri ->
        scope.launch {
            val contents = withContext(Dispatchers.IO) {
                runCatching { readBoundedText(context, uri) }
            }
            contents.fold(
                onSuccess = { viewModel.importBackup(it) },
                onFailure = { error ->
                    viewModel.setBackupRestoreMessage(
                        BackupRestoreMessage(
                            success = false,
                            message = (error as? BackupException)?.error?.message ?: "Failed to read backup file"
                        )
                    )
                }
            )
        }
    }

    val openRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let(importBackupFromUri)
    }

    // A .mediabackup opened from Files / Mail / Drive is routed here by MainActivity.
    val pendingImport by PendingBackupImport.uri.collectAsStateWithLifecycle()
    LaunchedEffect(pendingImport) {
        if (pendingImport != null) {
            PendingBackupImport.consume()?.let(importBackupFromUri)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.updateAlertsEnabled(granted && pendingEnableAlerts)
        pendingEnableAlerts = false
    }

    SettingsSaveFeedback(uiState, viewModel)

    LaunchedEffect(uiState.backupRestoreMessage) {
        if (uiState.backupRestoreMessage != null) {
            delay(3000)
            viewModel.clearBackupRestoreMessage()
        }
    }

    Scaffold(
        containerColor = Background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Settings",
                        style = AppTypography.Title1,
                        color = TextPrimary
                    )
                },
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(onClick = onBackClick) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = TextPrimary
                            )
                        }
                    }
                },
                actions = {
                    TextButton(onClick = viewModel::saveSettings, enabled = uiState.canSave) {
                        Text("Save")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Background
                )
            )
        }
    ) { paddingValues ->
        val servicesPaneContent: @Composable () -> Unit = {
            // Media Services Section
            SettingsSection(title = "Media Services") {
                ExpandableServiceItem(
                    icon = Icons.Default.LiveTv,
                    title = "Sonarr",
                    subtitle = "TV show management",
                    url = uiState.sonarrUrl,
                    apiKey = uiState.sonarrApiKey,
                    onUrlChange = viewModel::updateSonarrUrl,
                    onApiKeyChange = viewModel::updateSonarrApiKey,
                    onTestConnection = viewModel::testSonarrConnection,
                    testResult = uiState.sonarrTestResult,
                    isTesting = uiState.isTesting == TestingService.SONARR,
                    urlPlaceholder = "http://10.123.45.100:8989",
                    initiallyExpanded = initialService == ApiKeyGuideService.SONARR,
                    guide = ApiKeyGuideService.SONARR
                )

                HorizontalDivider(
                    modifier = Modifier.padding(start = 56.dp),
                    color = CardBackground,
                    thickness = 1.dp
                )

                ExpandableServiceItem(
                    icon = Icons.Default.Movie,
                    title = "Radarr",
                    subtitle = "Movie management",
                    url = uiState.radarrUrl,
                    apiKey = uiState.radarrApiKey,
                    onUrlChange = viewModel::updateRadarrUrl,
                    onApiKeyChange = viewModel::updateRadarrApiKey,
                    onTestConnection = viewModel::testRadarrConnection,
                    testResult = uiState.radarrTestResult,
                    isTesting = uiState.isTesting == TestingService.RADARR,
                    urlPlaceholder = "http://10.123.45.100:7878",
                    initiallyExpanded = initialService == ApiKeyGuideService.RADARR,
                    guide = ApiKeyGuideService.RADARR
                )

                HorizontalDivider(
                    modifier = Modifier.padding(start = 56.dp),
                    color = CardBackground,
                    thickness = 1.dp
                )

                ExpandableServiceItem(
                    icon = Icons.Default.Description,
                    title = "Bazarr",
                    subtitle = "Subtitle management",
                    url = uiState.bazarrUrl,
                    apiKey = uiState.bazarrApiKey,
                    onUrlChange = viewModel::updateBazarrUrl,
                    onApiKeyChange = viewModel::updateBazarrApiKey,
                    onTestConnection = viewModel::testBazarrConnection,
                    testResult = uiState.bazarrTestResult,
                    isTesting = uiState.isTesting == TestingService.BAZARR,
                    urlPlaceholder = "http://10.123.45.100:6767",
                    initiallyExpanded = initialService == ApiKeyGuideService.BAZARR,
                    guide = ApiKeyGuideService.BAZARR
                )

                HorizontalDivider(
                    modifier = Modifier.padding(start = 56.dp),
                    color = CardBackground,
                    thickness = 1.dp
                )

                ExpandableServiceItem(
                    icon = Icons.Default.Download,
                    title = "SABnzbd",
                    subtitle = "Download client",
                    url = uiState.sabnzbdUrl,
                    apiKey = uiState.sabnzbdApiKey,
                    onUrlChange = viewModel::updateSabnzbdUrl,
                    onApiKeyChange = viewModel::updateSabnzbdApiKey,
                    onTestConnection = viewModel::testSabnzbdConnection,
                    testResult = uiState.sabnzbdTestResult,
                    isTesting = uiState.isTesting == TestingService.SABNZBD,
                    urlPlaceholder = "http://10.123.45.100:8080",
                    initiallyExpanded = initialService == ApiKeyGuideService.SABNZBD,
                    guide = ApiKeyGuideService.SABNZBD
                )
            }

            Spacer(modifier = Modifier.height(Spacing.lg))

            // Discovery Section
            SettingsSection(title = "Discovery") {
                ExpandableTokenItem(
                    icon = Icons.Default.Search,
                    title = "TMDB",
                    subtitle = "The Movie Database",
                    token = uiState.tmdbToken,
                    onTokenChange = viewModel::updateTmdbToken,
                    onTestConnection = viewModel::testTmdbConnection,
                    testResult = uiState.tmdbTestResult,
                    isTesting = uiState.isTesting == TestingService.TMDB,
                    tokenPlaceholder = "Enter your TMDB Bearer token",
                    initiallyExpanded = initialService == ApiKeyGuideService.TMDB,
                    guide = ApiKeyGuideService.TMDB
                )
            }

            Spacer(modifier = Modifier.height(Spacing.lg))

            // Server Section
            SettingsSection(title = "Server") {
                DataActionItem(
                    icon = Icons.Default.Storage,
                    title = "Unraid",
                    subtitle = "Connection, access and display preferences",
                    onClick = onOpenUnraid
                )
            }
        }

        val managementPaneContent: @Composable () -> Unit = {
            SettingsSection(title = "Radarr & Sonarr") {
                DataActionItem(
                    icon = Icons.Default.Storage,
                    title = "Advanced Management",
                    subtitle = "Instances, collections, imports, indexers, and download clients",
                    onClick = onOpenArrManagement
                )
            }

            Spacer(modifier = Modifier.height(Spacing.lg))

            SettingsSection(title = "Adding Media") {
                DataActionItem(
                    icon = Icons.Default.AutoFixHigh,
                    title = "Add Defaults & Presets",
                    subtitle = "Quality, folders, monitoring and tags for new movies and shows",
                    onClick = onOpenAddDefaults
                )
            }

            Spacer(modifier = Modifier.height(Spacing.lg))

            // Troubleshooting Section
            SettingsSection(title = "Troubleshooting") {
                TroubleshootingExpandableItem(
                    icon = Icons.Default.LiveTv,
                    title = "Sonarr",
                    subtitle = "Logs and backups",
                    onViewLogs = viewModel::showSonarrLogs,
                    onRestoreBackup = viewModel::showSonarrBackups
                )

                HorizontalDivider(
                    modifier = Modifier.padding(start = 56.dp),
                    color = CardBackground,
                    thickness = 1.dp
                )

                TroubleshootingExpandableItem(
                    icon = Icons.Default.Movie,
                    title = "Radarr",
                    subtitle = "Logs and backups",
                    onViewLogs = viewModel::showRadarrLogs,
                    onRestoreBackup = viewModel::showRadarrBackups
                )

                HorizontalDivider(
                    modifier = Modifier.padding(start = 56.dp),
                    color = CardBackground,
                    thickness = 1.dp
                )

                DataActionItem(
                    icon = Icons.Default.Warning,
                    title = "SABnzbd Warnings",
                    subtitle = "Server warnings reported by SABnzbd",
                    onClick = onOpenSabWarnings
                )
            }

            Spacer(modifier = Modifier.height(Spacing.lg))

            // Wear OS Section
            SettingsSection(title = "Wear OS") {
                DataActionItem(
                    icon = Icons.Default.Watch,
                    title = "Watch App Setup",
                    subtitle = "Install Dragon Media Manager on your watch",
                    onClick = { showWearSetupSheet = true }
                )
            }

            Spacer(modifier = Modifier.height(Spacing.lg))

            // Alerts Section
            SettingsSection(title = "Alerts") {
                DataActionItem(
                    icon = Icons.Default.Notifications,
                    title = "Notifications",
                    subtitle = if (com.example.mediamanager.BuildConfig.PUSH_RELAY_URL.isEmpty())
                        "Test this device and manage Android permissions"
                    else "Test this device and connect Radarr or Sonarr webhooks",
                    onClick = { showNotifications = true }
                )

                DataActionItem(
                    icon = Icons.Default.Notifications,
                    title = "Operations Center",
                    subtitle = "Health inbox, activity history, actions, and alert rules",
                    onClick = onOpenOperations
                )

                HorizontalDivider(
                    modifier = Modifier.padding(start = 56.dp),
                    color = CardBackground,
                    thickness = 1.dp
                )

                ToggleSettingItem(
                    icon = Icons.Default.Notifications,
                    title = "Background Alerts",
                    subtitle = if (uiState.alertsEnabled && !hasNotificationPermission(context)) {
                        "Permission required to deliver notifications"
                    } else {
                        "Check Operations Center rules about every 30 minutes"
                    },
                    enabled = uiState.alertsEnabled,
                    onEnabledChange = { enabled ->
                        if (enabled && !hasNotificationPermission(context)) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                pendingEnableAlerts = true
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                viewModel.updateAlertsEnabled(true)
                            }
                        } else {
                            pendingEnableAlerts = false
                            viewModel.updateAlertsEnabled(enabled)
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.height(Spacing.lg))

            // Data Section
            SettingsSection(title = "Data") {
                DataActionItem(
                    icon = Icons.Default.CloudUpload,
                    title = "Backup Settings",
                    subtitle = "Passphrase-encrypted .mediabackup, compatible with the iOS app",
                    onClick = { showBackupWarningDialog = true }
                )

                HorizontalDivider(
                    modifier = Modifier.padding(start = 56.dp),
                    color = CardBackground,
                    thickness = 1.dp
                )

                DataActionItem(
                    icon = Icons.Default.CloudDownload,
                    title = "Restore Settings",
                    subtitle = "Import a .mediabackup from Android or iOS (or a legacy .json)",
                    onClick = {
                        openRestoreLauncher.launch(
                            arrayOf(
                                "application/octet-stream",
                                "application/x-mediabackup",
                                "application/json",
                                "text/plain"
                            )
                        )
                    }
                )

                HorizontalDivider(
                    modifier = Modifier.padding(start = 56.dp),
                    color = CardBackground,
                    thickness = 1.dp
                )

                DataActionItem(
                    icon = Icons.Default.Delete,
                    title = "Clear All Settings",
                    subtitle = "Remove all saved data",
                    onClick = { showClearSettingsDialog = true },
                    isDestructive = true
                )

                // Show backup/restore message if present
                uiState.backupRestoreMessage?.let { msg ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = if (msg.success) Success else Error,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = msg.message,
                            style = AppTypography.Caption,
                            color = if (msg.success) Success else Error
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(Spacing.lg))

            // About Section
            SettingsSection(title = "About") {
                DataActionItem(
                    icon = Icons.Default.AutoAwesome,
                    title = "What's New",
                    subtitle = WhatsNewCatalog.latest?.let { "${it.title} · ${it.subtitle}" }
                        ?: "Feature log",
                    onClick = onOpenWhatsNew
                )
            }
        }

        val saveButtonContent: @Composable () -> Unit = {
            Button(
                onClick = viewModel::saveSettings,
                enabled = uiState.canSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.md)
                    .height(52.dp),
                shape = RoundedCornerShape(Radius.md),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Primary,
                    contentColor = TextPrimary,
                    disabledContainerColor = Primary.copy(alpha = 0.5f)
                )
            ) {
                if (uiState.isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = TextPrimary
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Save,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(Spacing.xs))
                    Text(
                        text = "Save Settings",
                        style = AppTypography.Button
                    )
                }
            }
        }

        val appFooterContent: @Composable () -> Unit = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = Spacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Dragon Media Manager",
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

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            val useTwoPane = maxWidth >= 720.dp || windowState.posture != MediaWindowPosture.FLAT
            if (useTwoPane) {
                AdaptiveSupportingPaneLayout(
                    modifier = Modifier.fillMaxSize(),
                    primaryWeight = 0.5f,
                    supportingWeight = 0.5f,
                    primaryPane = { paneModifier ->
                        Column(
                            modifier = paneModifier.verticalScroll(rememberScrollState())
                        ) {
                            servicesPaneContent()
                            Spacer(modifier = Modifier.height(Spacing.xl))
                            saveButtonContent()
                            Spacer(modifier = Modifier.height(Spacing.lg))
                        }
                    },
                    supportingPane = { paneModifier ->
                        Column(
                            modifier = paneModifier.verticalScroll(rememberScrollState())
                        ) {
                            managementPaneContent()
                            appFooterContent()
                            Spacer(modifier = Modifier.height(Spacing.lg))
                        }
                    }
                )
            } else {
                AdaptiveContent(
                    modifier = Modifier.fillMaxSize(),
                    maxWidth = 900.dp
                ) { contentModifier ->
                    Column(
                        modifier = contentModifier.verticalScroll(rememberScrollState())
                    ) {
                        servicesPaneContent()
                        Spacer(modifier = Modifier.height(Spacing.lg))
                        managementPaneContent()
                        Spacer(modifier = Modifier.height(Spacing.xl))
                        saveButtonContent()
                        appFooterContent()
                        Spacer(modifier = Modifier.height(Spacing.lg))
                    }
                }
            }
        }
    }

    // Bottom sheets live outside verticalScroll containers so overlays stay independent.
    if (uiState.showSonarrLogsSheet) {
        LogsBottomSheet(
            title = "Sonarr Logs",
            logs = uiState.sonarrLogs,
            isLoading = uiState.isLoadingSonarrLogs,
            error = uiState.troubleshootingError,
            onRetry = viewModel::showSonarrLogs,
            onDismiss = viewModel::hideSonarrLogs
        )
    }

    if (uiState.showRadarrLogsSheet) {
        LogsBottomSheet(
            title = "Radarr Logs",
            logs = uiState.radarrLogs,
            isLoading = uiState.isLoadingRadarrLogs,
            error = uiState.troubleshootingError,
            onRetry = viewModel::showRadarrLogs,
            onDismiss = viewModel::hideRadarrLogs
        )
    }

    if (uiState.showSonarrBackupsSheet) {
        BackupsBottomSheet(
            title = "Restore Sonarr",
            backups = uiState.sonarrBackups,
            isLoading = uiState.isLoadingSonarrBackups,
            isRestoring = uiState.isRestoringBackup,
            error = uiState.troubleshootingError,
            onRetry = viewModel::showSonarrBackups,
            onDismiss = viewModel::hideSonarrBackups,
            onRestoreBackup = viewModel::restoreSonarrBackup
        )
    }

    if (uiState.showRadarrBackupsSheet) {
        BackupsBottomSheet(
            title = "Restore Radarr",
            backups = uiState.radarrBackups,
            isLoading = uiState.isLoadingRadarrBackups,
            isRestoring = uiState.isRestoringBackup,
            error = uiState.troubleshootingError,
            onRetry = viewModel::showRadarrBackups,
            onDismiss = viewModel::hideRadarrBackups,
            onRestoreBackup = viewModel::restoreRadarrBackup
        )
    }

    if (showWearSetupSheet) {
        WearSetupBottomSheet(onDismiss = { showWearSetupSheet = false })
    }

    if (showClearSettingsDialog) {
        AdaptiveAlertDialog(
            onDismissRequest = { showClearSettingsDialog = false },
            containerColor = Surface,
            title = {
                Text(
                    text = "Clear All Settings",
                    style = AppTypography.Title2,
                    color = TextPrimary
                )
            },
            text = {
                Text(
                    text = "This removes saved service credentials and offline libraries from this device. Push delivery will be disabled.",
                    style = AppTypography.Body,
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearSettingsDialog = false
                        viewModel.clearAllSettings()
                    }
                ) {
                    Text(
                        text = "Clear",
                        style = AppTypography.Button,
                        color = Error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearSettingsDialog = false }) {
                    Text(
                        text = "Cancel",
                        style = AppTypography.Button,
                        color = TextSecondary
                    )
                }
            }
        )
    }

    if (showBackupWarningDialog) {
        BackupPassphraseDialog(
            onDismiss = { showBackupWarningDialog = false },
            onConfirm = { passphrase ->
                showBackupWarningDialog = false
                viewModel.setPendingExportPassphrase(passphrase)
                createBackupLauncher.launch(SettingsBackupCodec.generateFileName())
            }
        )
    }

    if (uiState.showRestorePassphrasePrompt) {
        RestorePassphraseDialog(
            isWorking = uiState.isRestoringSettings,
            error = uiState.restorePassphraseError,
            onDismiss = viewModel::cancelRestore,
            onSubmit = viewModel::submitRestorePassphrase
        )
    }
}

/** Reads a backup document, refusing anything over the 5 MB limit (iOS `readBackupData`). */
private fun readBoundedText(context: Context, uri: Uri): String {
    val limit = SettingsBackupCodec.MAX_BACKUP_BYTES
    val stream = context.contentResolver.openInputStream(uri)
        ?: throw BackupException(BackupError.DECODING_FAILED)
    stream.use { input ->
        val buffer = java.io.ByteArrayOutputStream()
        val chunk = ByteArray(64 * 1024)
        while (true) {
            val read = input.read(chunk)
            if (read < 0) break
            buffer.write(chunk, 0, read)
            if (buffer.size() > limit) throw BackupException(BackupError.FILE_TOO_LARGE)
        }
        return buffer.toString(Charsets.UTF_8.name())
    }
}

@Composable
private fun BackupPassphraseDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var passphrase by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    val trimmed = passphrase.trim()
    val mismatch = confirm.isNotEmpty() && confirm.trim() != trimmed
    val canExport = trimmed.length >= 8 && confirm.trim() == trimmed

    AdaptiveAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Encrypt Backup") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(
                    "API keys and tokens are encrypted with this passphrase (AES-256-GCM). " +
                        "The .mediabackup file can be restored on Android or in the iOS app, " +
                        "and you will need this passphrase to restore it."
                )
                SettingsTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = "Passphrase",
                    placeholder = "At least 8 characters",
                    isPassword = true
                )
                SettingsTextField(
                    value = confirm,
                    onValueChange = { confirm = it },
                    label = "Confirm Passphrase",
                    placeholder = "Re-enter passphrase",
                    isPassword = true
                )
                if (mismatch) {
                    Text("Passphrases do not match", style = AppTypography.Caption, color = Error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(trimmed) }, enabled = canExport) { Text("Export") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun RestorePassphraseDialog(
    isWorking: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var passphrase by remember { mutableStateOf("") }

    AdaptiveAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Enter Backup Passphrase") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text("This backup's API keys are encrypted. Enter the passphrase used when it was created.")
                SettingsTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = "Passphrase",
                    placeholder = "Backup passphrase",
                    isPassword = true
                )
                if (error != null) {
                    Text(error, style = AppTypography.Caption, color = Error)
                }
                if (isWorking) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSubmit(passphrase) },
                enabled = passphrase.isNotBlank() && !isWorking
            ) { Text("Restore") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column {
        Text(
            text = title.uppercase(),
            style = AppTypography.Caption,
            color = TextMuted,
            modifier = Modifier.padding(
                start = Spacing.md,
                end = Spacing.md,
                bottom = Spacing.xs
            )
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.md)
                .clip(RoundedCornerShape(Radius.md))
                .background(Surface)
        ) {
            Column {
                content()
            }
        }
    }
}

@Composable
private fun rememberSetupRequester(initiallyExpanded: Boolean): BringIntoViewRequester {
    val requester = remember { BringIntoViewRequester() }
    var pending by rememberSaveable { mutableStateOf(initiallyExpanded) }
    LaunchedEffect(requester) {
        if (pending) {
            withFrameNanos { }
            requester.bringIntoView()
            pending = false
        }
    }
    return requester
}

@Composable
private fun ExpandableServiceItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    url: String,
    apiKey: String,
    onUrlChange: (String) -> Unit,
    onApiKeyChange: (String) -> Unit,
    onTestConnection: () -> Unit,
    testResult: TestResult?,
    isTesting: Boolean,
    urlPlaceholder: String,
    initiallyExpanded: Boolean = false,
    guide: ApiKeyGuideService? = null
) {
    var isExpanded by rememberSaveable { mutableStateOf(initiallyExpanded) }
    val requester = rememberSetupRequester(initiallyExpanded)
    var showApiKey by remember { mutableStateOf(false) }
    var showGuide by rememberSaveable { mutableStateOf(false) }

    if (showGuide && guide != null) {
        ApiKeyGuideSheet(service = guide, onDismiss = { showGuide = false })
    }

    val rotationAngle by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = tween(200),
        label = "rotation"
    )

    val connectionStatus = when {
        testResult?.success == true -> ConnectionStatus.CONNECTED
        testResult?.success == false -> ConnectionStatus.FAILED
        url.isNotBlank() && apiKey.isNotBlank() -> ConnectionStatus.UNTESTED
        else -> ConnectionStatus.NOT_CONFIGURED
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(requester)
            .animateContentSize(animationSpec = tween(200))
    ) {
        // Header Row (always visible)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { isExpanded = !isExpanded }
                .padding(Spacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Service Icon
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(Radius.sm))
                    .background(CardBackground),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Secondary,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(Spacing.sm))

            // Title and subtitle
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = AppTypography.Headline,
                    color = TextPrimary
                )
                Text(
                    text = subtitle,
                    style = AppTypography.Caption,
                    color = TextSecondary
                )
            }

            // Connection status indicator
            ConnectionStatusIndicator(status = connectionStatus)

            Spacer(modifier = Modifier.width(Spacing.xs))

            // Expand/Collapse arrow
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = if (isExpanded) "Collapse" else "Expand",
                tint = TextMuted,
                modifier = Modifier
                    .size(24.dp)
                    .rotate(rotationAngle)
            )
        }

        // Expandable content
        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = Spacing.md,
                        end = Spacing.md,
                        bottom = Spacing.md
                    ),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                // URL Field
                SettingsTextField(
                    value = url,
                    onValueChange = onUrlChange,
                    label = "URL",
                    placeholder = urlPlaceholder,
                    keyboardType = KeyboardType.Uri
                )

                if (url.trim().startsWith("http://", ignoreCase = true)) {
                    Text(
                        text = "Insecure LAN connection: the API key and traffic are not encrypted. Prefer HTTPS when available.",
                        style = AppTypography.Caption,
                        color = Warning
                    )
                }

                // API Key Field
                SettingsTextField(
                    value = apiKey,
                    onValueChange = onApiKeyChange,
                    label = "API Key",
                    placeholder = "Enter API key",
                    isPassword = !showApiKey,
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (guide != null) {
                                ApiKeyHelpIconButton(service = guide, onClick = { showGuide = true })
                            }
                            IconButton(onClick = { showApiKey = !showApiKey }) {
                                Icon(
                                    imageVector = if (showApiKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showApiKey) "Hide" else "Show",
                                    tint = TextMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                )

                // Test Connection Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Test Button
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(Radius.sm))
                            .clickable(
                                enabled = url.isNotBlank() && apiKey.isNotBlank() && !isTesting,
                                onClick = onTestConnection
                            )
                            .padding(vertical = Spacing.xs, horizontal = Spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                    ) {
                        if (isTesting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = Secondary
                            )
                        }
                        Text(
                            text = if (isTesting) "Testing..." else "Test Connection",
                            style = AppTypography.Subheadline,
                            color = if (url.isNotBlank() && apiKey.isNotBlank() && !isTesting)
                                Secondary else TextMuted
                        )
                    }

                    // Test Result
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
    }
}

@Composable
private fun ExpandableTokenItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    token: String,
    onTokenChange: (String) -> Unit,
    onTestConnection: () -> Unit,
    testResult: TestResult?,
    isTesting: Boolean,
    tokenPlaceholder: String,
    initiallyExpanded: Boolean = false,
    guide: ApiKeyGuideService? = null
) {
    var isExpanded by rememberSaveable { mutableStateOf(initiallyExpanded) }
    val requester = rememberSetupRequester(initiallyExpanded)
    var showToken by remember { mutableStateOf(false) }
    var showGuide by rememberSaveable { mutableStateOf(false) }

    if (showGuide && guide != null) {
        ApiKeyGuideSheet(service = guide, onDismiss = { showGuide = false })
    }

    val rotationAngle by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = tween(200),
        label = "rotation"
    )

    val connectionStatus = when {
        testResult?.success == true -> ConnectionStatus.CONNECTED
        testResult?.success == false -> ConnectionStatus.FAILED
        token.isNotBlank() -> ConnectionStatus.UNTESTED
        else -> ConnectionStatus.NOT_CONFIGURED
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(requester)
            .animateContentSize(animationSpec = tween(200))
    ) {
        // Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { isExpanded = !isExpanded }
                .padding(Spacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(Radius.sm))
                    .background(CardBackground),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Secondary,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(Spacing.sm))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = AppTypography.Headline,
                    color = TextPrimary
                )
                Text(
                    text = subtitle,
                    style = AppTypography.Caption,
                    color = TextSecondary
                )
            }

            ConnectionStatusIndicator(status = connectionStatus)

            Spacer(modifier = Modifier.width(Spacing.xs))

            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = if (isExpanded) "Collapse" else "Expand",
                tint = TextMuted,
                modifier = Modifier
                    .size(24.dp)
                    .rotate(rotationAngle)
            )
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = Spacing.md,
                        end = Spacing.md,
                        bottom = Spacing.md
                    ),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                SettingsTextField(
                    value = token,
                    onValueChange = onTokenChange,
                    label = "API Token",
                    placeholder = tokenPlaceholder,
                    isPassword = !showToken,
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (guide != null) {
                                ApiKeyHelpIconButton(service = guide, onClick = { showGuide = true })
                            }
                            IconButton(onClick = { showToken = !showToken }) {
                                Icon(
                                    imageVector = if (showToken) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showToken) "Hide" else "Show",
                                    tint = TextMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(Radius.sm))
                            .clickable(
                                enabled = token.isNotBlank() && !isTesting,
                                onClick = onTestConnection
                            )
                            .padding(vertical = Spacing.xs, horizontal = Spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                    ) {
                        if (isTesting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = Secondary
                            )
                        }
                        Text(
                            text = if (isTesting) "Testing..." else "Test Connection",
                            style = AppTypography.Subheadline,
                            color = if (token.isNotBlank() && !isTesting) Secondary else TextMuted
                        )
                    }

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
    }
}

@Composable
private fun DataActionItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    isDestructive: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(Spacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(Radius.sm))
                .background(if (isDestructive) Error.copy(alpha = 0.15f) else CardBackground),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isDestructive) Error else Secondary,
                modifier = Modifier.size(22.dp)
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

        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = TextMuted,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun ToggleSettingItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEnabledChange(!enabled) }
            .padding(Spacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(Radius.sm))
                .background(CardBackground),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Secondary,
                modifier = Modifier.size(22.dp)
            )
        }

        Spacer(modifier = Modifier.width(Spacing.sm))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = AppTypography.Headline,
                color = TextPrimary
            )
            Text(
                text = subtitle,
                style = AppTypography.Caption,
                color = TextSecondary
            )
        }

        Switch(
            checked = enabled,
            onCheckedChange = onEnabledChange
        )
    }
}

@Composable
internal fun SettingsTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false,
    trailingIcon: @Composable (() -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = {
            Text(
                text = label,
                style = AppTypography.Caption,
                color = TextMuted
            )
        },
        placeholder = {
            Text(
                text = placeholder,
                style = AppTypography.Subheadline,
                color = TextMuted
            )
        },
        singleLine = true,
        modifier = modifier.fillMaxWidth(),
        textStyle = AppTypography.Subheadline.copy(color = TextPrimary),
        shape = RoundedCornerShape(Radius.sm),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = CardBackground,
            unfocusedContainerColor = CardBackground,
            focusedBorderColor = Primary,
            unfocusedBorderColor = CardBackground,
            cursorColor = Secondary
        ),
        visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
        trailingIcon = trailingIcon,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType)
    )
}

private enum class ConnectionStatus {
    CONNECTED,
    FAILED,
    UNTESTED,
    NOT_CONFIGURED
}

@Composable
private fun ConnectionStatusIndicator(status: ConnectionStatus) {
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
                .size(8.dp)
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

private fun hasNotificationPermission(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return true
    }
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS
    ) == PackageManager.PERMISSION_GRANTED
}

@Composable
private fun TroubleshootingExpandableItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onViewLogs: () -> Unit,
    onRestoreBackup: () -> Unit
) {
    var isExpanded by rememberSaveable { mutableStateOf(false) }

    val rotationAngle by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = tween(200),
        label = "rotation"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = tween(200))
    ) {
        // Header Row (always visible)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { isExpanded = !isExpanded }
                .padding(Spacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Service Icon
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(Radius.sm))
                    .background(CardBackground),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Secondary,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(Spacing.sm))

            // Title and subtitle
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = AppTypography.Headline,
                    color = TextPrimary
                )
                Text(
                    text = subtitle,
                    style = AppTypography.Caption,
                    color = TextSecondary
                )
            }

            // Expand/Collapse arrow
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = if (isExpanded) "Collapse" else "Expand",
                tint = TextMuted,
                modifier = Modifier
                    .size(24.dp)
                    .rotate(rotationAngle)
            )
        }

        // Expandable content
        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = Spacing.md,
                        end = Spacing.md,
                        bottom = Spacing.md
                    ),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                // View Logs Button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Radius.sm))
                        .background(CardBackground)
                        .clickable(onClick = onViewLogs)
                        .padding(Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
                ) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = null,
                        tint = Secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "View Logs",
                        style = AppTypography.Subheadline,
                        color = TextPrimary
                    )
                }

                // Restore Backup Button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Radius.sm))
                        .background(CardBackground)
                        .clickable(onClick = onRestoreBackup)
                        .padding(Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
                ) {
                    Icon(
                        imageVector = Icons.Default.Restore,
                        contentDescription = null,
                        tint = Secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Restore Backup",
                        style = AppTypography.Subheadline,
                        color = TextPrimary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LogsBottomSheet(
    title: String,
    logs: List<LogRecord>,
    isLoading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    AdaptiveModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.md)
                .padding(bottom = Spacing.xl)
        ) {
            Text(
                text = title,
                style = AppTypography.Title2,
                color = TextPrimary,
                modifier = Modifier.padding(bottom = Spacing.md)
            )

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Primary)
                    }
                }
                error != null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.CenterVertically)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = Error,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = error,
                            style = AppTypography.Body,
                            color = TextSecondary
                        )
                        TextButton(onClick = onRetry) {
                            Text("Retry", color = Secondary)
                        }
                    }
                }
                logs.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No logs found",
                            style = AppTypography.Body,
                            color = TextMuted
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.height(400.dp),
                        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
                    ) {
                        itemsIndexed(
                            items = logs,
                            key = { index, log -> "${log.id}-${log.time}-$index" },
                            contentType = { _, _ -> "log_item" }
                        ) { _, log ->
                            LogItem(log = log)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LogItem(log: LogRecord) {
    val levelColor = when (log.level.lowercase()) {
        "error", "fatal" -> Error
        "warn", "warning" -> Warning
        "info" -> Primary
        else -> TextMuted
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.sm))
            .background(Surface)
            .padding(Spacing.sm)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = log.level.uppercase(),
                style = AppTypography.Caption,
                color = levelColor
            )
            Text(
                text = log.time.take(19).replace("T", " "),
                style = AppTypography.Caption,
                color = TextMuted
            )
        }
        Spacer(modifier = Modifier.height(Spacing.xxs))
        Text(
            text = log.message,
            style = AppTypography.Subheadline,
            color = TextPrimary
        )
        if (!log.exception.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(Spacing.xxs))
            Text(
                text = log.exception,
                style = AppTypography.Caption,
                color = Error,
                maxLines = 3
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BackupsBottomSheet(
    title: String,
    backups: List<ServiceBackup>,
    isLoading: Boolean,
    isRestoring: Boolean,
    error: String?,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    onRestoreBackup: (Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    AdaptiveModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.md)
                .padding(bottom = Spacing.xl)
        ) {
            Text(
                text = title,
                style = AppTypography.Title2,
                color = TextPrimary,
                modifier = Modifier.padding(bottom = Spacing.md)
            )

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Primary)
                    }
                }
                error != null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.CenterVertically)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = Error,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = error,
                            style = AppTypography.Body,
                            color = TextSecondary
                        )
                        TextButton(onClick = onRetry) {
                            Text("Retry", color = Secondary)
                        }
                    }
                }
                backups.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No backups found",
                            style = AppTypography.Body,
                            color = TextMuted
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.height(400.dp),
                        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
                    ) {
                        itemsIndexed(
                            items = backups,
                            key = { index, backup -> "${backup.id}-${backup.name}-$index" },
                            contentType = { _, _ -> "backup_item" }
                        ) { _, backup ->
                            BackupItem(
                                backup = backup,
                                isRestoring = isRestoring,
                                onRestore = { onRestoreBackup(backup.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BackupItem(
    backup: ServiceBackup,
    isRestoring: Boolean,
    onRestore: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.sm))
            .background(Surface)
            .padding(Spacing.sm),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = backup.name,
                style = AppTypography.Subheadline,
                color = TextPrimary
            )
            Text(
                text = backup.time.take(19).replace("T", " "),
                style = AppTypography.Caption,
                color = TextMuted
            )
            Text(
                text = backup.type,
                style = AppTypography.Caption,
                color = TextSecondary
            )
        }

        Button(
            onClick = onRestore,
            enabled = !isRestoring,
            colors = ButtonDefaults.buttonColors(
                containerColor = Primary,
                contentColor = TextPrimary,
                disabledContainerColor = Primary.copy(alpha = 0.5f)
            ),
            shape = RoundedCornerShape(Radius.sm)
        ) {
            if (isRestoring) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = TextPrimary
                )
            } else {
                Text(
                    text = "Restore",
                    style = AppTypography.Caption
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WearSetupBottomSheet(onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    AdaptiveModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.md)
                .padding(bottom = Spacing.xl)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = "Watch App Setup",
                style = AppTypography.Title2,
                color = TextPrimary,
                modifier = Modifier.padding(bottom = Spacing.md)
            )

            Text(
                text = "Follow these steps to install Dragon Media Manager on your Wear OS watch.",
                style = AppTypography.Body,
                color = TextSecondary,
                modifier = Modifier.padding(bottom = Spacing.md)
            )

            WearSetupStep(
                number = "1",
                title = "Enable Developer Options",
                description = "On your watch, go to Settings > System > About and tap Build number 7 times."
            )

            WearSetupStep(
                number = "2",
                title = "Enable ADB Debugging",
                description = "Go to Settings > Developer options and turn on ADB debugging. Then enable Debug over Wi-Fi and note the IP address shown (e.g. 10.123.45.100:5555)."
            )

            WearSetupStep(
                number = "3",
                title = "Install ADB on Your PC",
                description = "Download Android Platform Tools from developer.android.com and extract them. Open a terminal or command prompt in the extracted folder."
            )

            WearSetupStep(
                number = "4",
                title = "Connect to Your Watch",
                description = "Run the following command, replacing the IP with your watch's address:\n\nadb connect 10.123.45.100:5555\n\nAccept the pairing prompt on your watch."
            )

            WearSetupStep(
                number = "5",
                title = "Install the APK",
                description = "Place the wear APK file in the same folder as ADB, then run:\n\nadb install mediamanager-wear.apk"
            )

            WearSetupStep(
                number = "6",
                title = "Sync Settings",
                description = "Open Dragon Media Manager on your phone, configure your Radarr and/or Sonarr server settings, and tap Save. Your settings will sync to the watch automatically."
            )

            Spacer(modifier = Modifier.height(Spacing.md))

            Text(
                text = "Once installed, open Dragon Media Manager on your watch to search and add movies or TV shows directly from your wrist.",
                style = AppTypography.Body,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(Spacing.lg))
        }
    }
}

@Composable
private fun WearSetupStep(
    number: String,
    title: String,
    description: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = Spacing.md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(Primary),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = number,
                style = AppTypography.Subheadline,
                color = TextPrimary
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = AppTypography.Headline,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(Spacing.xxs))
            Text(
                text = description,
                style = AppTypography.Subheadline,
                color = TextSecondary
            )
        }
    }
}

@Composable
internal fun SettingsSaveFeedback(uiState: SettingsUiState, viewModel: SettingsViewModel) {
    val toast = LocalToastState.current
    LaunchedEffect(uiState.saveResult) {
        uiState.saveResult?.let {
            toast.show(it.message, if (it.success) ToastStyle.Success else ToastStyle.Error)
            viewModel.clearSaveResult()
        }
    }

    if (uiState.showReloadPrompt) {
        AdaptiveAlertDialog(
            onDismissRequest = viewModel::dismissReloadPrompt,
            title = { Text("Services changed") },
            text = { Text("A saved server changed while you were editing. Reloading discards unsaved service edits and loads the current settings.") },
            confirmButton = { TextButton(onClick = viewModel::reloadSavedServices) { Text("Reload saved settings") } },
            dismissButton = { TextButton(onClick = viewModel::dismissReloadPrompt) { Text("Keep editing") } }
        )
    }
}
