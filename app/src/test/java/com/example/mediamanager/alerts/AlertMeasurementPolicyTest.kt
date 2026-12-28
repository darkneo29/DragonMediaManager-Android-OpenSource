package com.example.mediamanager.alerts

import com.example.mediamanager.domain.model.AlertRuntimeState
import com.example.mediamanager.domain.model.AlertType
import com.example.mediamanager.domain.model.OperationsPreferences
import com.example.mediamanager.domain.model.OperationsSnapshot
import com.example.mediamanager.domain.operations.OperationsAnalyzer
import org.junit.Assert.*
import org.junit.Test

class AlertMeasurementPolicyTest {
    private val previous = AlertRuntimeState(previousSabQueueCount = 4, previousWantedCount = 8,
        previousSubtitleCount = 12, previousServerOnline = true)

    @Test fun failedOrUnconfiguredQueueDoesNotAnnounceCompletion() {
        assertFalse(OperationsSnapshot(sabQueueCount = 0).downloadsCompletedSince(previous))
    }
    @Test fun confirmedEmptyQueueAfterDownloadsAnnouncesCompletion() {
        assertTrue(OperationsSnapshot(sabQueueCount = 0, sabQueueAvailable = true).downloadsCompletedSince(previous))
    }
    @Test fun initialEmptyQueueDoesNotAnnounceCompletion() {
        assertFalse(OperationsSnapshot(sabQueueAvailable = true).downloadsCompletedSince(AlertRuntimeState()))
    }
    @Test fun failedMeasurementsDoNotResetNotificationBaselines() {
        assertEquals(previous, previous.withSuccessfulMeasurements(OperationsSnapshot()))
    }
    @Test fun onlySuccessfulMeasurementsAdvanceBaselines() {
        val current = previous.withSuccessfulMeasurements(OperationsSnapshot(
            sabQueueCount = 2, sabQueueAvailable = true, subtitleProblemCount = 5, subtitleCountAvailable = true))
        assertEquals(2, current.previousSabQueueCount)
        assertEquals(8, current.previousWantedCount)
        assertEquals(5, current.previousSubtitleCount)
    }

    @Test fun wantedAndSubtitleGrowthEmitSingleDeduplicatedCandidateWithStableFingerprint() {
        val prefs = OperationsPreferences()
        val now = 1_000L
        val wantedCountIssue = OperationsAnalyzer.countIssue(
            AlertType.WANTED_MEDIA, 10, "Missing media needs attention",
            "10 missing movie and episodes.", "Radarr / Sonarr", "downloads", prefs, now
        )!!
        val subtitleCountIssue = OperationsAnalyzer.countIssue(
            AlertType.SUBTITLE_PROBLEM, 15, "Subtitle gaps need attention",
            "15 movie and episode subtitle gaps.", "Bazarr", "downloads", prefs, now
        )!!
        val snapshot = OperationsSnapshot(
            issues = listOf(wantedCountIssue, subtitleCountIssue),
            wantedCountsAvailable = true,
            subtitleCountAvailable = true,
            missingCount = 10,
            subtitleProblemCount = 15
        )

        val candidatesOnGrowth = BackgroundAlertsWorker.buildNotificationCandidates(snapshot, previous, prefs, now)
        val wantedIssues = candidatesOnGrowth.filter { it.type == AlertType.WANTED_MEDIA }
        val subtitleIssues = candidatesOnGrowth.filter { it.type == AlertType.SUBTITLE_PROBLEM }

        assertEquals(1, wantedIssues.size)
        assertEquals("count-wanted_media", wantedIssues.single().id)
        assertEquals("More missing media", wantedIssues.single().title)
        assertEquals(1, subtitleIssues.size)
        assertEquals("count-subtitle_problem", subtitleIssues.single().id)
        assertEquals("More subtitle gaps", subtitleIssues.single().title)

        // Next poll with same counts produces identical fingerprints -> no second notification
        val steadyRuntime = previous.withSuccessfulMeasurements(snapshot)
        val candidatesSteady = BackgroundAlertsWorker.buildNotificationCandidates(snapshot, steadyRuntime, prefs, now + 60_000L)
        assertEquals(
            BackgroundAlertsWorker.notificationFingerprint(wantedIssues.single()),
            BackgroundAlertsWorker.notificationFingerprint(candidatesSteady.single { it.id == "count-wanted_media" })
        )
        assertEquals(
            BackgroundAlertsWorker.notificationFingerprint(subtitleIssues.single()),
            BackgroundAlertsWorker.notificationFingerprint(candidatesSteady.single { it.id == "count-subtitle_problem" })
        )
    }
}
