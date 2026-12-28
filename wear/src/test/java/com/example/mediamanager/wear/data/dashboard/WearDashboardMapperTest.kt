package com.example.mediamanager.wear.data.dashboard

import com.example.mediamanager.wear.data.dto.WearRadarrCalendarDto
import com.example.mediamanager.wear.data.dto.WearSabQueueDto
import com.example.mediamanager.wear.data.dto.WearSabSlotDto
import com.example.mediamanager.wear.data.dto.WearSeriesRefDto
import com.example.mediamanager.wear.data.dto.WearSonarrCalendarDto
import com.example.mediamanager.wear.data.repository.WearSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

class WearDashboardMapperTest {

    private val utc: ZoneId = ZoneOffset.UTC
    private val today: LocalDate = LocalDate.of(2026, 10, 10)

    // region Downloads

    @Test
    fun `queue maps counts speed and progress`() {
        val queue = WearSabQueueDto(
            status = "Downloading",
            paused = false,
            kbpersec = "1000",
            noofSlotsTotal = 3,
            timeleft = "0:10:00",
            slots = listOf(
                slot("a", "Movie.mkv", "Downloading", "62", "0:12:30"),
                slot("b", "Show.S01E01", "Queued", "0", "0:00:00")
            )
        )

        val summary = WearDashboardMapper.downloadsFromQueue(queue)

        assertTrue(summary.isConfigured)
        assertFalse(summary.isPaused)
        assertEquals(1, summary.activeCount)
        assertEquals(2, summary.queuedCount)
        assertEquals(1_024_000L, summary.speedBytesPerSecond)
        assertEquals("1 active", summary.statusText)
        assertEquals(62, summary.items[0].progressPercent)
        assertEquals("12m", summary.items[0].timeLeft)
        assertEquals("--", summary.items[1].timeLeft)
    }

    @Test
    fun `paused queue reports paused and zero speed`() {
        val summary = WearDashboardMapper.downloadsFromQueue(
            WearSabQueueDto("Paused", true, "500", 1, null, listOf(slot("a", "x", "Paused", "10", null)))
        )
        assertTrue(summary.isPaused)
        assertEquals(0L, summary.speedBytesPerSecond)
        assertEquals("Paused", summary.statusText)
    }

    @Test
    fun `status text precedence matches iOS`() {
        assertEquals("Not configured", WearDownloadsSummary.NotConfigured.statusText)
        assertEquals("Boom", WearDownloadsSummary(isConfigured = true, isPaused = true, errorMessage = "Boom").statusText)
        assertEquals("3 queued", WearDownloadsSummary(isConfigured = true, queuedCount = 3).statusText)
        assertEquals("Idle", WearDownloadsSummary(isConfigured = true).statusText)
    }

    @Test
    fun `progress fraction is clamped and NaN safe`() {
        assertEquals(1f, item(150.0).progressFraction)
        assertEquals(0f, item(-5.0).progressFraction)
        assertEquals(0f, item(Double.NaN).progressFraction)
        assertEquals(0.5f, item(50.0).progressFraction)
    }

    @Test
    fun `speed parsing and formatting`() {
        assertEquals(0L, WearDashboardMapper.parseKbPerSec(null))
        assertEquals(0L, WearDashboardMapper.parseKbPerSec("abc"))
        assertEquals(0L, WearDashboardMapper.parseKbPerSec("-3"))
        assertEquals(2048L, WearDashboardMapper.parseKbPerSec(" 2 "))
        assertEquals("0 KB/s", WearDashboardMapper.formatBytesPerSecond(0))
        assertEquals("512 B/s", WearDashboardMapper.formatBytesPerSecond(512))
        assertEquals("5 KB/s", WearDashboardMapper.formatBytesPerSecond(5 * 1024L))
        assertEquals("1.0 MB/s", WearDashboardMapper.formatBytesPerSecond(WearDashboardMapper.parseKbPerSec("1024")))
        assertEquals("4.8 MB/s", WearDashboardMapper.formatBytesPerSecond((4.8 * 1024 * 1024).toLong()))
        assertEquals("1.2 GB/s", WearDashboardMapper.formatBytesPerSecond((1.2 * 1024 * 1024 * 1024).toLong()))
    }

    @Test
    fun `time left formatting`() {
        assertEquals("45s", WearDashboardMapper.formatTimeLeft("0:00:45"))
        assertEquals("1h 5m", WearDashboardMapper.formatTimeLeft("1:05:00"))
        assertEquals("1d 2h", WearDashboardMapper.formatTimeLeft("26:00:00"))
        assertEquals("1d 2h", WearDashboardMapper.formatTimeLeft("1:02:30:00"))
        assertEquals("2d 5h", WearDashboardMapper.formatTimeLeft("2:05:10:15"))
        assertEquals("--", WearDashboardMapper.formatTimeLeft("-1:00:00"))
        assertEquals("--", WearDashboardMapper.formatTimeLeft("bogus"))
        assertEquals("--", WearDashboardMapper.formatTimeLeft(null))
    }

    // endregion

    // region Upcoming

    @Test
    fun `upcoming merges calendars filters window and sorts`() {
        val movies = listOf(
            WearRadarrCalendarDto(1, "Dune", inCinemas = "2026-09-01T00:00:00Z",
                digitalRelease = "2026-10-12T00:00:00Z", physicalRelease = "2026-11-30T00:00:00Z", hasFile = false),
            WearRadarrCalendarDto(2, "Too Far", null, "2026-12-01T00:00:00Z", null, false),
            WearRadarrCalendarDto(3, null, null, "2026-10-11T00:00:00Z", null, false)
        )
        val episodes = listOf(
            WearSonarrCalendarDto(10, 5, "Pilot", 2, 4, "2026-10-10T20:00:00Z", false, WearSeriesRefDto("Severance")),
            WearSonarrCalendarDto(11, 5, "Old", 1, 1, "2026-10-01T20:00:00Z", true, WearSeriesRefDto("Severance"))
        )

        val items = WearDashboardMapper.upcomingFromCalendars(movies, episodes, today, utc)

        assertEquals(listOf("Severance", "Dune"), items.map { it.title })
        assertEquals(WearUpcomingKind.EPISODE, items[0].kind)
        assertEquals("S02E04 · Pilot", items[0].detail)
        assertEquals(LocalDate.of(2026, 10, 12), items[1].date)
        assertEquals("Digital Release", items[1].detail)
    }

    @Test
    fun `episode dates convert to local zone`() {
        val episode = WearSonarrCalendarDto(1, 1, "Late", 1, 2, "2026-10-11T02:00:00Z", false, WearSeriesRefDto("Show"))
        val items = WearDashboardMapper.upcomingFromCalendars(
            emptyList(), listOf(episode), today, ZoneId.of("America/Toronto")
        )
        assertEquals(today, items.single().date)
    }

    @Test
    fun `parse date accepts instants offsets and plain dates`() {
        assertEquals(today, WearDashboardMapper.parseDate("2026-10-10T05:00:00Z", utc))
        assertEquals(today, WearDashboardMapper.parseDate("2026-10-10T05:00:00+02:00", utc))
        assertEquals(today, WearDashboardMapper.parseDate("2026-10-10", utc))
        assertEquals(null, WearDashboardMapper.parseDate("", utc))
        assertEquals(null, WearDashboardMapper.parseDate("nope", utc))
    }

    @Test
    fun `relative date buckets`() {
        assertEquals("Released", WearDashboardMapper.relativeDateText(today.minusDays(1), today))
        assertEquals("Today", WearDashboardMapper.relativeDateText(today, today))
        assertEquals("Tomorrow", WearDashboardMapper.relativeDateText(today.plusDays(1), today))
        assertEquals("In 6 days", WearDashboardMapper.relativeDateText(today.plusDays(6), today))
        assertEquals("Oct 17", WearDashboardMapper.relativeDateText(today.plusDays(7), today, Locale.US))
    }

    // endregion

    // region Status

    @Test
    fun `relative sync text`() {
        val now = 10_000_000L
        assertEquals("never", WearDashboardMapper.relativeSyncText(null, now))
        assertEquals("now", WearDashboardMapper.relativeSyncText(now - 30_000, now))
        assertEquals("now", WearDashboardMapper.relativeSyncText(now + 30_000, now))
        assertEquals("5m ago", WearDashboardMapper.relativeSyncText(now - 5 * 60_000, now))
        assertEquals("2h ago", WearDashboardMapper.relativeSyncText(now - 2 * 3_600_000, now))
        assertEquals("1d ago", WearDashboardMapper.relativeSyncText(0L + 1, 1 + 25 * 3_600_000L))
    }

    @Test
    fun `service summaries reflect configuration and errors`() {
        val settings = WearSettings(
            radarrUrl = "http://r", radarrApiKey = "k",
            sonarrUrl = "http://s", sonarrApiKey = "k",
            sabnzbdUrl = "http://sab", sabnzbdApiKey = "k"
        )
        val services = WearDashboardMapper.serviceSummaries(
            settings,
            radarr = Result.success("12 movies"),
            sonarr = Result.failure(IOException("Invalid API key")),
            sabnzbd = null,
            bazarr = null
        ).associateBy { it.id }

        assertEquals(WearServiceState.READY, services.getValue("radarr").state)
        assertEquals("12 movies", services.getValue("radarr").detail)
        assertEquals(WearServiceState.WARNING, services.getValue("sonarr").state)
        assertEquals("Invalid API key", services.getValue("sonarr").detail)
        assertEquals(WearServiceState.READY, services.getValue("sabnzbd").state)
        assertEquals(WearServiceState.NOT_CONFIGURED, services.getValue("bazarr").state)
    }

    @Test
    fun `sabnzbd only settings count as configured`() {
        val settings = WearSettings(sabnzbdUrl = "http://sab", sabnzbdApiKey = "k")
        assertTrue(settings.isSabnzbdConfigured)
        assertTrue(settings.isConfigured)
    }

    @Test
    fun `lookup id marks library membership`() {
        assertTrue(WearDashboardMapper.isInLibrary(42))
        assertFalse(WearDashboardMapper.isInLibrary(0))
        assertFalse(WearDashboardMapper.isInLibrary(null))
    }

    // endregion

    private fun slot(id: String, name: String, status: String, pct: String, left: String?) =
        WearSabSlotDto(nzoId = id, filename = name, status = status, percentage = pct, timeleft = left)

    private fun item(progress: Double) = WearDownloadItem("i", "n", "s", progress, "--")
}
