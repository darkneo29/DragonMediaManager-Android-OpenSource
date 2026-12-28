package com.example.mediamanager.data.repository

import com.example.mediamanager.data.local.datastore.OperationsDataStore
import com.example.mediamanager.domain.actions.AutomationAuditRepository
import com.example.mediamanager.domain.model.AlertRule
import com.example.mediamanager.domain.model.AlertType
import com.example.mediamanager.domain.model.OperationAction
import com.example.mediamanager.domain.model.OperationActionType
import com.example.mediamanager.domain.model.OperationSeverity
import com.example.mediamanager.domain.model.OperationsHistoryEntry
import com.example.mediamanager.domain.model.OperationsHistoryKind
import com.example.mediamanager.domain.model.OperationsIssue
import com.example.mediamanager.domain.model.OperationsPreferences
import com.example.mediamanager.domain.model.OperationsSnapshot
import com.example.mediamanager.domain.operations.OperationsAnalyzer
import com.example.mediamanager.util.Resource
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OperationsRepository @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val radarrRepository: RadarrRepository,
    private val sonarrRepository: SonarrRepository,
    private val sabnzbdRepository: SabnzbdRepository,
    private val bazarrRepository: BazarrRepository,
    private val unraidRepository: UnraidRepository,
    private val automationAuditRepository: AutomationAuditRepository,
    private val dataStore: OperationsDataStore
) {
    val preferences: Flow<OperationsPreferences> = dataStore.preferences
    val history: Flow<List<OperationsHistoryEntry>> = dataStore.history
    val automationEntries = automationAuditRepository.entries

    suspend fun refresh(): OperationsSnapshot = coroutineScope {
        val settings = settingsRepository.getCurrentSettings()
        val preferences = dataStore.getPreferences()
        val runtime = dataStore.getRuntimeState()
        val now = System.currentTimeMillis()

        val radarrQueue = settings.isRadarrConfigured.takeIf { it }?.let { async { radarrRepository.getQueueItems() } }
        val radarrMissing = settings.isRadarrConfigured.takeIf { it }?.let { async { radarrRepository.getWantedMissing() } }
        val radarrCutoff = settings.isRadarrConfigured.takeIf { it }?.let { async { radarrRepository.getWantedCutoff() } }
        val radarrHealth = settings.isRadarrConfigured.takeIf { it }?.let { async { radarrRepository.getHealthWarnings() } }
        val radarrUpdate = settings.isRadarrConfigured.takeIf { it }?.let { async { radarrRepository.getUpdateStatus() } }

        val sonarrQueue = settings.isSonarrConfigured.takeIf { it }?.let { async { sonarrRepository.getQueueItems() } }
        val sonarrMissing = settings.isSonarrConfigured.takeIf { it }?.let { async { sonarrRepository.getWantedMissing() } }
        val sonarrCutoff = settings.isSonarrConfigured.takeIf { it }?.let { async { sonarrRepository.getWantedCutoff() } }
        val sonarrHealth = settings.isSonarrConfigured.takeIf { it }?.let { async { sonarrRepository.getHealthWarnings() } }
        val sonarrUpdate = settings.isSonarrConfigured.takeIf { it }?.let { async { sonarrRepository.getUpdateStatus() } }

        val sabQueue = settings.isSabnzbdConfigured.takeIf { it }?.let { async { sabnzbdRepository.getQueue() } }
        val sabHistory = settings.isSabnzbdConfigured.takeIf { it }?.let { async { sabnzbdRepository.getHistory(25) } }
        val bazarrCounts = settings.isBazarrConfigured.takeIf { it }?.let { async { bazarrRepository.getWantedCounts() } }
        val unraidStatus = settings.isUnraidConfigured.takeIf { it }?.let { async { unraidRepository.getFullServerStatus() } }

        val radarrQueueResult = radarrQueue?.await()
        val radarrMissingResult = radarrMissing?.await()
        val radarrCutoffResult = radarrCutoff?.await()
        val radarrHealthResult = radarrHealth?.await()
        val radarrUpdateResult = radarrUpdate?.await()
        val sonarrQueueResult = sonarrQueue?.await()
        val sonarrMissingResult = sonarrMissing?.await()
        val sonarrCutoffResult = sonarrCutoff?.await()
        val sonarrHealthResult = sonarrHealth?.await()
        val sonarrUpdateResult = sonarrUpdate?.await()
        val sabQueueResult = sabQueue?.await()
        val sabHistoryResult = sabHistory?.await()
        val bazarrCountsResult = bazarrCounts?.await()
        val unraidStatusResult = unraidStatus?.await()

        val issues = mutableListOf<OperationsIssue>()
        var queueProgress = runtime.queueProgress

        radarrQueueResult?.data?.let { items ->
            val analysis = OperationsAnalyzer.analyzeArrQueue(
                "Radarr",
                items,
                preferences,
                runtime.copy(queueProgress = queueProgress),
                now
            )
            issues += analysis.issues
            queueProgress = analysis.progress
        }
        sonarrQueueResult?.data?.let { items ->
            val analysis = OperationsAnalyzer.analyzeArrQueue(
                "Sonarr",
                items,
                preferences,
                runtime.copy(queueProgress = queueProgress),
                now
            )
            issues += analysis.issues
            queueProgress = analysis.progress
        }
        sabQueueResult?.data?.let { queue ->
            val analysis = OperationsAnalyzer.analyzeSabQueue(
                queue.downloads,
                sabHistoryResult?.data.orEmpty(),
                preferences,
                runtime.copy(queueProgress = queueProgress),
                now
            )
            issues += analysis.issues
            queueProgress = analysis.progress
        }

        issues += OperationsAnalyzer.analyzeHealth(
            "Radarr",
            radarrHealthResult?.data.orEmpty(),
            preferences,
            now
        )
        issues += OperationsAnalyzer.analyzeHealth(
            "Sonarr",
            sonarrHealthResult?.data.orEmpty(),
            preferences,
            now
        )
        radarrUpdateResult?.data?.let { OperationsAnalyzer.analyzeUpdate(it, preferences, now)?.let(issues::add) }
        sonarrUpdateResult?.data?.let { OperationsAnalyzer.analyzeUpdate(it, preferences, now)?.let(issues::add) }

        val missingCount = radarrMissingResult?.data.orEmpty().size + sonarrMissingResult?.data.orEmpty().size
        val cutoffCount = radarrCutoffResult?.data.orEmpty().size + sonarrCutoffResult?.data.orEmpty().size
        val subtitleCount = bazarrCountsResult?.data?.let { it.movies + it.episodes } ?: 0

        OperationsAnalyzer.countIssue(
            AlertType.WANTED_MEDIA,
            missingCount,
            "Missing media needs attention",
            "$missingCount missing movie and episode${if (missingCount == 1) "" else "s"}.",
            "Radarr / Sonarr",
            "downloads",
            preferences,
            now
        )?.let(issues::add)
        OperationsAnalyzer.countIssue(
            AlertType.CUTOFF_UNMET,
            cutoffCount,
            "Quality cutoff is unmet",
            "$cutoffCount item${if (cutoffCount == 1) "" else "s"} below the configured quality cutoff.",
            "Radarr / Sonarr",
            "downloads",
            preferences,
            now
        )?.let(issues::add)
        OperationsAnalyzer.countIssue(
            AlertType.SUBTITLE_PROBLEM,
            subtitleCount,
            "Subtitle gaps need attention",
            "$subtitleCount movie and episode subtitle gap${if (subtitleCount == 1) "" else "s"}.",
            "Bazarr",
            "downloads",
            preferences,
            now
        )?.let(issues::add)

        unraidStatusResult?.data?.let { issues += OperationsAnalyzer.analyzeServer(it, preferences, now) }
        issues += OperationsAnalyzer.automationFailures(automationAuditRepository.entries.value, preferences, now)

        configuredServiceError("Radarr", radarrHealthResult, preferences, now)?.let(issues::add)
        configuredServiceError("Sonarr", sonarrHealthResult, preferences, now)?.let(issues::add)
        configuredServiceError("SABnzbd", sabQueueResult, preferences, now)?.let(issues::add)
        configuredServiceError("Bazarr", bazarrCountsResult, preferences, now)?.let(issues::add)
        configuredServiceError("Unraid", unraidStatusResult, preferences, now)?.let(issues::add)

        val sortedIssues = issues.distinctBy { it.id }.sortedWith(
            compareBy<OperationsIssue> { severityRank(it.severity) }
                .thenByDescending { it.detectedAtMillis }
        )
        val serverOnline = when {
            !settings.isUnraidConfigured -> null
            unraidStatusResult is Resource.Success ->
                unraidStatusResult.data?.systemInfo?.isOnline ?: false
            else -> false
        }
        val snapshot = OperationsSnapshot(
            issues = sortedIssues,
            sabQueueCount = sabQueueResult?.data?.downloads?.size ?: 0,
            sabQueueAvailable = sabQueueResult is Resource.Success && sabQueueResult.data != null,
            wantedCountsAvailable = (settings.isRadarrConfigured || settings.isSonarrConfigured) &&
                (!settings.isRadarrConfigured || radarrMissingResult is Resource.Success) &&
                (!settings.isSonarrConfigured || sonarrMissingResult is Resource.Success),
            subtitleCountAvailable = bazarrCountsResult is Resource.Success && bazarrCountsResult.data != null,
            missingCount = missingCount,
            cutoffUnmetCount = cutoffCount,
            subtitleProblemCount = subtitleCount,
            serverOnline = serverOnline,
            lastUpdatedMillis = now
        )

        dataStore.recordRefresh(queueProgress, sortedIssues)
        snapshot
    }

    suspend fun updateRule(rule: AlertRule) = dataStore.updateRule(rule)

    suspend fun updateQuietHours(enabled: Boolean, start: Int, end: Int, allowCritical: Boolean) {
        dataStore.updateQuietHours(enabled, start, end, allowCritical)
    }

    suspend fun clearHistory() {
        dataStore.clearHistory()
        automationAuditRepository.clear()
    }

    suspend fun execute(action: OperationAction): Resource<Unit> {
        if (action.type == OperationActionType.OPEN_DETAIL) return Resource.Success(Unit)
        val result: Resource<*> = when (action.type) {
            OperationActionType.RETRY -> retryService(action.service)
            OperationActionType.SEARCH -> searchMedia(action)
            OperationActionType.BLOCKLIST -> blocklistAndSearch(action)
            OperationActionType.RESTART -> action.containerId?.let { unraidRepository.restartContainer(it) }
                ?: Resource.Error<Boolean>("Container ID is missing")
            OperationActionType.OPEN_DETAIL -> Resource.Success(Unit)
        }
        val success = result is Resource.Success
        val message = if (success) {
            "${action.label} completed successfully."
        } else {
            result.message ?: "${action.label} failed."
        }
        dataStore.recordHistory(
            OperationsHistoryEntry(
                id = UUID.randomUUID().toString(),
                timestampMillis = System.currentTimeMillis(),
                kind = OperationsHistoryKind.ACTION,
                severity = if (success) OperationSeverity.INFO else OperationSeverity.WARNING,
                title = action.label,
                message = message,
                service = action.service.ifBlank { "Operations" },
                success = success
            )
        )
        return if (success) Resource.Success(Unit) else Resource.Error(message)
    }

    suspend fun getPreferences(): OperationsPreferences = dataStore.getPreferences()
    suspend fun getRuntimeState() = dataStore.getRuntimeState()
    suspend fun updateRuntimeState(transform: (com.example.mediamanager.domain.model.AlertRuntimeState) -> com.example.mediamanager.domain.model.AlertRuntimeState) =
        dataStore.updateRuntimeState(transform)
    suspend fun recordHistory(entry: OperationsHistoryEntry) = dataStore.recordHistory(entry)

    suspend fun recordNotificationsAndUpdateRuntime(
        entries: List<OperationsHistoryEntry>,
        transform: (com.example.mediamanager.domain.model.AlertRuntimeState) -> com.example.mediamanager.domain.model.AlertRuntimeState
    ) = dataStore.recordNotificationsAndUpdateRuntime(entries, transform)

    private suspend fun retryService(service: String): Resource<Unit> = coroutineScope {
        val results = when {
            service.equals("Radarr", true) -> {
                val indexers = async { radarrRepository.testAllIndexers() }
                val clients = async { radarrRepository.testAllDownloadClients() }
                listOf(indexers.await(), clients.await())
            }
            service.equals("Sonarr", true) -> {
                val indexers = async { sonarrRepository.testAllIndexers() }
                val clients = async { sonarrRepository.testAllDownloadClients() }
                listOf(indexers.await(), clients.await())
            }
            else -> return@coroutineScope Resource.Error("Retry is not available for $service")
        }
        results.firstOrNull { it is Resource.Error }?.let { Resource.Error(it.message ?: "Retest failed") }
            ?: Resource.Success(Unit)
    }

    private suspend fun searchMedia(action: OperationAction): Resource<*> {
        val id = action.mediaId ?: return Resource.Error<Unit>("Media ID is missing")
        return if (action.service.equals("Radarr", true)) {
            radarrRepository.searchMovie(id)
        } else {
            sonarrRepository.searchEpisodeCommand(listOf(id))
        }
    }

    private suspend fun blocklistAndSearch(action: OperationAction): Resource<*> {
        val queueId = action.queueId ?: return Resource.Error<Unit>("Queue ID is missing")
        val removed = if (action.service.equals("Radarr", true)) {
            radarrRepository.removeQueueItem(queueId, blocklist = true)
        } else {
            sonarrRepository.removeQueueItem(queueId, blocklist = true)
        }
        if (removed is Resource.Error || action.mediaId == null) return removed
        return searchMedia(action)
    }

    private fun configuredServiceError(
        service: String,
        result: Resource<*>?,
        preferences: OperationsPreferences,
        now: Long
    ): OperationsIssue? {
        val error = result as? Resource.Error<*> ?: return null
        return OperationsIssue(
            id = "service-unavailable-${service.lowercase()}",
            type = AlertType.SERVICE_UNAVAILABLE,
            severity = preferences.rule(AlertType.SERVICE_UNAVAILABLE).severity,
            title = "$service is unavailable",
            message = error.message ?: "The service did not respond.",
            service = service,
            detectedAtMillis = now,
            actions = listOf(
                OperationAction(OperationActionType.OPEN_DETAIL, "Open settings", route = "settings")
            )
        )
    }

    private fun severityRank(severity: OperationSeverity): Int = when (severity) {
        OperationSeverity.CRITICAL -> 0
        OperationSeverity.WARNING -> 1
        OperationSeverity.INFO -> 2
    }
}
