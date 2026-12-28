package com.example.mediamanager.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediamanager.alerts.AlertWorkScheduler
import com.example.mediamanager.data.local.datastore.ApiSettings
import com.example.mediamanager.data.repository.SettingsRepository
import com.example.mediamanager.data.repository.SonarrRepository
import com.example.mediamanager.data.repository.RadarrRepository
import com.example.mediamanager.data.repository.BazarrRepository
import com.example.mediamanager.data.repository.SabnzbdRepository
import com.example.mediamanager.data.repository.TmdbRepository
import com.example.mediamanager.data.repository.UnraidRepository
import com.example.mediamanager.data.backup.BackupError
import com.example.mediamanager.data.backup.BackupException
import com.example.mediamanager.data.backup.ParsedBackup
import com.example.mediamanager.data.backup.SettingsBackupCodec
import com.example.mediamanager.data.backup.applyTo
import com.example.mediamanager.data.backup.toBackupPrefs
import com.example.mediamanager.data.local.datastore.UnraidPreferencesStore
import com.example.mediamanager.widget.WidgetUpdater
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val sonarrRepository: SonarrRepository,
    private val radarrRepository: RadarrRepository,
    private val bazarrRepository: BazarrRepository,
    private val sabnzbdRepository: SabnzbdRepository,
    private val tmdbRepository: TmdbRepository,
    private val unraidRepository: UnraidRepository,
    internal val push: com.example.mediamanager.alerts.DragonPush,
    private val alertWorkScheduler: AlertWorkScheduler,
    private val widgetUpdater: WidgetUpdater,
    private val unraidPreferencesStore: UnraidPreferencesStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private var loadedSettings: ApiSettings? = null
    private var connectionTestJob: Job? = null
    private var troubleshootingJob: Job? = null
    private var pendingExportPassphrase: String? = null

    fun setPendingExportPassphrase(passphrase: String?) {
        pendingExportPassphrase = passphrase
    }

    fun consumePendingExportPassphrase(): String? {
        val value = pendingExportPassphrase
        pendingExportPassphrase = null
        return value
    }

    private fun cancelConnectionTest() {
        connectionTestJob?.cancel()
        _uiState.update { it.copy(isTesting = null) }
    }

    init {
        loadSettings()
    }

    private fun showSavedSettings(settings: ApiSettings) {
        loadedSettings = settings
        _uiState.update { state ->
            state.copy(
                loaded = true,
                sonarrUrl = settings.sonarrUrl,
                sonarrApiKey = settings.sonarrApiKey,
                radarrUrl = settings.radarrUrl,
                radarrApiKey = settings.radarrApiKey,
                bazarrUrl = settings.bazarrUrl,
                bazarrApiKey = settings.bazarrApiKey,
                sabnzbdUrl = settings.sabnzbdUrl,
                sabnzbdApiKey = settings.sabnzbdApiKey,
                tmdbToken = settings.tmdbToken,
                unraidUrl = settings.unraidUrl,
                unraidApiKey = settings.unraidApiKey,
                unraidEdited = false,
                unraidCapabilities = null,
                alertsEnabled = settings.alertsEnabled,
                // Restore persisted connection status
                sonarrTestResult = settings.sonarrConnected?.let {
                    TestResult(success = it, message = if (it) "Connected" else "Failed")
                },
                radarrTestResult = settings.radarrConnected?.let {
                    TestResult(success = it, message = if (it) "Connected" else "Failed")
                },
                bazarrTestResult = settings.bazarrConnected?.let {
                    TestResult(success = it, message = if (it) "Connected" else "Failed")
                },
                sabnzbdTestResult = settings.sabnzbdConnected?.let {
                    TestResult(success = it, message = if (it) "Connected" else "Failed")
                },
                tmdbTestResult = settings.tmdbConnected?.let {
                    TestResult(success = it, message = if (it) "Connected" else "Failed")
                },
                // A historical connection flag is not an active test of this server.
                unraidTestResult = null
            )
        }
    }

    private fun loadSettings() {
        viewModelScope.launch {
            val settings = settingsRepository.settings.first()
            showSavedSettings(settings)
            if (settings.alertsEnabled) {
                alertWorkScheduler.schedule()
            } else {
                alertWorkScheduler.cancel()
            }
            settingsRepository.settings.collect { latest ->
                val previous = loadedSettings ?: return@collect
                val draft = _uiState.value
                if (draft.isSaving || draft.isRestoringSettings || previous.sameServiceConfiguration(latest)) {
                    return@collect
                }
                val merged = draft.withLatestInstances(previous, latest) ?: return@collect
                if (merged === draft) return@collect
                cancelConnectionTest()
                loadedSettings = previous.copy(
                    activeRadarrInstanceId = latest.activeRadarrInstanceId,
                    activeSonarrInstanceId = latest.activeSonarrInstanceId,
                    radarrUrl = latest.radarrUrl, radarrApiKey = latest.radarrApiKey,
                    sonarrUrl = latest.sonarrUrl, sonarrApiKey = latest.sonarrApiKey,
                    unraidUrl = latest.unraidUrl, unraidApiKey = latest.unraidApiKey, unraidConnected = latest.unraidConnected
                )
                _uiState.value = merged.copy(isTesting = null)
            }
        }
    }

    fun dismissReloadPrompt() {
        _uiState.update { it.copy(showReloadPrompt = false) }
    }

    fun reloadSavedServices() {
        cancelConnectionTest()
        _uiState.update { it.copy(loaded = false, showReloadPrompt = false) }
        viewModelScope.launch {
            try {
                showSavedSettings(settingsRepository.getCurrentSettings())
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(loaded = true, saveResult = TestResult(false, "Unable to reload settings.")) }
            }
        }
    }

    fun updateSonarrUrl(url: String) {
        cancelConnectionTest()
        _uiState.update { it.copy(sonarrUrl = url, sonarrTestResult = null) }
    }

    fun updateSonarrApiKey(apiKey: String) {
        cancelConnectionTest()
        _uiState.update { it.copy(sonarrApiKey = apiKey, sonarrTestResult = null) }
    }

    fun updateRadarrUrl(url: String) {
        cancelConnectionTest()
        _uiState.update { it.copy(radarrUrl = url, radarrTestResult = null) }
    }

    fun updateRadarrApiKey(apiKey: String) {
        cancelConnectionTest()
        _uiState.update { it.copy(radarrApiKey = apiKey, radarrTestResult = null) }
    }

    fun updateBazarrUrl(url: String) {
        cancelConnectionTest()
        _uiState.update { it.copy(bazarrUrl = url, bazarrTestResult = null) }
    }

    fun updateBazarrApiKey(apiKey: String) {
        cancelConnectionTest()
        _uiState.update { it.copy(bazarrApiKey = apiKey, bazarrTestResult = null) }
    }

    fun updateSabnzbdUrl(url: String) {
        cancelConnectionTest()
        _uiState.update { it.copy(sabnzbdUrl = url, sabnzbdTestResult = null) }
    }

    fun updateSabnzbdApiKey(apiKey: String) {
        cancelConnectionTest()
        _uiState.update { it.copy(sabnzbdApiKey = apiKey, sabnzbdTestResult = null) }
    }

    fun updateTmdbToken(token: String) {
        cancelConnectionTest()
        _uiState.update { it.copy(tmdbToken = token, tmdbTestResult = null) }
    }

    fun updateUnraidUrl(url: String) = editUnraid(url, _uiState.value.unraidApiKey)

    fun updateUnraidApiKey(apiKey: String) = editUnraid(_uiState.value.unraidUrl, apiKey)

    private fun editUnraid(url: String, key: String) {
        val original = loadedSettings ?: return
        if (_uiState.value.isSaving) return
        cancelConnectionTest()
        _uiState.update {
            it.copy(
                unraidUrl = url,
                unraidApiKey = key,
                unraidEdited = url.trim().trimEnd('/') != original.unraidUrl.trim().trimEnd('/') ||
                    key.trim() != original.unraidApiKey.trim(),
                unraidTestResult = null,
                unraidCapabilities = null
            )
        }
    }

    fun updateAlertsEnabled(enabled: Boolean) {
        _uiState.update { it.copy(alertsEnabled = enabled) }
        viewModelScope.launch {
            settingsRepository.updateAlertsEnabled(enabled)
            if (enabled) {
                alertWorkScheduler.schedule()
            } else {
                alertWorkScheduler.cancel()
            }
        }
    }

    fun testSonarrConnection() {
        cancelConnectionTest()
        connectionTestJob = viewModelScope.launch {
            _uiState.update { it.copy(isTesting = TestingService.SONARR, sonarrTestResult = null) }
            val result = sonarrRepository.testConnection(
                _uiState.value.sonarrUrl,
                _uiState.value.sonarrApiKey
            )
            _uiState.update {
                it.copy(
                    isTesting = null,
                    sonarrTestResult = TestResult(
                        success = result.isSuccess,
                        message = if (result.isSuccess) "Connected successfully" else result.message ?: "Connection failed"
                    )
                )
            }
            val saved = settingsRepository.getCurrentSettings()
            val draft = _uiState.value
            if (saved.sonarrUrl == draft.sonarrUrl && saved.sonarrApiKey == draft.sonarrApiKey) {
                settingsRepository.updateSonarrConnectionStatus(result.isSuccess)
            }
        }
    }

    fun testRadarrConnection() {
        cancelConnectionTest()
        connectionTestJob = viewModelScope.launch {
            _uiState.update { it.copy(isTesting = TestingService.RADARR, radarrTestResult = null) }
            val result = radarrRepository.testConnection(
                _uiState.value.radarrUrl,
                _uiState.value.radarrApiKey
            )
            _uiState.update {
                it.copy(
                    isTesting = null,
                    radarrTestResult = TestResult(
                        success = result.isSuccess,
                        message = if (result.isSuccess) "Connected successfully" else result.message ?: "Connection failed"
                    )
                )
            }
            val saved = settingsRepository.getCurrentSettings()
            val draft = _uiState.value
            if (saved.radarrUrl == draft.radarrUrl && saved.radarrApiKey == draft.radarrApiKey) {
                settingsRepository.updateRadarrConnectionStatus(result.isSuccess)
            }
        }
    }

    fun testSabnzbdConnection() {
        cancelConnectionTest()
        connectionTestJob = viewModelScope.launch {
            _uiState.update { it.copy(isTesting = TestingService.SABNZBD, sabnzbdTestResult = null) }
            val result = sabnzbdRepository.testConnection(
                _uiState.value.sabnzbdUrl,
                _uiState.value.sabnzbdApiKey
            )
            _uiState.update {
                it.copy(
                    isTesting = null,
                    sabnzbdTestResult = TestResult(
                        success = result.isSuccess,
                        message = if (result.isSuccess) "Connected successfully" else result.message ?: "Connection failed"
                    )
                )
            }
            val saved = settingsRepository.getCurrentSettings()
            val draft = _uiState.value
            if (saved.sabnzbdUrl == draft.sabnzbdUrl && saved.sabnzbdApiKey == draft.sabnzbdApiKey) {
                settingsRepository.updateSabnzbdConnectionStatus(result.isSuccess)
            }
        }
    }

    fun testBazarrConnection() {
        cancelConnectionTest()
        connectionTestJob = viewModelScope.launch {
            _uiState.update { it.copy(isTesting = TestingService.BAZARR, bazarrTestResult = null) }
            val result = bazarrRepository.testConnection(
                _uiState.value.bazarrUrl,
                _uiState.value.bazarrApiKey
            )
            _uiState.update {
                it.copy(
                    isTesting = null,
                    bazarrTestResult = TestResult(
                        success = result.isSuccess,
                        message = if (result.isSuccess) "Connected successfully" else result.message ?: "Connection failed"
                    )
                )
            }
            val saved = settingsRepository.getCurrentSettings()
            val draft = _uiState.value
            if (saved.bazarrUrl == draft.bazarrUrl && saved.bazarrApiKey == draft.bazarrApiKey) {
                settingsRepository.updateBazarrConnectionStatus(result.isSuccess)
            }
        }
    }

    fun testTmdbConnection() {
        cancelConnectionTest()
        connectionTestJob = viewModelScope.launch {
            _uiState.update { it.copy(isTesting = TestingService.TMDB, tmdbTestResult = null) }
            val result = tmdbRepository.testConnection(_uiState.value.tmdbToken)
            _uiState.update {
                it.copy(
                    isTesting = null,
                    tmdbTestResult = TestResult(
                        success = result.isSuccess,
                        message = if (result.isSuccess) "Connected successfully" else result.message ?: "Connection failed"
                    )
                )
            }
            val saved = settingsRepository.getCurrentSettings()
            val draft = _uiState.value
            if (saved.tmdbToken == draft.tmdbToken) {
                settingsRepository.updateTmdbConnectionStatus(result.isSuccess)
            }
        }
    }

    fun saveUnraidConnection(test: Boolean) {
        val draft = _uiState.value
        val original = loadedSettings ?: return
        if (!draft.canSave || !draft.unraidUrlValid || (test && !draft.canTestUnraid)) return
        val url = draft.normalizedUnraidUrl
        val key = draft.unraidApiKey.trim()
        connectionTestJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isTesting = if (test) TestingService.UNRAID else null,
                    isSaving = !test,
                    unraidTestResult = null,
                    unraidCapabilities = null
                )
            }
            try {
                val result = if (test) unraidRepository.testConnectionDetailed(url, key) else null
                if (!isActive || draft.unraidUrl != _uiState.value.unraidUrl || draft.unraidApiKey != _uiState.value.unraidApiKey) return@launch
                val info = result?.data
                if (test && (result?.isSuccess != true || info == null)) {
                    _uiState.update { it.copy(unraidTestResult = TestResult(false, result?.message ?: "Connection failed")) }
                    return@launch
                }
                _uiState.update { it.copy(isSaving = true) }
                val connected = if (test) true else null
                if (!settingsRepository.saveUnraidSettings(url, key, connected, original)) {
                    _uiState.update { it.copy(showReloadPrompt = true) }
                    return@launch
                }
                // A successful retest can change access or recover an offline server without
                // changing either credential. Do not reuse a cached denial or outage on return.
                unraidRepository.invalidateCache()
                loadedSettings = original.copy(unraidUrl = url, unraidApiKey = key, unraidConnected = connected)
                _uiState.update {
                    it.copy(
                        unraidUrl = url,
                        unraidApiKey = key,
                        unraidEdited = false,
                        unraidCapabilities = info?.capabilities,
                        unraidTestResult = info?.let { server ->
                            TestResult(true, "Connected to ${server.hostname} · Unraid ${server.version}")
                        },
                        saveResult = TestResult(true, "Unraid settings saved")
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(saveResult = TestResult(false, "Could not save Unraid settings. Try again.")) }
            } finally {
                if (isActive) _uiState.update { it.copy(isSaving = false, isTesting = null) }
            }
        }
    }

    fun saveSettings() {
        if (!_uiState.value.canSave) return
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            try {
                // Never write a stale form into an instance selected elsewhere.
                val currentSettings = settingsRepository.getCurrentSettings()
                val original = loadedSettings ?: return@launch
                if (!original.sameServiceConfiguration(currentSettings)) {
                    _uiState.update { it.copy(showReloadPrompt = true) }
                    return@launch
                }
                val snapshot = _uiState.value
                val updatedSonarrInstances = currentSettings.sonarrInstances.map { instance ->
                    if (instance.id == currentSettings.activeSonarrInstanceId) {
                        instance.copy(url = snapshot.sonarrUrl, apiKey = snapshot.sonarrApiKey)
                    } else instance
                }
                val updatedRadarrInstances = currentSettings.radarrInstances.map { instance ->
                    if (instance.id == currentSettings.activeRadarrInstanceId) {
                        instance.copy(url = snapshot.radarrUrl, apiKey = snapshot.radarrApiKey)
                    } else instance
                }
                val updated = currentSettings.copy(
                    sonarrUrl = snapshot.sonarrUrl,
                    sonarrApiKey = snapshot.sonarrApiKey,
                    radarrUrl = snapshot.radarrUrl,
                    radarrApiKey = snapshot.radarrApiKey,
                    bazarrUrl = snapshot.bazarrUrl,
                    bazarrApiKey = snapshot.bazarrApiKey,
                    sabnzbdUrl = snapshot.sabnzbdUrl,
                    sabnzbdApiKey = snapshot.sabnzbdApiKey,
                    tmdbToken = snapshot.tmdbToken,
                    alertsEnabled = snapshot.alertsEnabled,
                    sonarrConnected = snapshot.sonarrTestResult?.success,
                    radarrConnected = snapshot.radarrTestResult?.success,
                    bazarrConnected = snapshot.bazarrTestResult?.success,
                    sabnzbdConnected = snapshot.sabnzbdTestResult?.success,
                    tmdbConnected = snapshot.tmdbTestResult?.success,
                    sonarrInstances = updatedSonarrInstances,
                    radarrInstances = updatedRadarrInstances
                )
                settingsRepository.updateAllSettings(updated)
                loadedSettings = updated
                _uiState.update { it.copy(saveResult = TestResult(true, "Settings saved")) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(saveResult = TestResult(false, "Unable to save settings. Try again.")) }
                return@launch
            } finally {
                _uiState.update { it.copy(isSaving = false) }
            }
            widgetUpdater.requestRefresh()
        }
    }

    fun clearSaveResult() {
        _uiState.update { it.copy(saveResult = null) }
    }

    fun clearAllSettings() {
        cancelConnectionTest()
        viewModelScope.launch {
            try {
                push.disable(waitForRelay = false)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(saveResult = TestResult(false, "Could not turn off push. Retry in Notifications.")) }
            }
            settingsRepository.clearAllSettings()
            loadedSettings = ApiSettings()
            alertWorkScheduler.cancel()
            _uiState.update {
                SettingsUiState(loaded = true, saveResult = it.saveResult)
            }
        }
    }

    suspend fun getBackupJson(): String {
        return settingsRepository.getCurrentSettings().toJson()
    }

    /** True when the current configuration holds secrets, so export needs a passphrase. */
    suspend fun backupRequiresPassphrase(): Boolean =
        SettingsBackupCodec.hasSecrets(settingsRepository.getCurrentSettings())

    /** Builds an iOS-compatible, passphrase-encrypted `.mediabackup` document. */
    suspend fun exportEncryptedBackup(passphrase: String?): String {
        val settings = settingsRepository.getCurrentSettings()
        val unraidPrefs = unraidPreferencesStore.preferences.first().toBackupPrefs()
        return withContext(Dispatchers.Default) {
            SettingsBackupCodec.export(settings, passphrase, unraidDisplayPrefs = unraidPrefs)
        }
    }

    private var pendingBackup: ParsedBackup? = null

    /** Parses a backup file on a background dispatcher; encrypted backups wait for [submitRestorePassphrase]. */
    fun importBackup(contents: String) {
        if (_uiState.value.isRestoringSettings) return
        cancelConnectionTest()
        viewModelScope.launch {
            val parsed = try {
                withContext(Dispatchers.Default) {
                    SettingsBackupCodec.parse(contents)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: BackupException) {
                setBackupRestoreMessage(BackupRestoreMessage(false, e.message ?: e.error.message))
                return@launch
            } catch (e: RuntimeException) {
                setBackupRestoreMessage(
                    BackupRestoreMessage(false, e.message ?: BackupError.DECODING_FAILED.message)
                )
                return@launch
            }
            if (parsed.needsPassphrase) {
                pendingBackup = parsed
                _uiState.update { it.copy(showRestorePassphrasePrompt = true, restorePassphraseError = null) }
            } else {
                applyParsedBackup(parsed, null)
            }
        }
    }

    fun submitRestorePassphrase(passphrase: String) {
        val parsed = pendingBackup ?: return
        applyParsedBackup(parsed, passphrase)
    }

    fun cancelRestore() {
        pendingBackup = null
        _uiState.update { it.copy(showRestorePassphrasePrompt = false, restorePassphraseError = null, isRestoringSettings = false) }
    }

    private fun applyParsedBackup(parsed: ParsedBackup, passphrase: String?) {
        if (_uiState.value.isRestoringSettings) return
        _uiState.update { it.copy(isRestoringSettings = true, restorePassphraseError = null) }
        viewModelScope.launch {
            try {
                val current = settingsRepository.getCurrentSettings()
                val restored = withContext(Dispatchers.Default) {
                    SettingsBackupCodec.restore(parsed, passphrase, current)
                }
                pendingBackup = null
                _uiState.update { it.copy(showRestorePassphrasePrompt = false, isRestoringSettings = false) }
                restored.unraidDisplayPrefs?.let { prefs ->
                    val local = unraidPreferencesStore.preferences.first()
                    val applied = prefs.applyTo(local)
                    unraidPreferencesStore.setMediaStackFirst(applied.mediaStackFirst)
                    unraidPreferencesStore.setTemperatureUnit(applied.temperatureUnit)
                    unraidPreferencesStore.setStorageWarningPercent(applied.storageWarningPercent)
                }
                applyRestoredSettings(restored.settings)
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isRestoringSettings = false) }
                throw e
            } catch (e: BackupException) {
                if (e.error == BackupError.INVALID_PASSPHRASE || e.error == BackupError.PASSPHRASE_REQUIRED) {
                    _uiState.update { it.copy(isRestoringSettings = false, restorePassphraseError = e.error.message) }
                } else {
                    pendingBackup = null
                    _uiState.update {
                        it.copy(
                            isRestoringSettings = false,
                            showRestorePassphrasePrompt = false,
                            backupRestoreMessage = BackupRestoreMessage(false, e.message ?: e.error.message)
                        )
                    }
                }
            } catch (e: RuntimeException) {
                pendingBackup = null
                _uiState.update {
                    it.copy(
                        isRestoringSettings = false,
                        showRestorePassphrasePrompt = false,
                        backupRestoreMessage = BackupRestoreMessage(false, e.message ?: BackupError.DECODING_FAILED.message)
                    )
                }
            }
        }
    }

    fun restoreFromJson(json: String) = importBackup(json)

    private suspend fun applyRestoredSettings(settings: ApiSettings) {
        cancelConnectionTest()
        settingsRepository.updateAllSettings(settings)
        loadedSettings = settings
        _uiState.update {
            it.copy(
                sonarrUrl = settings.sonarrUrl,
                sonarrApiKey = settings.sonarrApiKey,
                radarrUrl = settings.radarrUrl,
                radarrApiKey = settings.radarrApiKey,
                bazarrUrl = settings.bazarrUrl,
                bazarrApiKey = settings.bazarrApiKey,
                sabnzbdUrl = settings.sabnzbdUrl,
                sabnzbdApiKey = settings.sabnzbdApiKey,
                tmdbToken = settings.tmdbToken,
                unraidUrl = settings.unraidUrl,
                unraidApiKey = settings.unraidApiKey,
                unraidEdited = false,
                unraidCapabilities = null,
                alertsEnabled = settings.alertsEnabled,
                sonarrTestResult = null,
                radarrTestResult = null,
                bazarrTestResult = null,
                sabnzbdTestResult = null,
                tmdbTestResult = null,
                unraidTestResult = null,
                backupRestoreMessage = BackupRestoreMessage(
                    success = true,
                    message = "Settings restored successfully"
                )
            )
        }

        if (settings.alertsEnabled) {
            alertWorkScheduler.schedule()
        } else {
            alertWorkScheduler.cancel()
        }
        widgetUpdater.requestRefresh()
    }

    fun setBackupRestoreMessage(message: BackupRestoreMessage?) {
        _uiState.update { it.copy(backupRestoreMessage = message) }
    }

    fun clearBackupRestoreMessage() {
        _uiState.update { it.copy(backupRestoreMessage = null) }
    }

    // Troubleshooting methods
    fun showSonarrLogs() {
        troubleshootingJob?.cancel()
        troubleshootingJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    showSonarrLogsSheet = true,
                    isLoadingSonarrLogs = true,
                    troubleshootingError = null
                )
            }
            when (val result = sonarrRepository.getLogs(10)) {
                is com.example.mediamanager.util.Resource.Success -> {
                    _uiState.update {
                        it.copy(
                            sonarrLogs = result.data ?: emptyList(),
                            isLoadingSonarrLogs = false,
                            troubleshootingError = null
                        )
                    }
                }
                is com.example.mediamanager.util.Resource.Error -> {
                    _uiState.update {
                        it.copy(
                            troubleshootingError = result.message ?: "Failed to load Sonarr logs",
                            isLoadingSonarrLogs = false
                        )
                    }
                }
                else -> {}
            }
        }
    }

    fun hideSonarrLogs() {
        troubleshootingJob?.cancel()
        _uiState.update {
            it.copy(
                showSonarrLogsSheet = false,
                sonarrLogs = emptyList(),
                isLoadingSonarrLogs = false,
                troubleshootingError = null
            )
        }
    }

    fun showRadarrLogs() {
        troubleshootingJob?.cancel()
        troubleshootingJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    showRadarrLogsSheet = true,
                    isLoadingRadarrLogs = true,
                    troubleshootingError = null
                )
            }
            when (val result = radarrRepository.getLogs(10)) {
                is com.example.mediamanager.util.Resource.Success -> {
                    _uiState.update {
                        it.copy(
                            radarrLogs = result.data ?: emptyList(),
                            isLoadingRadarrLogs = false,
                            troubleshootingError = null
                        )
                    }
                }
                is com.example.mediamanager.util.Resource.Error -> {
                    _uiState.update {
                        it.copy(
                            troubleshootingError = result.message ?: "Failed to load Radarr logs",
                            isLoadingRadarrLogs = false
                        )
                    }
                }
                else -> {}
            }
        }
    }

    fun hideRadarrLogs() {
        troubleshootingJob?.cancel()
        _uiState.update {
            it.copy(
                showRadarrLogsSheet = false,
                radarrLogs = emptyList(),
                isLoadingRadarrLogs = false,
                troubleshootingError = null
            )
        }
    }

    fun showSonarrBackups() {
        troubleshootingJob?.cancel()
        troubleshootingJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    showSonarrBackupsSheet = true,
                    isLoadingSonarrBackups = true,
                    troubleshootingError = null
                )
            }
            when (val result = sonarrRepository.getBackups()) {
                is com.example.mediamanager.util.Resource.Success -> {
                    _uiState.update {
                        it.copy(
                            sonarrBackups = result.data ?: emptyList(),
                            isLoadingSonarrBackups = false,
                            troubleshootingError = null
                        )
                    }
                }
                is com.example.mediamanager.util.Resource.Error -> {
                    _uiState.update {
                        it.copy(
                            troubleshootingError = result.message ?: "Failed to load Sonarr backups",
                            isLoadingSonarrBackups = false
                        )
                    }
                }
                else -> {}
            }
        }
    }

    fun hideSonarrBackups() {
        troubleshootingJob?.cancel()
        _uiState.update {
            it.copy(
                showSonarrBackupsSheet = false,
                sonarrBackups = emptyList(),
                isLoadingSonarrBackups = false,
                troubleshootingError = null
            )
        }
    }

    fun showRadarrBackups() {
        troubleshootingJob?.cancel()
        troubleshootingJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    showRadarrBackupsSheet = true,
                    isLoadingRadarrBackups = true,
                    troubleshootingError = null
                )
            }
            when (val result = radarrRepository.getBackups()) {
                is com.example.mediamanager.util.Resource.Success -> {
                    _uiState.update {
                        it.copy(
                            radarrBackups = result.data ?: emptyList(),
                            isLoadingRadarrBackups = false,
                            troubleshootingError = null
                        )
                    }
                }
                is com.example.mediamanager.util.Resource.Error -> {
                    _uiState.update {
                        it.copy(
                            troubleshootingError = result.message ?: "Failed to load Radarr backups",
                            isLoadingRadarrBackups = false
                        )
                    }
                }
                else -> {}
            }
        }
    }

    fun hideRadarrBackups() {
        troubleshootingJob?.cancel()
        _uiState.update {
            it.copy(
                showRadarrBackupsSheet = false,
                radarrBackups = emptyList(),
                isLoadingRadarrBackups = false,
                troubleshootingError = null
            )
        }
    }

    fun restoreSonarrBackup(backupId: Int) {
        if (_uiState.value.isRestoringBackup) return
        _uiState.update { it.copy(isRestoringBackup = true) }
        viewModelScope.launch {
            try {
                when (val result = sonarrRepository.restoreBackup(backupId)) {
                    is com.example.mediamanager.util.Resource.Success -> {
                        _uiState.update {
                            it.copy(
                                isRestoringBackup = false,
                                showSonarrBackupsSheet = false,
                                backupRestoreMessage = BackupRestoreMessage(true, "Sonarr backup restored successfully")
                            )
                        }
                    }
                    is com.example.mediamanager.util.Resource.Error -> {
                        _uiState.update {
                            it.copy(
                                isRestoringBackup = false,
                                backupRestoreMessage = BackupRestoreMessage(false, result.message ?: "Failed to restore backup")
                            )
                        }
                    }
                    else -> _uiState.update { it.copy(isRestoringBackup = false) }
                }
            } finally {
                if (_uiState.value.isRestoringBackup) {
                    _uiState.update { it.copy(isRestoringBackup = false) }
                }
            }
        }
    }

    fun restoreRadarrBackup(backupId: Int) {
        if (_uiState.value.isRestoringBackup) return
        _uiState.update { it.copy(isRestoringBackup = true) }
        viewModelScope.launch {
            try {
                when (val result = radarrRepository.restoreBackup(backupId)) {
                    is com.example.mediamanager.util.Resource.Success -> {
                        _uiState.update {
                            it.copy(
                                isRestoringBackup = false,
                                showRadarrBackupsSheet = false,
                                backupRestoreMessage = BackupRestoreMessage(true, "Radarr backup restored successfully")
                            )
                        }
                    }
                    is com.example.mediamanager.util.Resource.Error -> {
                        _uiState.update {
                            it.copy(
                                isRestoringBackup = false,
                                backupRestoreMessage = BackupRestoreMessage(false, result.message ?: "Failed to restore backup")
                            )
                        }
                    }
                    else -> _uiState.update { it.copy(isRestoringBackup = false) }
                }
            } finally {
                if (_uiState.value.isRestoringBackup) {
                    _uiState.update { it.copy(isRestoringBackup = false) }
                }
            }
        }
    }

    fun clearTroubleshootingError() {
        _uiState.update { it.copy(troubleshootingError = null) }
    }
}


internal fun ApiSettings.sameServiceConfiguration(other: ApiSettings): Boolean =
    activeSonarrInstanceId == other.activeSonarrInstanceId &&
        activeRadarrInstanceId == other.activeRadarrInstanceId &&
        sonarrUrl == other.sonarrUrl && sonarrApiKey == other.sonarrApiKey &&
        radarrUrl == other.radarrUrl && radarrApiKey == other.radarrApiKey &&
        bazarrUrl == other.bazarrUrl && bazarrApiKey == other.bazarrApiKey &&
        sabnzbdUrl == other.sabnzbdUrl && sabnzbdApiKey == other.sabnzbdApiKey &&
        tmdbToken == other.tmdbToken && unraidUrl == other.unraidUrl && unraidApiKey == other.unraidApiKey
