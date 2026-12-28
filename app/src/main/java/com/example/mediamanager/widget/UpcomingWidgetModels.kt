package com.example.mediamanager.widget

import com.example.mediamanager.domain.model.Movie
import com.example.mediamanager.domain.model.SonarrCalendarEpisode
import com.google.gson.Gson
import com.google.gson.JsonParseException
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Mirrors iOS `WidgetEvent`. [epochDay] is the local release day. */
data class UpcomingWidgetEvent(
    val id: String,
    val title: String,
    val epochDay: Long,
    val isMovie: Boolean,
    val releaseType: String,
    val mediaId: Int
) {
    val date: LocalDate get() = LocalDate.ofEpochDay(epochDay)

    /** `mediamanager://movie/{id}` or `mediamanager://tvshow/{id}`, same as iOS. */
    val deepLink: String get() = "mediamanager://${if (isMovie) "movie" else "tvshow"}/$mediaId"

    /** "Today" / "Tomorrow" / "In N days" under a week, otherwise "MMM d" (iOS `displayText`). */
    fun displayText(today: LocalDate = LocalDate.now()): String {
        val days = ChronoUnit.DAYS.between(today, date)
        return when {
            days < 0 -> "Released"
            days == 0L -> "Today"
            days == 1L -> "Tomorrow"
            days < 7 -> "In $days days"
            else -> date.format(SHORT_DATE_PATTERN.withLocale(Locale.getDefault()))
        }
    }

    companion object {
        private val SHORT_DATE_PATTERN = DateTimeFormatter.ofPattern("MMM d", Locale.ROOT)
    }
}

/** iOS `ReleaseWidgetFilter`: Movies and TV Shows / Movies / TV Shows. */
enum class UpcomingWidgetFilter(val label: String) {
    ALL("Movies and TV Shows"),
    MOVIES("Movies"),
    SHOWS("TV Shows");

    fun apply(events: List<UpcomingWidgetEvent>): List<UpcomingWidgetEvent> = when (this) {
        ALL -> events
        MOVIES -> events.filter { it.isMovie }
        SHOWS -> events.filterNot { it.isMovie }
    }

    companion object {
        fun fromName(name: String?): UpcomingWidgetFilter =
            entries.firstOrNull { it.name == name } ?: ALL
    }
}

data class UpcomingWidgetSnapshot(
    val isConfigured: Boolean,
    val events: List<UpcomingWidgetEvent>,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    /** Drops releases before today, like iOS `loadUpcomingEvents`. */
    fun upcoming(today: LocalDate = LocalDate.now()): List<UpcomingWidgetEvent> =
        events.filter { it.epochDay >= today.toEpochDay() }

    fun toJson(): String = gson.toJson(this)

    companion object {
        private val gson = Gson()
        val EMPTY = UpcomingWidgetSnapshot(isConfigured = false, events = emptyList(), updatedAtMillis = 0)

        fun fromJson(json: String?): UpcomingWidgetSnapshot? {
            if (json.isNullOrBlank()) return null
            return try {
                val raw = gson.fromJson(json, RawSnapshot::class.java) ?: return null
                UpcomingWidgetSnapshot(
                    isConfigured = raw.isConfigured,
                    events = raw.events.orEmpty().filter { it.id != null && it.title != null }.map {
                        UpcomingWidgetEvent(
                            id = it.id!!,
                            title = it.title!!,
                            epochDay = it.epochDay,
                            isMovie = it.isMovie,
                            releaseType = it.releaseType.orEmpty(),
                            mediaId = it.mediaId
                        )
                    },
                    updatedAtMillis = raw.updatedAtMillis
                )
            } catch (_: JsonParseException) {
                null
            }
        }
    }

    // Gson bypasses Kotlin null-safety, so decode into nullable mirrors first.
    private class RawSnapshot(
        val isConfigured: Boolean = false,
        val events: List<RawEvent>? = null,
        val updatedAtMillis: Long = 0
    )

    private class RawEvent(
        val id: String? = null,
        val title: String? = null,
        val epochDay: Long = 0,
        val isMovie: Boolean = false,
        val releaseType: String? = null,
        val mediaId: Int = 0
    )
}

/** Builds the widget event list from Radarr/Sonarr calendar results (iOS `WidgetDataService`). */
object UpcomingWidgetBuilder {
    const val WINDOW_DAYS = 30L
    const val MAX_EVENTS = 20

    private val EVENT_COMPARATOR = compareBy<UpcomingWidgetEvent> { it.epochDay }.thenBy { it.title }

    fun build(
        movies: List<Movie>,
        episodes: List<SonarrCalendarEpisode>,
        today: LocalDate,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<UpcomingWidgetEvent> = merge(
        movieEvents = buildMovies(movies, today, zone),
        episodeEvents = buildEpisodes(episodes, today, zone)
    )

    internal fun buildMovies(
        movies: List<Movie>,
        today: LocalDate,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<UpcomingWidgetEvent> {
        val end = today.plusDays(WINDOW_DAYS)
        val events = mutableListOf<UpcomingWidgetEvent>()

        movies.forEach { movie ->
            listOf(
                "In Theaters" to movie.inCinemas,
                "Digital Release" to movie.digitalRelease,
                "Physical Release" to movie.physicalRelease
            ).forEach { (type, raw) ->
                val day = parseDay(raw, zone) ?: return@forEach
                events += UpcomingWidgetEvent(
                    id = "movie-${movie.id}-${type.lowercase().replace(' ', '-')}",
                    title = movie.title,
                    epochDay = day.toEpochDay(),
                    isMovie = true,
                    releaseType = type,
                    mediaId = movie.id
                )
            }
        }

        return events
            .filter { !it.date.isBefore(today) && !it.date.isAfter(end) }
            .sortedWith(EVENT_COMPARATOR)
            .take(MAX_EVENTS)
    }

    internal fun buildEpisodes(
        episodes: List<SonarrCalendarEpisode>,
        today: LocalDate,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<UpcomingWidgetEvent> {
        val end = today.plusDays(WINDOW_DAYS)
        val events = mutableListOf<UpcomingWidgetEvent>()

        episodes.forEach { episode ->
            val day = parseDay(episode.airDate, zone) ?: return@forEach
            val code = "S%02dE%02d".format(Locale.US, episode.seasonNumber, episode.episodeNumber)
            events += UpcomingWidgetEvent(
                id = "episode-${episode.id}",
                title = "${episode.seriesTitle} $code",
                epochDay = day.toEpochDay(),
                isMovie = false,
                releaseType = "New Episode",
                mediaId = episode.seriesId
            )
        }

        return events
            .filter { !it.date.isBefore(today) && !it.date.isAfter(end) }
            .sortedWith(EVENT_COMPARATOR)
            .take(MAX_EVENTS)
    }

    internal fun retainPreviousEvents(
        previous: UpcomingWidgetSnapshot?,
        isMovie: Boolean,
        today: LocalDate
    ): List<UpcomingWidgetEvent> {
        val end = today.plusDays(WINDOW_DAYS)
        return previous?.events.orEmpty()
            .filter { it.isMovie == isMovie && !it.date.isBefore(today) && !it.date.isAfter(end) }
            .sortedWith(EVENT_COMPARATOR)
            .take(MAX_EVENTS)
    }

    internal fun merge(
        movieEvents: List<UpcomingWidgetEvent>,
        episodeEvents: List<UpcomingWidgetEvent>
    ): List<UpcomingWidgetEvent> = (movieEvents + episodeEvents).sortedWith(EVENT_COMPARATOR)

    /** Accepts ISO-8601 instants ("2026-10-15T01:00:00Z") or plain dates ("2026-10-15"). */
    internal fun parseDay(raw: String?, zone: ZoneId): LocalDate? {
        if (raw.isNullOrBlank()) return null
        return runCatching { Instant.parse(raw).atZone(zone).toLocalDate() }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(raw).atZoneSameInstant(zone).toLocalDate() }.getOrNull()
            ?: runCatching { LocalDate.parse(raw.take(10)) }.getOrNull()
    }
}
