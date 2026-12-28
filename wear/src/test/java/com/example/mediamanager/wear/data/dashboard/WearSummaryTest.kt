package com.example.mediamanager.wear.data.dashboard

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WearSummaryTest {
    private val today = LocalDate.of(2026, 12, 25)

    @Test fun unavailableDataNeverLooksLikeAnEmptyLibraryOrQueue() {
        assertTrue(WearDashboardMapper.statusLines(WearDashboardSnapshot(), today).isEmpty())
        val snapshot = WearDashboardSnapshot(
            generatedAtMillis = 1,
            services = listOf(
                WearServiceSummary("radarr", "Radarr", WearServiceState.WARNING, "private error"),
                WearServiceSummary("sonarr", "Sonarr", WearServiceState.NOT_CONFIGURED, "")
            ),
            upcomingError = "private error"
        )
        assertEquals(listOf("Radarr unavailable", "Calendar data incomplete"),
            WearDashboardMapper.statusLines(snapshot, today))
    }

    @Test fun firstFutureReleaseAndCurrentCountsAreReported() {
        val next = WearUpcomingItem("next", "Space Patrol", today, WearUpcomingKind.EPISODE, "")
        val snapshot = WearDashboardSnapshot(
            generatedAtMillis = 1, movieCount = 1, showCount = 5, subtitleMissingCount = 1,
            downloads = WearDownloadsSummary(isConfigured = true, activeCount = 1, queuedCount = 3),
            upcoming = listOf(next.copy(title = "Yesterday", date = today.minusDays(1)), next)
        )
        assertEquals(listOf("1 movie and 5 shows", "1 active, 3 queued", "1 missing subtitle",
            "Today · Space Patrol"), WearDashboardMapper.statusLines(snapshot, today))
        val paused = snapshot.copy(downloads = snapshot.downloads.copy(isPaused = true))
        assertTrue("Downloads paused" in WearDashboardMapper.statusLines(paused, today))
    }
}
