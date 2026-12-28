package com.example.mediamanager.ui.screens.downloads

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** Formatting helpers matching the iOS Downloads screen. */
object DownloadsFormatting {

    private val formatterCache = ConcurrentHashMap<Pair<String, Locale>, DateTimeFormatter>()

    private fun cachedFormatter(pattern: String, locale: Locale): DateTimeFormatter =
        formatterCache.computeIfAbsent(pattern to locale) { (pat, loc) ->
            DateTimeFormatter.ofPattern(pat, loc)
        }

    /** iOS `formatSpeed`: "6.4 MB/s" at or above 1 MB/s, otherwise "512 KB/s". */
    fun speed(bytesPerSec: Long): String {
        val mb = bytesPerSec / (1024.0 * 1024.0)
        return if (mb >= 1) String.format(Locale.US, "%.1f MB/s", mb)
        else String.format(Locale.US, "%.0f KB/s", bytesPerSec / 1024.0)
    }

    /** Binary GB/MB size from a megabyte count, e.g. "14.6 GB" or "512 MB". */
    fun megabytes(mb: Double): String {
        val safe = if (mb.isFinite() && mb > 0) mb else 0.0
        return if (safe >= 1024) String.format(Locale.US, "%.2f GB", safe / 1024.0)
        else String.format(Locale.US, "%.0f MB", safe)
    }

    /** iOS `formatDuration`: "1h 5m", "12m" or "45s". */
    fun duration(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val hours = safe / 3600
        val minutes = (safe % 3600) / 60
        return when {
            hours > 0 -> "${hours}h ${minutes}m"
            minutes > 0 -> "${minutes}m"
            else -> "${safe}s"
        }
    }

    /** iOS history date: "Today 3:04 PM", "Yesterday" or "Mar 4". */
    fun completedDate(
        epochSeconds: Long,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault()
    ): String {
        val dateTime = Instant.ofEpochSecond(epochSeconds).atZone(zone)
        val today = now.atZone(zone).toLocalDate()
        val day: LocalDate = dateTime.toLocalDate()
        return when (day) {
            today -> "Today " + cachedFormatter("h:mm a", locale).format(dateTime)
            today.minusDays(1) -> "Yesterday"
            else -> cachedFormatter("MMM d", locale).format(dateTime)
        }
    }

    /** Abbreviated date + short time for Arr activity rows, e.g. "Mar 4, 2026, 3:04 PM". */
    fun activityDate(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault(), locale: Locale = Locale.getDefault()): String =
        cachedFormatter("MMM d, yyyy, h:mm a", locale).format(Instant.ofEpochMilli(epochMillis).atZone(zone))

    /** Whole progress percentage clamped to 0–100 from a 0–1 fraction. */
    fun percent(fraction: Float): Int =
        if (fraction.isNaN()) 0 else (fraction.coerceIn(0f, 1f) * 100).toInt()
}
