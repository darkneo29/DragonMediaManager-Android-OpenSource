package com.example.mediamanager.domain.library

import com.example.mediamanager.domain.model.ArrQueueItem
import com.example.mediamanager.domain.model.Episode
import com.example.mediamanager.domain.model.Movie
import com.example.mediamanager.domain.model.Series
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeParseException

/** Sonarr queue activity for one series, aggregated across its downloading episodes. */
data class SeriesDownloadActivity(
    val episodeCount: Int,
    /** Average progress (0-100) across the series' queued episodes. */
    val progress: Float
)

/** Radarr queue progress (0-100) keyed by movie ID; the furthest item wins for duplicates. */
fun movieDownloadProgress(queue: List<ArrQueueItem>): Map<Int, Float> {
    val result = mutableMapOf<Int, Float>()
    for (item in queue) {
        val movieId = item.movieId ?: continue
        val percent = item.progress * 100f
        result[movieId] = maxOf(result[movieId] ?: 0f, percent)
    }
    return result
}

/** Sonarr queue activity keyed by series ID (episode count + average progress). */
fun seriesDownloadActivity(queue: List<ArrQueueItem>): Map<Int, SeriesDownloadActivity> =
    queue.filter { it.seriesId != null }
        .groupBy { it.seriesId!! }
        .mapValues { (_, items) ->
            SeriesDownloadActivity(
                episodeCount = items.size,
                progress = items.map { it.progress * 100f }.average().toFloat()
            )
        }

/** Short quality label for poster badges, e.g. "4K", "1080p" (iOS `Movie.qualityBadge`). */
fun Movie.qualityBadge(): String? {
    if (!hasFile) return null
    val file = movieFile ?: return null
    val resolution = file.qualityResolution
    return when {
        resolution >= 2160 -> "4K"
        resolution >= 1080 -> "1080p"
        resolution >= 720 -> "720p"
        resolution > 0 -> "${resolution}p"
        else -> file.qualityName.takeIf { it.isNotBlank() }
    }
}

/** Radarr "announced" / "inCinemas" titles are upcoming (iOS `Movie.isComingSoon`). */
val Movie.isComingSoon: Boolean
    get() = status == "announced" || status == "inCinemas"

/** Human readable minimum availability. */
fun minimumAvailabilityDisplayName(value: String): String = when (value) {
    "tba" -> "TBA"
    "announced" -> "Announced"
    "inCinemas" -> "In Cinemas"
    "released" -> "Released"
    "preDB" -> "PreDB"
    else -> value.replaceFirstChar { it.uppercase() }
}

fun seriesTypeDisplayName(value: String): String = when (value) {
    "standard" -> "Standard"
    "daily" -> "Daily"
    "anime" -> "Anime"
    else -> value.replaceFirstChar { it.uppercase() }
}

fun monitorNewItemsDisplayName(value: String): String = when (value) {
    "all" -> "Monitor New Episodes"
    "none" -> "Ignore New Episodes"
    else -> value.replaceFirstChar { it.uppercase() }
}

/** "2019 · 128 min · Released" (iOS movie header metadata line). */
fun Movie.metadataLine(): String = buildList {
    if (year > 0) add(year.toString())
    if (runtime > 0) add("$runtime min")
    add(if (status == "inCinemas") "In Cinemas" else status.replaceFirstChar { it.uppercase() })
}.joinToString(" · ")

/** "2008 · 5 Seasons · Ended" (iOS TV header metadata line). */
fun Series.metadataLine(): String = buildList {
    if (year > 0) add(year.toString())
    val seasonCount = seasons.count { it.seasonNumber > 0 }
    if (seasonCount > 0) add("$seasonCount Season${if (seasonCount == 1) "" else "s"}")
    add(status.replaceFirstChar { it.uppercase() })
}.joinToString(" · ")

/** Whether the episode has aired as of [today] (iOS `Episode.hasAired`). */
fun Episode.hasAired(today: LocalDate = LocalDate.now(), now: Instant = Instant.now()): Boolean {
    airDateUtc?.let { utc ->
        try {
            return !Instant.parse(utc).isAfter(now)
        } catch (_: DateTimeParseException) {
        }
    }
    val date = airDate?.takeIf { it.length >= 10 }?.let {
        try { LocalDate.parse(it.take(10)) } catch (_: DateTimeParseException) { null }
    } ?: return false
    return !date.isAfter(today)
}

enum class EpisodeStatus(val label: String) {
    DOWNLOADED("Downloaded"),
    UNAIRED("Unaired"),
    MISSING("Missing"),
    UNMONITORED("Unmonitored")
}

fun Episode.status(today: LocalDate = LocalDate.now(), now: Instant = Instant.now()): EpisodeStatus = when {
    hasFile -> EpisodeStatus.DOWNLOADED
    !hasAired(today, now) -> EpisodeStatus.UNAIRED
    monitored -> EpisodeStatus.MISSING
    else -> EpisodeStatus.UNMONITORED
}

/** Per-season counts used by season headers. */
data class SeasonEpisodeSummary(
    val seasonNumber: Int,
    val downloaded: Int,
    val aired: Int,
    val missing: Int
) {
    val displayName: String get() = seasonDisplayName(seasonNumber)
    val isComplete: Boolean get() = downloaded >= aired
}

fun seasonDisplayName(seasonNumber: Int): String = if (seasonNumber == 0) "Specials" else "Season $seasonNumber"

fun summarizeEpisodes(
    episodes: List<Episode>,
    today: LocalDate = LocalDate.now(),
    now: Instant = Instant.now()
): SeasonEpisodeSummary {
    val aired = episodes.filter { it.hasAired(today, now) }
    return SeasonEpisodeSummary(
        seasonNumber = episodes.firstOrNull()?.seasonNumber ?: 0,
        downloaded = episodes.count { it.hasFile },
        aired = aired.size,
        missing = aired.count { !it.hasFile && it.monitored }
    )
}
