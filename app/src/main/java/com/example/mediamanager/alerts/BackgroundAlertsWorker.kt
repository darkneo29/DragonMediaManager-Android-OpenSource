package com.example.mediamanager.alerts

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.mediamanager.domain.model.AlertRuntimeState
import com.example.mediamanager.domain.model.AlertType
import com.example.mediamanager.domain.model.OperationSeverity
import com.example.mediamanager.domain.model.OperationsHistoryEntry
import com.example.mediamanager.domain.model.OperationsHistoryKind
import com.example.mediamanager.domain.model.OperationsIssue
import com.example.mediamanager.domain.model.OperationsPreferences
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CancellationException
import java.time.LocalTime
import java.util.UUID

class BackgroundAlertsWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val WORK_NAME = "background-alerts-work"
        private const val MAX_RETRY_ATTEMPTS = 3
        private const val COUNT_WANTED_ID = "count-wanted_media"
        private const val COUNT_SUBTITLE_ID = "count-subtitle_problem"

        internal fun notificationFingerprint(issue: OperationsIssue): String = when (issue.id) {
            COUNT_WANTED_ID, COUNT_SUBTITLE_ID -> "${issue.type}:${issue.value}"
            else -> "${issue.type}:${issue.title}:${issue.message}:${issue.value}"
        }

        /**
         * Builds the deduplicated list of notification candidates from a refreshed [snapshot]
         * and prior [runtime] measurements. Growth in wanted media or subtitle gaps enriches
         * the existing count issue (keeping its stable ID) instead of emitting a duplicate alert.
         */
        internal fun buildNotificationCandidates(
            snapshot: com.example.mediamanager.domain.model.OperationsSnapshot,
            runtime: AlertRuntimeState,
            preferences: OperationsPreferences,
            now: Long = System.currentTimeMillis()
        ): List<OperationsIssue> {
            val wantedGrowth = snapshot.missingCount - runtime.previousWantedCount
            val wantedGrowthIssue = if (
                snapshot.wantedCountsAvailable &&
                runtime.previousWantedCount >= 0 &&
                wantedGrowth > 0 &&
                snapshot.missingCount >= preferences.rule(AlertType.WANTED_MEDIA).threshold
            ) {
                transitionIssue(
                    id = COUNT_WANTED_ID,
                    type = AlertType.WANTED_MEDIA,
                    title = "More missing media",
                    message = "$wantedGrowth new missing item${if (wantedGrowth == 1) "" else "s"} detected.",
                    service = "Radarr / Sonarr",
                    preferences = preferences,
                    now = now,
                    value = snapshot.missingCount
                )
            } else {
                null
            }

            val subtitleGrowth = snapshot.subtitleProblemCount - runtime.previousSubtitleCount
            val subtitleGrowthIssue = if (
                snapshot.subtitleCountAvailable &&
                runtime.previousSubtitleCount >= 0 &&
                subtitleGrowth > 0 &&
                snapshot.subtitleProblemCount >= preferences.rule(AlertType.SUBTITLE_PROBLEM).threshold
            ) {
                transitionIssue(
                    id = COUNT_SUBTITLE_ID,
                    type = AlertType.SUBTITLE_PROBLEM,
                    title = "More subtitle gaps",
                    message = "$subtitleGrowth new subtitle gap${if (subtitleGrowth == 1) "" else "s"} detected.",
                    service = "Bazarr",
                    preferences = preferences,
                    now = now,
                    value = snapshot.subtitleProblemCount
                )
            } else {
                null
            }

            val baseIssues = snapshot.issues.map { issue ->
                when (issue.id) {
                    COUNT_WANTED_ID -> wantedGrowthIssue ?: issue
                    COUNT_SUBTITLE_ID -> subtitleGrowthIssue ?: issue
                    else -> issue
                }
            }

            val transitionEvents = buildList {
                if (snapshot.downloadsCompletedSince(runtime)) {
                    add(
                        transitionIssue(
                            id = "event-download-complete-$now",
                            type = AlertType.DOWNLOAD_COMPLETE,
                            title = "Downloads complete",
                            message = "The SABnzbd queue is now empty.",
                            service = "SABnzbd",
                            preferences = preferences,
                            now = now
                        )
                    )
                }

                if (wantedGrowthIssue != null && baseIssues.none { it.id == COUNT_WANTED_ID }) {
                    add(wantedGrowthIssue)
                }

                if (subtitleGrowthIssue != null && baseIssues.none { it.id == COUNT_SUBTITLE_ID }) {
                    add(subtitleGrowthIssue)
                }

                if (runtime.previousServerOnline != null && snapshot.serverOnline != null &&
                    runtime.previousServerOnline != snapshot.serverOnline
                ) {
                    val online = snapshot.serverOnline == true
                    add(
                        transitionIssue(
                            id = "event-server-${if (online) "recovered" else "offline"}-$now",
                            type = AlertType.SERVER_STATE,
                            title = if (online) "Unraid is back online" else "Unraid appears offline",
                            message = if (online) "Server connectivity has recovered." else "The server did not respond.",
                            service = "Unraid",
                            preferences = preferences,
                            now = now
                        )
                    )
                }
            }

            return (baseIssues + transitionEvents).distinctBy { it.id }
        }

        private fun transitionIssue(
            id: String,
            type: AlertType,
            title: String,
            message: String,
            service: String,
            preferences: OperationsPreferences,
            now: Long,
            value: Int? = null
        ) = OperationsIssue(
            id = id,
            type = type,
            severity = preferences.rule(type).severity,
            title = title,
            message = message,
            service = service,
            detectedAtMillis = now,
            value = value
        )
    }

    override suspend fun doWork(): Result {
        return try {
            val entryPoint = EntryPointAccessors.fromApplication(
                applicationContext,
                AlertsWorkerEntryPoint::class.java
            )
            val settings = entryPoint.settingsRepository().getCurrentSettings()
            val notifications = DragonNotifications(applicationContext)
            if (!settings.alertsEnabled || !notifications.canPostNotifications()) return Result.success()

            val operations = entryPoint.operationsRepository()
            val preferences = operations.getPreferences()
            notifications.ensureNotificationChannels()
            val snapshot = operations.refresh()
            val runtime = operations.getRuntimeState()
            val candidates = buildNotificationCandidates(snapshot, runtime, preferences)
            val candidateIds = candidates.map { it.id }.toSet()
            val sentFingerprints = runtime.lastNotifiedFingerprints.filterKeys { it in candidateIds }.toMutableMap()
            val historyEntries = mutableListOf<OperationsHistoryEntry>()

            candidates.forEach { issue ->
                val rule = preferences.rule(issue.type)
                val fingerprint = notificationFingerprint(issue)
                if (
                    rule.enabled &&
                    sentFingerprints[issue.id] != fingerprint &&
                    shouldDeliverDuringQuietHours(issue.severity, preferences)
                ) {
                    if (!notifications.postNotification(issue, rule.channel)) return@forEach
                    sentFingerprints[issue.id] = fingerprint
                    historyEntries += OperationsHistoryEntry(
                        id = UUID.randomUUID().toString(),
                        timestampMillis = System.currentTimeMillis(),
                        kind = OperationsHistoryKind.NOTIFICATION,
                        severity = issue.severity,
                        title = issue.title,
                        message = "Notification sent: ${issue.message}",
                        service = issue.service,
                        issueId = issue.id,
                        success = true
                    )
                }
            }

            operations.recordNotificationsAndUpdateRuntime(historyEntries) { current ->
                current.withSuccessfulMeasurements(snapshot).copy(lastNotifiedFingerprints = sentFingerprints)
            }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (runAttemptCount < MAX_RETRY_ATTEMPTS) Result.retry() else Result.failure()
        }
    }

    private fun shouldDeliverDuringQuietHours(
        severity: OperationSeverity,
        preferences: OperationsPreferences
    ): Boolean {
        if (!preferences.quietHoursEnabled) return true
        val currentHour = LocalTime.now().hour
        val start = preferences.quietHoursStart
        val end = preferences.quietHoursEnd
        val isQuiet = if (start == end) {
            true
        } else if (start < end) {
            currentHour in start until end
        } else {
            currentHour >= start || currentHour < end
        }
        if (!isQuiet) return true
        return severity == OperationSeverity.CRITICAL && preferences.allowCriticalDuringQuietHours
    }
}
