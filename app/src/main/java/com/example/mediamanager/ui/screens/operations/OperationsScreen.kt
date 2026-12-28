package com.example.mediamanager.ui.screens.operations

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mediamanager.domain.actions.AutomationAuditEntry
import com.example.mediamanager.domain.model.AlertChannel
import com.example.mediamanager.domain.model.AlertRule
import com.example.mediamanager.domain.model.AlertType
import com.example.mediamanager.domain.model.OperationActionType
import com.example.mediamanager.domain.model.OperationSeverity
import com.example.mediamanager.domain.model.OperationsHistoryEntry
import com.example.mediamanager.domain.model.OperationsIssue
import com.example.mediamanager.domain.model.OperationsPreferences
import com.example.mediamanager.ui.components.adaptive.AdaptiveContent
import com.example.mediamanager.ui.components.adaptive.AdaptiveSupportingPaneLayout
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.Background
import com.example.mediamanager.ui.theme.CardBackground
import com.example.mediamanager.ui.theme.Error
import com.example.mediamanager.ui.theme.Primary
import com.example.mediamanager.ui.theme.Radius
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.Success
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.TextSecondary
import com.example.mediamanager.ui.theme.Warning
import com.example.mediamanager.ui.util.LocalMediaWindowState
import com.example.mediamanager.ui.util.MediaWindowPosture
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

private val operationsTimeFormatters = ConcurrentHashMap<Locale, DateTimeFormatter>()

private enum class OperationsTab(val label: String, val icon: ImageVector) {
    INBOX("Inbox", Icons.Default.Inbox),
    ACTIVITY("Activity", Icons.Default.History),
    ALERTS("Alert settings", Icons.Default.Tune)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OperationsScreen(
    onBackClick: () -> Unit = {},
    onNavigate: (String) -> Unit = {},
    showBackButton: Boolean = true,
    viewModel: OperationsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableStateOf(OperationsTab.INBOX) }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var pendingEnableAlerts by rememberSaveable { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.updateAlertsEnabled(granted && pendingEnableAlerts)
        pendingEnableAlerts = false
    }

    LaunchedEffect(uiState.message) {
        uiState.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        containerColor = Background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Operations Center", style = AppTypography.Title2, color = TextPrimary)
                        Text("Health and activity inbox", style = AppTypography.Caption, color = TextMuted)
                    }
                },
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(onClick = onBackClick) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                        }
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::refresh, enabled = !uiState.isLoading) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = TextPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Background)
            )
        }
    ) { padding ->
        OperationsAdaptiveBody(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            summaryAndTabs = {
                OperationsSummary(uiState)
                OperationsTabs(selectedTab = selectedTab, onSelected = { selectedTab = it })
            },
            content = { paneModifier ->
                when (selectedTab) {
                    OperationsTab.INBOX -> InboxContent(
                        uiState = uiState,
                        onAction = { issue, action ->
                            if (action.type == OperationActionType.OPEN_DETAIL) {
                                action.route?.let(onNavigate)
                            } else {
                                viewModel.execute(issue.id, action)
                            }
                        },
                        modifier = paneModifier
                    )
                    OperationsTab.ACTIVITY -> ActivityContent(
                        history = uiState.history,
                        automation = uiState.automationEntries,
                        onClearHistory = viewModel::clearHistory,
                        modifier = paneModifier
                    )
                    OperationsTab.ALERTS -> AlertSettingsContent(
                        alertsEnabled = uiState.alertsEnabled,
                        preferences = uiState.preferences,
                        onAlertsEnabledChange = { enabled ->
                            if (
                                enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                                PackageManager.PERMISSION_GRANTED
                            ) {
                                pendingEnableAlerts = true
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                viewModel.updateAlertsEnabled(enabled)
                            }
                        },
                        onRuleChange = viewModel::updateRule,
                        onQuietHoursChange = viewModel::updateQuietHours,
                        modifier = paneModifier
                    )
                }
            }
        )
    }
}

@Composable
private fun OperationsAdaptiveBody(
    modifier: Modifier,
    summaryAndTabs: @Composable () -> Unit,
    content: @Composable (Modifier) -> Unit
) {
    val windowState = LocalMediaWindowState.current
    BoxWithConstraints(modifier = modifier) {
        val useTwoPane = maxWidth >= 720.dp || windowState.posture != MediaWindowPosture.FLAT
        if (useTwoPane) {
            if (windowState.posture == MediaWindowPosture.TABLETOP) {
                AdaptiveSupportingPaneLayout(
                    modifier = Modifier.fillMaxSize(),
                    primaryPane = content,
                    supportingPane = { paneModifier ->
                        Column(paneModifier.verticalScroll(rememberScrollState())) { summaryAndTabs() }
                    },
                    primaryWeight = 0.62f,
                    supportingWeight = 0.38f
                )
            } else {
                AdaptiveSupportingPaneLayout(
                    modifier = Modifier.fillMaxSize(),
                    primaryPane = { paneModifier ->
                        Column(paneModifier.verticalScroll(rememberScrollState())) { summaryAndTabs() }
                    },
                    supportingPane = content,
                    primaryWeight = 0.38f,
                    supportingWeight = 0.62f
                )
            }
        } else {
            AdaptiveContent(modifier = Modifier.fillMaxSize(), maxWidth = 1000.dp) { contentModifier ->
                Column(contentModifier) {
                    summaryAndTabs()
                    content(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun OperationsSummary(uiState: OperationsUiState) {
    val critical = uiState.snapshot.issues.count { it.severity == OperationSeverity.CRITICAL }
    val warning = uiState.snapshot.issues.count { it.severity == OperationSeverity.WARNING }
    val info = uiState.snapshot.issues.count { it.severity == OperationSeverity.INFO }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        SummaryPill("Critical", critical, Error)
        SummaryPill("Warnings", warning, Warning)
        SummaryPill("Info", info, Primary)
        SummaryPill("Missing", uiState.snapshot.missingCount, TextSecondary)
        SummaryPill("Cutoff", uiState.snapshot.cutoffUnmetCount, TextSecondary)
        SummaryPill("Subtitles", uiState.snapshot.subtitleProblemCount, TextSecondary)
    }
}

@Composable
private fun SummaryPill(label: String, value: Int, color: Color) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(Radius.pill))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(color))
        Text("$label $value", style = AppTypography.Caption, color = TextPrimary)
    }
}

@Composable
private fun OperationsTabs(selectedTab: OperationsTab, onSelected: (OperationsTab) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Spacing.md, vertical = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        OperationsTab.entries.forEach { tab ->
            FilterChip(
                selected = selectedTab == tab,
                onClick = { onSelected(tab) },
                label = { Text(tab.label) },
                leadingIcon = { Icon(tab.icon, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
        }
    }
}

@Composable
private fun InboxContent(
    uiState: OperationsUiState,
    onAction: (OperationsIssue, com.example.mediamanager.domain.model.OperationAction) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        if (uiState.isLoading && uiState.snapshot.issues.isEmpty()) {
            item(key = "inbox-loading", contentType = "loading") {
                Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Primary)
                }
            }
        } else if (uiState.snapshot.issues.isEmpty()) {
            item(key = "inbox-healthy", contentType = "healthy_card") {
                AllHealthyCard(lastUpdatedMillis = uiState.snapshot.lastUpdatedMillis)
            }
        } else {
            items(uiState.snapshot.issues, key = OperationsIssue::id, contentType = { "issue_card" }) { issue ->
                IssueCard(
                    issue = issue,
                    actionInProgress = uiState.actionInProgress,
                    onAction = { onAction(issue, it) }
                )
            }
        }
        item(key = "inbox-spacer", contentType = "spacer") { Spacer(Modifier.height(Spacing.xl)) }
    }
}

@Composable
private fun AllHealthyCard(lastUpdatedMillis: Long) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Radius.lg),
        colors = CardDefaults.cardColors(containerColor = Success.copy(alpha = 0.1f))
    ) {
        Column(
            Modifier.fillMaxWidth().padding(Spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Success, modifier = Modifier.size(40.dp))
            Text("All monitored systems look healthy", style = AppTypography.Title2, color = TextPrimary)
            Text(
                if (lastUpdatedMillis > 0) "Checked ${formatTime(lastUpdatedMillis)}" else "Refresh to run a health check.",
                style = AppTypography.Body,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun IssueCard(
    issue: OperationsIssue,
    actionInProgress: String?,
    onAction: (com.example.mediamanager.domain.model.OperationAction) -> Unit
) {
    val color = severityColor(issue.severity)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Radius.md),
        colors = CardDefaults.cardColors(containerColor = CardBackground)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Icon(
                    severityIcon(issue.severity),
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(24.dp)
                )
                Column(Modifier.weight(1f)) {
                    Text(issue.title, style = AppTypography.Headline, color = TextPrimary)
                    Text(
                        "${issue.service} - ${issue.severity.label} - ${formatTime(issue.detectedAtMillis)}",
                        style = AppTypography.Caption,
                        color = color
                    )
                }
            }
            Text(issue.message, style = AppTypography.Body, color = TextSecondary)
            if (issue.actions.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
                ) {
                    issue.actions.forEach { action ->
                        val key = "${issue.id}:${action.type}"
                        Button(
                            onClick = { onAction(action) },
                            enabled = actionInProgress == null,
                            contentPadding = PaddingValues(horizontal = Spacing.sm, vertical = 6.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (action.type == OperationActionType.BLOCKLIST) {
                                    Error.copy(alpha = 0.8f)
                                } else {
                                    Primary.copy(alpha = 0.85f)
                                }
                            )
                        ) {
                            if (actionInProgress == key) {
                                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(action.label, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

private data class ActivityRow(
    val id: String,
    val timestamp: Long,
    val title: String,
    val message: String,
    val service: String,
    val success: Boolean?,
    val severity: OperationSeverity
)

@Composable
private fun ActivityContent(
    history: List<OperationsHistoryEntry>,
    automation: List<AutomationAuditEntry>,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rows = remember(history, automation) {
        val historyRows = history.map {
            ActivityRow(it.id, it.timestampMillis, it.title, it.message, it.service, it.success, it.severity)
        }
        val automationRows = automation.map {
            ActivityRow(
                id = it.id,
                timestamp = it.timestampMillis,
                title = it.actionName,
                message = it.message,
                service = it.source.name.lowercase().replaceFirstChar(Char::uppercase),
                success = it.success,
                severity = if (it.success) OperationSeverity.INFO else OperationSeverity.WARNING
            )
        }
        (historyRows + automationRows).sortedByDescending(ActivityRow::timestamp)
    }
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        item(key = "activity-header", contentType = "activity_header") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Recent activity", style = AppTypography.Title2, color = TextPrimary)
                    Text("Alerts, resolutions, notifications, and automation actions", style = AppTypography.Caption, color = TextMuted)
                }
                TextButton(onClick = onClearHistory, enabled = history.isNotEmpty()) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Clear")
                }
            }
        }
        if (rows.isEmpty()) {
            item(key = "activity-empty", contentType = "empty_card") {
                Card(colors = CardDefaults.cardColors(containerColor = CardBackground)) {
                    Text(
                        "No activity has been recorded yet.",
                        modifier = Modifier.fillMaxWidth().padding(Spacing.lg),
                        style = AppTypography.Body,
                        color = TextSecondary
                    )
                }
            }
        } else {
            items(rows, key = ActivityRow::id, contentType = { "activity_row" }) { row -> ActivityRowCard(row) }
        }
        item(key = "activity-spacer", contentType = "spacer") { Spacer(Modifier.height(Spacing.xl)) }
    }
}

@Composable
private fun ActivityRowCard(row: ActivityRow) {
    val color = when (row.success) {
        true -> Success
        false -> Error
        null -> severityColor(row.severity)
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Radius.sm),
        colors = CardDefaults.cardColors(containerColor = CardBackground)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.Top
        ) {
            Box(Modifier.size(9.dp).clip(CircleShape).background(color))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(row.title, style = AppTypography.Headline, color = TextPrimary)
                Text(row.message, style = AppTypography.Body, color = TextSecondary, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Text("${row.service} - ${formatTime(row.timestamp)}", style = AppTypography.Caption, color = TextMuted)
            }
        }
    }
}

@Composable
private fun AlertSettingsContent(
    alertsEnabled: Boolean,
    preferences: OperationsPreferences,
    onAlertsEnabledChange: (Boolean) -> Unit,
    onRuleChange: (AlertRule) -> Unit,
    onQuietHoursChange: (Boolean, Int, Int, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        item(key = "alerts-toggle", contentType = "alerts_toggle") {
            SettingsCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = Primary)
                    Spacer(Modifier.width(Spacing.sm))
                    Column(Modifier.weight(1f)) {
                        Text("Background alerts", style = AppTypography.Headline, color = TextPrimary)
                        Text(
                            "Run health checks every 30 minutes and deliver enabled alert types.",
                            style = AppTypography.Caption,
                            color = TextSecondary
                        )
                    }
                    Switch(checked = alertsEnabled, onCheckedChange = onAlertsEnabledChange)
                }
            }
        }
        item(key = "alerts-quiet-hours", contentType = "quiet_hours") {
            QuietHoursCard(preferences = preferences, onChange = onQuietHoursChange)
        }
        item(key = "alerts-types-header", contentType = "section_header") {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Alert types", style = AppTypography.Title2, color = TextPrimary)
                Text(
                    "Each type has its own severity, threshold, and Android notification channel.",
                    style = AppTypography.Caption,
                    color = TextMuted
                )
            }
        }
        items(AlertType.entries, key = AlertType::name, contentType = { "alert_rule" }) { type ->
            AlertRuleCard(rule = preferences.rule(type), onChange = onRuleChange)
        }
        item(key = "alerts-spacer", contentType = "spacer") { Spacer(Modifier.height(Spacing.xl)) }
    }
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Radius.md),
        colors = CardDefaults.cardColors(containerColor = CardBackground)
    ) {
        Column(Modifier.fillMaxWidth().padding(Spacing.md), content = content)
    }
}

@Composable
private fun QuietHoursCard(
    preferences: OperationsPreferences,
    onChange: (Boolean, Int, Int, Boolean) -> Unit
) {
    var startText by rememberSaveable(preferences.quietHoursStart) { mutableStateOf(preferences.quietHoursStart.toString()) }
    var endText by rememberSaveable(preferences.quietHoursEnd) { mutableStateOf(preferences.quietHoursEnd.toString()) }
    SettingsCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Quiet hours", style = AppTypography.Headline, color = TextPrimary)
                Text("Suppress non-critical notifications during this window.", style = AppTypography.Caption, color = TextSecondary)
            }
            Switch(
                checked = preferences.quietHoursEnabled,
                onCheckedChange = {
                    onChange(it, preferences.quietHoursStart, preferences.quietHoursEnd, preferences.allowCriticalDuringQuietHours)
                }
            )
        }
        if (preferences.quietHoursEnabled) {
            Spacer(Modifier.height(Spacing.sm))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                OutlinedTextField(
                    value = startText,
                    onValueChange = { value ->
                        if (value.length <= 2 && value.all(Char::isDigit)) {
                            startText = value
                            value.toIntOrNull()?.takeIf { it in 0..23 }?.let {
                                onChange(true, it, preferences.quietHoursEnd, preferences.allowCriticalDuringQuietHours)
                            }
                        }
                    },
                    label = { Text("Starts (0-23)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = endText,
                    onValueChange = { value ->
                        if (value.length <= 2 && value.all(Char::isDigit)) {
                            endText = value
                            value.toIntOrNull()?.takeIf { it in 0..23 }?.let {
                                onChange(true, preferences.quietHoursStart, it, preferences.allowCriticalDuringQuietHours)
                            }
                        }
                    },
                    label = { Text("Ends (0-23)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Allow critical alerts", style = AppTypography.Body, color = TextSecondary, modifier = Modifier.weight(1f))
                Switch(
                    checked = preferences.allowCriticalDuringQuietHours,
                    onCheckedChange = {
                        onChange(true, preferences.quietHoursStart, preferences.quietHoursEnd, it)
                    }
                )
            }
        }
    }
}

@Composable
private fun AlertRuleCard(rule: AlertRule, onChange: (AlertRule) -> Unit) {
    var thresholdText by rememberSaveable(rule.type, rule.threshold) { mutableStateOf(rule.threshold.toString()) }
    SettingsCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(rule.type.label, style = AppTypography.Headline, color = TextPrimary)
                Text(rule.type.description, style = AppTypography.Caption, color = TextSecondary)
            }
            Switch(checked = rule.enabled, onCheckedChange = { onChange(rule.copy(enabled = it)) })
        }
        Spacer(Modifier.height(Spacing.sm))
        HorizontalDivider(color = TextMuted.copy(alpha = 0.18f))
        Spacer(Modifier.height(Spacing.sm))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AssistChip(
                onClick = {
                    val values = OperationSeverity.entries
                    onChange(rule.copy(severity = values[(rule.severity.ordinal + 1) % values.size]))
                },
                label = { Text("Severity: ${rule.severity.label}") },
                leadingIcon = { Icon(severityIcon(rule.severity), contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            AssistChip(
                onClick = {
                    val values = AlertChannel.entries
                    onChange(rule.copy(channel = values[(rule.channel.ordinal + 1) % values.size]))
                },
                label = { Text("Channel: ${rule.channel.label}") },
                leadingIcon = { Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
        }
        rule.type.thresholdLabel?.let { label ->
            Spacer(Modifier.height(Spacing.sm))
            OutlinedTextField(
                value = thresholdText,
                onValueChange = { value ->
                    if (value.length <= 4 && value.all(Char::isDigit)) {
                        thresholdText = value
                        value.toIntOrNull()?.takeIf { it > 0 }?.let { onChange(rule.copy(threshold = it)) }
                    }
                },
                label = { Text(label) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun severityColor(severity: OperationSeverity): Color = when (severity) {
    OperationSeverity.INFO -> Primary
    OperationSeverity.WARNING -> Warning
    OperationSeverity.CRITICAL -> Error
}

private fun severityIcon(severity: OperationSeverity): ImageVector = when (severity) {
    OperationSeverity.INFO -> Icons.Default.Info
    OperationSeverity.WARNING -> Icons.Default.Warning
    OperationSeverity.CRITICAL -> Icons.Default.Error
}

private fun formatTime(timestampMillis: Long): String {
    if (timestampMillis <= 0) return "Not checked"
    val locale = Locale.getDefault()
    val formatter = operationsTimeFormatters.computeIfAbsent(locale) { loc ->
        DateTimeFormatter.ofPattern("MMM d, h:mm a", loc)
    }
    return formatter.format(Instant.ofEpochMilli(timestampMillis).atZone(ZoneId.systemDefault()))
}
