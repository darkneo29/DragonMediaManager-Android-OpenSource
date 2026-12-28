package com.example.mediamanager.wear.data.dashboard

import com.example.mediamanager.wear.data.dto.WearRadarrCalendarDto
import com.example.mediamanager.wear.data.dto.WearSabQueueDto
import com.example.mediamanager.wear.data.dto.WearSonarrCalendarDto
import com.example.mediamanager.wear.data.repository.WearSettings
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Pure transformations used by the watch dashboard (unit tested). */
object WearDashboardMapper {

    const val UPCOMING_WINDOW_DAYS = 14L
    private const val MAX_UPCOMING_ITEMS = 25
    private const val MAX_QUEUE_ITEMS = 10

    /** Compact facts for the watch. Omit unused services and never turn failed loads into zeros. */
    fun statusLines(snapshot: WearDashboardSnapshot, today: LocalDate): List<String> = buildList {
        if (snapshot.generatedAtMillis == null) return@buildList
        val counts = listOfNotNull(
            snapshot.movieCount?.let { if (it == 1) "1 movie" else "$it movies" },
            snapshot.showCount?.let { if (it == 1) "1 show" else "$it shows" }
        )
        if (counts.isNotEmpty()) add(counts.joinToString(" and "))
        snapshot.services.filter { it.state == WearServiceState.WARNING }.forEach {
            add("${it.name} unavailable")
        }
        val queue = snapshot.downloads
        if (queue.isConfigured && queue.errorMessage == null) {
            add(when {
                queue.isPaused -> "Downloads paused"
                queue.activeCount + queue.queuedCount == 0 -> "Download queue empty"
                else -> "${queue.activeCount} active, ${queue.queuedCount} queued"
            })
        }
        snapshot.subtitleMissingCount?.let {
            add(when (it) {
                0 -> "Subtitles up to date"
                1 -> "1 missing subtitle"
                else -> "$it missing subtitles"
            })
        }
        val next = snapshot.upcoming.firstOrNull { !it.date.isBefore(today) }
        if (next != null) add("${relativeDateText(next.date, today)} · ${next.title}")
        if (snapshot.upcomingError != null) add("Calendar data incomplete")
        else if (next == null && counts.isNotEmpty()) add("No releases in the next $UPCOMING_WINDOW_DAYS days")
    }

    // region Downloads

    fun downloadsFromQueue(queue: WearSabQueueDto?): WearDownloadsSummary {
        if (queue == null) {
            return WearDownloadsSummary(isConfigured = true, errorMessage = "No queue data")
        }
        val slots = queue.slots.orEmpty()
        val items = slots.take(MAX_QUEUE_ITEMS).mapIndexed { index, slot ->
            WearDownloadItem(
                id = slot.nzoId ?: "slot-$index",
                name = slot.filename?.takeIf { it.isNotBlank() } ?: "Unknown",
                status = slot.status?.takeIf { it.isNotBlank() } ?: "Queued",
                progress = slot.percentage?.trim()?.toDoubleOrNull() ?: 0.0,
                timeLeft = formatTimeLeft(slot.timeleft)
            )
        }
        val activeCount = slots.count { it.status.equals("Downloading", ignoreCase = true) }
        val total = queue.noofSlotsTotal ?: slots.size
        val isPaused = queue.paused == true || queue.status.equals("Paused", ignoreCase = true)
        return WearDownloadsSummary(
            isConfigured = true,
            isPaused = isPaused,
            speedBytesPerSecond = if (isPaused) 0 else parseKbPerSec(queue.kbpersec),
            activeCount = activeCount,
            queuedCount = (total - activeCount).coerceAtLeast(0),
            items = items
        )
    }

    /** SABnzbd reports `kbpersec` as a string of KiB/s, e.g. "4687.5". */
    fun parseKbPerSec(value: String?): Long {
        val kb = value?.trim()?.toDoubleOrNull() ?: return 0
        if (!kb.isFinite() || kb <= 0) return 0
        return (kb * 1024).toLong()
    }

    /** Converts SABnzbd "D:HH:MM:SS" or "H:MM:SS" into a compact "1d 2h" / "1h 5m" / "12m" / "45s" label. */
    fun formatTimeLeft(value: String?): String {
        val parts = value?.trim()?.split(":")?.map { it.toIntOrNull() } ?: return "--"
        if (parts.isEmpty() || parts.any { it == null || it < 0 }) return "--"
        val numbers = parts.filterNotNull()
        val seconds = when (numbers.size) {
            4 -> numbers[0] * 86_400L + numbers[1] * 3_600L + numbers[2] * 60L + numbers[3]
            3 -> numbers[0] * 3_600L + numbers[1] * 60L + numbers[2]
            2 -> numbers[0] * 60L + numbers[1]
            1 -> numbers[0].toLong()
            else -> return "--"
        }
        return when {
            seconds <= 0 -> "--"
            seconds < 60 -> "${seconds}s"
            seconds < 3600 -> "${seconds / 60}m"
            seconds < 86_400 -> "${seconds / 3600}h ${(seconds % 3600) / 60}m"
            else -> "${seconds / 86_400}d ${(seconds % 86_400) / 3600}h"
        }
    }

    fun formatBytesPerSecond(bytes: Long): String = when {
        bytes <= 0 -> "0 KB/s"
        bytes >= 1_073_741_824L -> String.format(Locale.US, "%.1f GB/s", bytes / 1_073_741_824.0)
        bytes >= 1_048_576L -> String.format(Locale.US, "%.1f MB/s", bytes / 1_048_576.0)
        bytes >= 1_024L -> String.format(Locale.US, "%.0f KB/s", bytes / 1_024.0)
        else -> "$bytes B/s"
    }

    // endregion

    // region Upcoming

    fun upcomingFromCalendars(
        movies: List<WearRadarrCalendarDto>,
        episodes: List<WearSonarrCalendarDto>,
        today: LocalDate,
        zone: ZoneId,
        windowDays: Long = UPCOMING_WINDOW_DAYS
    ): List<WearUpcomingItem> {
        val end = today.plusDays(windowDays)
        fun inWindow(date: LocalDate) = !date.isBefore(today) && !date.isAfter(end)

        val movieItems = movies.mapNotNull { movie ->
            val title = movie.title?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val release = listOf(
                movie.inCinemas to "In Cinemas",
                movie.digitalRelease to "Digital Release",
                movie.physicalRelease to "Physical Release"
            ).mapNotNull { (raw, label) -> parseDate(raw, zone)?.let { it to label } }
                .filter { inWindow(it.first) }
                .minByOrNull { it.first }
                ?: return@mapNotNull null
            WearUpcomingItem(
                id = "movie-${movie.id ?: title}-${release.first}",
                title = title,
                date = release.first,
                kind = WearUpcomingKind.MOVIE,
                detail = release.second
            )
        }

        val episodeItems = episodes.mapNotNull { episode ->
            val date = parseDate(episode.airDateUtc, zone)?.takeIf(::inWindow) ?: return@mapNotNull null
            val seriesTitle = episode.series?.title?.takeIf { it.isNotBlank() }
            val episodeTitle = episode.title?.takeIf { it.isNotBlank() }
            val title = seriesTitle ?: episodeTitle ?: return@mapNotNull null
            val code = episodeCode(episode.seasonNumber, episode.episodeNumber)
            val detail = listOfNotNull(code, episodeTitle.takeIf { seriesTitle != null })
                .joinToString(" · ")
                .ifBlank { "New Episode" }
            WearUpcomingItem(
                id = "episode-${episode.id ?: "$title-$code"}",
                title = title,
                date = date,
                kind = WearUpcomingKind.EPISODE,
                detail = detail
            )
        }

        return (movieItems + episodeItems)
            .sortedWith(compareBy<WearUpcomingItem> { it.date }.thenBy { it.title.lowercase() })
            .take(MAX_UPCOMING_ITEMS)
    }

    fun episodeCode(season: Int?, episode: Int?): String? {
        if (season == null || episode == null) return null
        return String.format(Locale.US, "S%02dE%02d", season, episode)
    }

    /** Accepts ISO instants ("...Z"), offset date-times, or plain dates. */
    fun parseDate(raw: String?, zone: ZoneId): LocalDate? {
        val value = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return runCatching { Instant.parse(value).atZone(zone).toLocalDate() }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(value).atZoneSameInstant(zone).toLocalDate() }.getOrNull()
            ?: runCatching { LocalDate.parse(value.take(10)) }.getOrNull()
    }

    /** Same buckets as the iOS watch: Released / Today / Tomorrow / In N days / "MMM d". */
    fun relativeDateText(date: LocalDate, today: LocalDate, locale: Locale = Locale.getDefault()): String {
        val days = ChronoUnit.DAYS.between(today, date)
        return when {
            days < 0 -> "Released"
            days == 0L -> "Today"
            days == 1L -> "Tomorrow"
            days in 2..6 -> "In $days days"
            else -> date.format(DateTimeFormatter.ofPattern("MMM d", locale))
        }
    }

    // endregion

    // region Status

    /** Radarr/Sonarr lookup results carry a non-zero library id when already added. */
    fun isInLibrary(id: Int?): Boolean = (id ?: 0) > 0

    fun relativeSyncText(generatedAtMillis: Long?, nowMillis: Long): String {
        if (generatedAtMillis == null || generatedAtMillis <= 0) return "never"
        val seconds = ((nowMillis - generatedAtMillis) / 1000).coerceAtLeast(0)
        if (seconds < 60) return "now"
        val minutes = seconds / 60
        if (minutes < 60) return "${minutes}m ago"
        val hours = minutes / 60
        if (hours < 24) return "${hours}h ago"
        return "${hours / 24}d ago"
    }

    /**
     * Builds the service list. Each result is `null` when that check was not run, a success
     * detail string, or an error (Result.failure) to surface as a warning.
     */
    fun serviceSummaries(
        settings: WearSettings,
        radarr: Result<String>?,
        sonarr: Result<String>?,
        sabnzbd: Result<String>?,
        bazarr: Result<String>?
    ): List<WearServiceSummary> = listOf(
        summary("radarr", "Radarr", settings.isRadarrConfigured, radarr),
        summary("sonarr", "Sonarr", settings.isSonarrConfigured, sonarr),
        summary("sabnzbd", "SABnzbd", settings.isSabnzbdConfigured, sabnzbd),
        summary("bazarr", "Bazarr", settings.isBazarrConfigured, bazarr)
    )

    private fun summary(
        id: String,
        name: String,
        configured: Boolean,
        result: Result<String>?
    ): WearServiceSummary = when {
        !configured -> WearServiceSummary(id, name, WearServiceState.NOT_CONFIGURED, "Set up on phone")
        result == null -> WearServiceSummary(id, name, WearServiceState.READY, "Configured")
        result.isSuccess -> WearServiceSummary(id, name, WearServiceState.READY, result.getOrDefault("Ready"))
        else -> WearServiceSummary(
            id,
            name,
            WearServiceState.WARNING,
            result.exceptionOrNull()?.message ?: "Unavailable"
        )
    }

    // endregion
}
