package com.example.mediamanager.domain.model

import java.time.Instant
import java.time.OffsetDateTime

/** A Radarr/Sonarr `history` or `blocklist` record shown in Downloads → Activity. */
data class ArrActivityRecord(
    val id: Int,
    /** "Radarr" or "Sonarr" (same convention as [ArrQueueItem.service]). */
    val service: String,
    val sourceTitle: String?,
    val date: String?,
    val eventType: String?,
    val indexer: String?,
    val message: String?,
    val movieId: Int? = null,
    val seriesId: Int? = null,
    val episodeId: Int? = null
) {
    val displayTitle: String
        get() = sourceTitle?.trim().takeUnless { it.isNullOrEmpty() } ?: "Unknown release"

    val eventLabel: String
        get() = ArrActivityFormatter.eventLabel(eventType)

    val epochMillis: Long?
        get() = ArrActivityFormatter.parseDateMillis(date)
}

object ArrActivityFormatter {
    /**
     * Human label for an Arr history `eventType`. Known events map to the short labels used in
     * the iOS app (Grabbed, Imported, Failed, Deleted, Renamed); anything else is split from
     * camelCase into title case. A missing event type means a blocklist record ("Blocked").
     */
    fun eventLabel(eventType: String?): String {
        val raw = eventType?.trim().orEmpty()
        if (raw.isEmpty()) return "Blocked"
        return when (raw.lowercase()) {
            "grabbed" -> "Grabbed"
            "downloadfolderimported", "seriesfolderimported", "movieimported", "episodeimported" -> "Imported"
            "downloadfailed", "importfailed" -> "Failed"
            "moviefiledeleted", "episodefiledeleted", "deleted" -> "Deleted"
            "moviefilerenamed", "episodefilerenamed", "renamed" -> "Renamed"
            "downloadignored" -> "Ignored"
            else -> raw.replace('_', ' ')
                .replace(Regex("([a-z])([A-Z])"), "$1 $2")
                .split(' ')
                .filter { it.isNotEmpty() }
                .joinToString(" ") { word -> word.lowercase().replaceFirstChar { it.uppercase() } }
        }
    }

    fun parseDateMillis(date: String?): Long? {
        if (date.isNullOrBlank()) return null
        return runCatching { Instant.parse(date).toEpochMilli() }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(date).toInstant().toEpochMilli() }.getOrNull()
    }

    /** Merges Radarr and Sonarr records newest-first; undated records sink to the bottom. */
    fun mergeByDate(vararg lists: List<ArrActivityRecord>): List<ArrActivityRecord> =
        lists.flatMap { it }.sortedWith(
            compareByDescending<ArrActivityRecord> { it.epochMillis ?: Long.MIN_VALUE }
                .thenBy { it.service }
                .thenByDescending { it.id }
        )
}

/** One entry from SABnzbd `mode=warnings`. */
data class SabWarning(
    val type: String,
    val text: String,
    /** Unix seconds, 0 when unknown. */
    val time: Long
) {
    val level: SabWarningLevel
        get() = when (type.lowercase()) {
            "error" -> SabWarningLevel.ERROR
            "warning" -> SabWarningLevel.WARNING
            else -> SabWarningLevel.INFO
        }
}

enum class SabWarningLevel { ERROR, WARNING, INFO }
