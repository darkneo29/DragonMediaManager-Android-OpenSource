package com.example.mediamanager.ui.screens.settings

import com.example.mediamanager.data.local.datastore.ApiSettings
import com.example.mediamanager.data.remote.api.UnraidGraphQLClient
import com.example.mediamanager.domain.model.UnraidCapabilities
import com.example.mediamanager.domain.model.LogRecord
import com.example.mediamanager.domain.model.ServiceBackup

data class SettingsUiState(
    val sonarrUrl: String = "",
    val sonarrApiKey: String = "",
    val radarrUrl: String = "",
    val radarrApiKey: String = "",
    val bazarrUrl: String = "",
    val bazarrApiKey: String = "",
    val sabnzbdUrl: String = "",
    val sabnzbdApiKey: String = "",
    val tmdbToken: String = "",
    val unraidUrl: String = "",
    val unraidApiKey: String = "",
    val alertsEnabled: Boolean = false,
    val isSaving: Boolean = false,
    val loaded: Boolean = false,
    val showReloadPrompt: Boolean = false,
    val saveResult: TestResult? = null,
    val sonarrTestResult: TestResult? = null,
    val radarrTestResult: TestResult? = null,
    val bazarrTestResult: TestResult? = null,
    val sabnzbdTestResult: TestResult? = null,
    val tmdbTestResult: TestResult? = null,
    val unraidTestResult: TestResult? = null,
    val unraidCapabilities: UnraidCapabilities? = null,
    val unraidEdited: Boolean = false,
    val isTesting: TestingService? = null,
    val backupRestoreMessage: BackupRestoreMessage? = null,
    val showRestorePassphrasePrompt: Boolean = false,
    val restorePassphraseError: String? = null,
    val isRestoringSettings: Boolean = false,
    // Troubleshooting state
    val showSonarrLogsSheet: Boolean = false,
    val showRadarrLogsSheet: Boolean = false,
    val showSonarrBackupsSheet: Boolean = false,
    val showRadarrBackupsSheet: Boolean = false,
    val sonarrLogs: List<LogRecord> = emptyList(),
    val radarrLogs: List<LogRecord> = emptyList(),
    val sonarrBackups: List<ServiceBackup> = emptyList(),
    val radarrBackups: List<ServiceBackup> = emptyList(),
    val isLoadingSonarrLogs: Boolean = false,
    val isLoadingRadarrLogs: Boolean = false,
    val isLoadingSonarrBackups: Boolean = false,
    val isLoadingRadarrBackups: Boolean = false,
    val isRestoringBackup: Boolean = false,
    val troubleshootingError: String? = null
) {
    val normalizedUnraidUrl: String get() = unraidUrl.trim().trimEnd('/')
    val unraidUrlValid: Boolean get() = unraidUrl.isBlank() ||
        runCatching { UnraidGraphQLClient.graphQLUrl(unraidUrl) }.isSuccess
    val canTestUnraid: Boolean get() = canSave && unraidUrlValid && unraidUrl.isNotBlank() && unraidApiKey.isNotBlank()
    val canSave: Boolean get() = loaded && !isSaving && !isRestoringSettings && isTesting == null
}

data class TestResult(
    val success: Boolean,
    val message: String
)

data class BackupRestoreMessage(
    val success: Boolean,
    val message: String
)

enum class TestingService {
    SONARR, RADARR, BAZARR, SABNZBD, TMDB, UNRAID
}

/** A switch in Manage Servers should not overwrite fields being edited for another service. */
internal fun SettingsUiState.withLatestInstances(before: ApiSettings, after: ApiSettings): SettingsUiState? {
    val radarrChanged = before.activeRadarrInstanceId != after.activeRadarrInstanceId ||
        before.radarrUrl != after.radarrUrl || before.radarrApiKey != after.radarrApiKey
    val sonarrChanged = before.activeSonarrInstanceId != after.activeSonarrInstanceId ||
        before.sonarrUrl != after.sonarrUrl || before.sonarrApiKey != after.sonarrApiKey
    if (radarrChanged && (radarrUrl != before.radarrUrl || radarrApiKey != before.radarrApiKey)) return null
    if (sonarrChanged && (sonarrUrl != before.sonarrUrl || sonarrApiKey != before.sonarrApiKey)) return null
    val unraidChanged = before.unraidUrl != after.unraidUrl || before.unraidApiKey != after.unraidApiKey
    if (unraidChanged && unraidEdited) return null
    var merged = this
    if (radarrChanged) merged = merged.copy(
        radarrUrl = after.radarrUrl, radarrApiKey = after.radarrApiKey, radarrTestResult = null
    )
    if (sonarrChanged) merged = merged.copy(
        sonarrUrl = after.sonarrUrl, sonarrApiKey = after.sonarrApiKey, sonarrTestResult = null
    )
    if (unraidChanged) merged = merged.copy(
        unraidUrl = after.unraidUrl,
        unraidApiKey = after.unraidApiKey,
        unraidTestResult = null,
        unraidCapabilities = null
    )
    return merged
}
