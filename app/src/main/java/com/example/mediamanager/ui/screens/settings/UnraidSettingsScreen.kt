package com.example.mediamanager.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mediamanager.ui.components.ApiKeyGuideService
import com.example.mediamanager.ui.components.ApiKeyGuideSheet
import com.example.mediamanager.ui.components.ApiKeyHelpIconButton
import com.example.mediamanager.ui.components.UnraidAccessSummary
import com.example.mediamanager.ui.components.adaptive.AdaptiveSupportingPaneLayout
import com.example.mediamanager.ui.components.serverFocus
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.Background
import com.example.mediamanager.ui.theme.Error
import com.example.mediamanager.ui.theme.Primary
import com.example.mediamanager.ui.theme.Radius
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.Success
import com.example.mediamanager.ui.theme.Surface
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.TextSecondary
import com.example.mediamanager.ui.theme.Warning
import com.example.mediamanager.ui.screens.tv.TvEditableField
import com.example.mediamanager.ui.screens.tv.TvEditDialog
import com.example.mediamanager.ui.util.LocalIsTvDevice
import com.example.mediamanager.ui.util.LocalMediaWindowState
import com.example.mediamanager.ui.util.MediaWindowPosture

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnraidSettingsScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val window = LocalMediaWindowState.current
    SettingsSaveFeedback(state, viewModel)
    Scaffold(
        containerColor = Background,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Unraid Settings", style = AppTypography.Headline, color = TextPrimary) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.serverFocus(readOnly = false)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                },
                actions = {
                    if (state.unraidEdited) {
                        TextButton(
                            onClick = { viewModel.saveUnraidConnection(test = false) },
                            enabled = state.canSave && state.unraidUrlValid,
                            modifier = Modifier.serverFocus(readOnly = false)
                        ) { Text("Save", color = if (state.canSave && state.unraidUrlValid) Secondary else TextSecondary) }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Background)
            )
        }
    ) { padding ->
        val content = Modifier.fillMaxSize().padding(padding).imePadding()
        if (window.widthDp >= 840 || window.posture != MediaWindowPosture.FLAT) {
            AdaptiveSupportingPaneLayout(
                modifier = content,
                primaryWeight = 0.5f,
                supportingWeight = 0.5f,
                primaryPane = { pane -> UnraidSettingsList(pane, state, viewModel, connection = true, display = false) },
                supportingPane = { pane -> UnraidSettingsList(pane, state, viewModel, connection = false, display = true) }
            )
        } else {
            UnraidSettingsList(content, state, viewModel, connection = true, display = true)
        }
    }
}

@Composable
private fun UnraidSettingsList(
    modifier: Modifier,
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    connection: Boolean,
    display: Boolean
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md, top = Spacing.xs, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg)
    ) {
        if (connection) {
            item("experimental") {
                Column(
                    Modifier.fillMaxWidth().background(Warning.copy(alpha = 0.1f), RoundedCornerShape(Radius.md))
                        .serverFocus().padding(Spacing.md),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    Requirement(Icons.Default.Warning, Warning, "Experimental Feature", heading = true)
                    Text(
                        "Available controls and diagnostics depend on your Unraid version and API key permissions.",
                        style = AppTypography.Subheadline, color = TextSecondary
                    )
                }
            }
            item("connection") { ConnectionCard(state, viewModel) }
            state.unraidCapabilities?.let { capabilities ->
                item("access") { UnraidAccessSummary(capabilities) }
            }
        }
        if (display) {
            item("display") {
                UnraidDisplaySettings(Modifier.background(Surface, RoundedCornerShape(Radius.md)))
            }
            item("requirements") {
                SettingsCard("Requirements", Modifier.serverFocus()) {
                    Requirement(Icons.Default.CheckCircle, Success, "Unraid 7.2+ with the built-in API, or Unraid Connect for 6.x")
                    Requirement(Icons.Default.Key, Warning, "Viewer access for monitoring. Docker and VM controls require update permissions.")
                    Requirement(Icons.Default.Lan, Secondary, "Connect to the same local network as your server.")
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().background(Surface, RoundedCornerShape(Radius.md)).padding(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        Text(title.uppercase(), style = AppTypography.Caption, color = TextSecondary)
        content()
    }
}

private enum class ConnectionField { URL, KEY }

@Composable
private fun ConnectionCard(state: SettingsUiState, viewModel: SettingsViewModel) {
    var showKey by remember { mutableStateOf(false) }
    var showGuide by remember { mutableStateOf(false) }
    val testing = state.isTesting == TestingService.UNRAID
    val isTv = LocalIsTvDevice.current
    var tvField by remember { mutableStateOf<ConnectionField?>(null) }
    SettingsCard("Connection") {
        if (isTv) {
            TvEditableField("Server URL", state.unraidUrl.ifBlank { "Not configured" }, state.unraidUrl.isNotBlank()) {
                tvField = ConnectionField.URL
            }
        } else SettingsTextField(
            value = state.unraidUrl,
            onValueChange = viewModel::updateUnraidUrl,
            label = "Server URL",
            placeholder = "https://tower.local",
            keyboardType = KeyboardType.Uri
        )
        if (!state.unraidUrlValid) {
            Text("Enter an HTTP or HTTPS server URL without credentials, a query or a fragment.", style = AppTypography.Caption, color = Error)
        } else if (state.unraidUrl.trim().startsWith("http://", ignoreCase = true)) {
            Text("HTTP sends your key unencrypted. Use HTTPS when available.", style = AppTypography.Caption, color = Warning)
        }
        if (isTv) {
            val configured = state.unraidApiKey.isNotBlank()
            TvEditableField("API Key", if (configured) "••••••••" else "Not configured", configured) {
                tvField = ConnectionField.KEY
            }
        } else SettingsTextField(
            value = state.unraidApiKey,
            onValueChange = viewModel::updateUnraidApiKey,
            label = "API Key",
            placeholder = "Enter your API key",
            keyboardType = KeyboardType.Password,
            isPassword = !showKey,
            trailingIcon = {
                Row {
                    ApiKeyHelpIconButton(ApiKeyGuideService.UNRAID) { showGuide = true }
                    IconButton(onClick = { showKey = !showKey }, modifier = Modifier.serverFocus(readOnly = false)) {
                        Icon(
                            if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            if (showKey) "Hide API key" else "Show API key",
                            tint = TextSecondary
                        )
                    }
                }
            }
        )
        Button(
            onClick = { viewModel.saveUnraidConnection(test = true) },
            modifier = Modifier.fillMaxWidth().serverFocus(readOnly = false),
            enabled = state.canTestUnraid,
            colors = ButtonDefaults.buttonColors(containerColor = Primary)
        ) {
            if (testing) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Secondary)
            Text(if (testing) "Testing…" else "Test & Save", modifier = Modifier.padding(horizontal = Spacing.xs))
        }
        state.unraidTestResult?.let { result ->
            Text(result.message, style = AppTypography.Subheadline, color = if (result.success) Success else Error)
        }
        if (isTv) {
            TextButton(onClick = { showGuide = true }, modifier = Modifier.serverFocus(readOnly = false)) {
                Text("How to create an API key", color = Secondary)
            }
        }
    }
    tvField?.let { field ->
        val key = field == ConnectionField.KEY
        TvEditDialog(
            title = if (key) "Unraid API Key" else "Unraid URL",
            value = if (key) state.unraidApiKey else state.unraidUrl,
            isPassword = key,
            placeholder = if (key) "Enter your API key" else "https://tower.local",
            onDismiss = { tvField = null },
            onConfirm = { value ->
                if (key) viewModel.updateUnraidApiKey(value) else viewModel.updateUnraidUrl(value)
                tvField = null
            }
        )
    }
    if (showGuide) ApiKeyGuideSheet(ApiKeyGuideService.UNRAID) { showGuide = false }
}

@Composable
private fun Requirement(icon: ImageVector, tint: Color, label: String, heading: Boolean = false) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Text(label, style = if (heading) AppTypography.Headline else AppTypography.Subheadline,
            color = if (heading) tint else TextPrimary)
    }
}
