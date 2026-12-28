package com.example.mediamanager.data.local.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.mediamanager.di.DataStoreModule
import com.example.mediamanager.domain.model.AlertRule
import com.example.mediamanager.domain.model.AlertRuntimeState
import com.example.mediamanager.domain.model.AlertType
import com.example.mediamanager.domain.model.OperationSeverity
import com.example.mediamanager.domain.model.OperationsHistoryEntry
import com.example.mediamanager.domain.model.OperationsHistoryKind
import com.example.mediamanager.domain.model.OperationsIssue
import com.example.mediamanager.domain.model.OperationsPreferences
import com.example.mediamanager.domain.model.QueueProgressState
import com.google.gson.Gson
import com.google.gson.JsonSyntaxException
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

@Singleton
class OperationsDataStore @Inject constructor(
    @param:Named(DataStoreModule.OPERATIONS_DATASTORE) private val dataStore: DataStore<Preferences>,
    private val gson: Gson
) {
    private object Keys {
        val PREFERENCES = stringPreferencesKey("operations_alert_preferences")
        val HISTORY = stringPreferencesKey("operations_history")
        val RUNTIME = stringPreferencesKey("operations_alert_runtime")
    }

    val preferences: Flow<OperationsPreferences> = dataStore.data
        .map { values -> values[Keys.PREFERENCES] }
        .distinctUntilChanged()
        .map(::parsePreferences)
        .distinctUntilChanged()

    val history: Flow<List<OperationsHistoryEntry>> = dataStore.data
        .map { values -> values[Keys.HISTORY] }
        .distinctUntilChanged()
        .map(::parseHistory)
        .distinctUntilChanged()

    suspend fun getPreferences(): OperationsPreferences = preferences.first()

    suspend fun updateRule(rule: AlertRule) {
        dataStore.edit { values ->
            val current = parsePreferences(values[Keys.PREFERENCES])
            values[Keys.PREFERENCES] = gson.toJson(
                current.copy(rules = current.rules + (rule.type to rule))
            )
        }
    }

    suspend fun updateQuietHours(
        enabled: Boolean,
        startHour: Int,
        endHour: Int,
        allowCritical: Boolean
    ) {
        dataStore.edit { values ->
            val current = parsePreferences(values[Keys.PREFERENCES])
            values[Keys.PREFERENCES] = gson.toJson(
                current.copy(
                    quietHoursEnabled = enabled,
                    quietHoursStart = startHour.coerceIn(0, 23),
                    quietHoursEnd = endHour.coerceIn(0, 23),
                    allowCriticalDuringQuietHours = allowCritical
                )
            )
        }
    }

    suspend fun getRuntimeState(): AlertRuntimeState {
        val values = dataStore.data.first()
        return parseRuntime(values[Keys.RUNTIME])
    }

    suspend fun updateRuntimeState(transform: (AlertRuntimeState) -> AlertRuntimeState) {
        dataStore.edit { values ->
            val current = parseRuntime(values[Keys.RUNTIME])
            values[Keys.RUNTIME] = gson.toJson(transform(current))
        }
    }

    suspend fun synchronizeIssues(issues: List<OperationsIssue>) {
        dataStore.edit { values ->
            val currentRuntime = parseRuntime(values[Keys.RUNTIME])
            applySynchronizeIssues(values, currentRuntime, issues)
        }
    }

    /** Batches queue-progress update and issue synchronization into a single DataStore write. */
    suspend fun recordRefresh(
        queueProgress: Map<String, QueueProgressState>,
        issues: List<OperationsIssue>
    ) {
        dataStore.edit { values ->
            val currentRuntime = parseRuntime(values[Keys.RUNTIME]).copy(queueProgress = queueProgress)
            applySynchronizeIssues(values, currentRuntime, issues)
        }
    }

    /** Batches notification history entries and runtime state update into a single DataStore write. */
    suspend fun recordNotificationsAndUpdateRuntime(
        entries: List<OperationsHistoryEntry>,
        transform: (AlertRuntimeState) -> AlertRuntimeState
    ) {
        dataStore.edit { values ->
            if (entries.isNotEmpty()) {
                val updated = entries + parseHistory(values[Keys.HISTORY])
                values[Keys.HISTORY] = gson.toJson(updated.take(MAX_HISTORY_ENTRIES))
            }
            val current = parseRuntime(values[Keys.RUNTIME])
            values[Keys.RUNTIME] = gson.toJson(transform(current))
        }
    }

    private fun applySynchronizeIssues(
        values: androidx.datastore.preferences.core.MutablePreferences,
        currentRuntime: AlertRuntimeState,
        issues: List<OperationsIssue>
    ) {
        val history = parseHistory(values[Keys.HISTORY]).toMutableList()
        val currentIds = issues.mapTo(linkedSetOf()) { it.id }
        val added = issues.filterNot { it.id in currentRuntime.activeIssueIds }
        val resolvedIds = currentRuntime.activeIssueIds - currentIds

        added.forEach { issue ->
            history.add(
                0,
                OperationsHistoryEntry(
                    id = UUID.randomUUID().toString(),
                    timestampMillis = issue.detectedAtMillis,
                    kind = OperationsHistoryKind.DETECTED,
                    severity = issue.severity,
                    title = issue.title,
                    message = issue.message,
                    service = issue.service,
                    issueId = issue.id
                )
            )
        }
        resolvedIds.forEach { issueId ->
            history.add(
                0,
                OperationsHistoryEntry(
                    id = UUID.randomUUID().toString(),
                    timestampMillis = System.currentTimeMillis(),
                    kind = OperationsHistoryKind.RESOLVED,
                    severity = OperationSeverity.INFO,
                    title = currentRuntime.activeIssueTitles[issueId] ?: "Issue resolved",
                    message = "The condition is no longer present.",
                    service = "Operations",
                    issueId = issueId
                )
            )
        }

        if (added.isNotEmpty() || resolvedIds.isNotEmpty()) {
            values[Keys.HISTORY] = gson.toJson(history.take(MAX_HISTORY_ENTRIES))
        }
        values[Keys.RUNTIME] = gson.toJson(
            currentRuntime.copy(
                activeIssueIds = currentIds,
                activeIssueTitles = issues.associate { it.id to it.title },
                lastNotifiedFingerprints = currentRuntime.lastNotifiedFingerprints
                    .filterKeys { it in currentIds }
            )
        )
    }

    suspend fun recordHistory(entry: OperationsHistoryEntry) {
        dataStore.edit { values ->
            val updated = listOf(entry) + parseHistory(values[Keys.HISTORY])
            values[Keys.HISTORY] = gson.toJson(updated.take(MAX_HISTORY_ENTRIES))
        }
    }

    suspend fun clearHistory() {
        dataStore.edit { values -> values.remove(Keys.HISTORY) }
    }

    private fun parsePreferences(json: String?): OperationsPreferences {
        val parsed = parseOrNull<OperationsPreferences>(json, object : TypeToken<OperationsPreferences>() {}.type)
            ?: OperationsPreferences()
        val normalizedRules = OperationsPreferences.defaultRules().toMutableMap()
        // Gson inserts null keys for unknown AlertType enum names in JSON maps.
        @Suppress("UNCHECKED_CAST")
        val rawRules = parsed.rules as? Map<AlertType?, AlertRule?>
        rawRules?.forEach { (type, rule) ->
            if (type != null && rule != null) {
                normalizedRules[type] = rule.copy(type = type, threshold = rule.threshold.coerceAtLeast(1))
            }
        }
        return parsed.copy(
            rules = normalizedRules,
            quietHoursStart = parsed.quietHoursStart.coerceIn(0, 23),
            quietHoursEnd = parsed.quietHoursEnd.coerceIn(0, 23)
        )
    }

    private fun parseHistory(json: String?): List<OperationsHistoryEntry> =
        parseOrNull(json, object : TypeToken<List<OperationsHistoryEntry>>() {}.type) ?: emptyList()

    private fun parseRuntime(json: String?): AlertRuntimeState =
        parseOrNull<AlertRuntimeState>(json, object : TypeToken<AlertRuntimeState>() {}.type)
            ?: AlertRuntimeState()

    private fun <T> parseOrNull(json: String?, type: java.lang.reflect.Type): T? {
        if (json.isNullOrBlank()) return null
        return try {
            gson.fromJson<T>(json, type)
        } catch (_: JsonSyntaxException) {
            null
        } catch (_: IllegalStateException) {
            null
        }
    }

    private companion object {
        const val MAX_HISTORY_ENTRIES = 250
    }
}
