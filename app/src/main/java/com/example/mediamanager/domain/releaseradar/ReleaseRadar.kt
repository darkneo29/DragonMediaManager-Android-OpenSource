package com.example.mediamanager.domain.releaseradar

import com.example.mediamanager.data.repository.ReleaseRadarFilter
import com.example.mediamanager.domain.model.Episode
import com.example.mediamanager.domain.model.Movie
import com.example.mediamanager.domain.model.Series
import com.example.mediamanager.domain.model.SonarrCalendarEpisode
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Release kinds shown on Home's Release Radar and in the Calendar (iOS `CalendarEventType`). */
enum class ReleaseEventType(val label: String, val badge: String, val filter: ReleaseRadarFilter) {
    THEATRICAL("In Theaters", "Theaters", ReleaseRadarFilter.THEATERS),
    DIGITAL("Digital Release", "Digital", ReleaseRadarFilter.DIGITAL),
    PHYSICAL("Physical Release", "Physical", ReleaseRadarFilter.PHYSICAL),
    EPISODE("New Episode", "Episode", ReleaseRadarFilter.TV_EPISODES);

    val isMovie: Boolean get() = this != EPISODE
}

/**
 * One dated release. [sourceId] is the Radarr movie ID or Sonarr series ID, which is also the
 * identity used for following and for navigation to the library detail screen.
 */
data class ReleaseEvent(
    val sourceId: Int,
    val type: ReleaseEventType,
    val title: String,
    val year: Int,
    val date: LocalDate,
    val posterUrl: String?,
    val episodeId: Int? = null
) {
    val isMovie: Boolean get() = type.isMovie

    /** Stable identity across refreshes and filter changes (iOS `dashboardID`). */
    val key: String
        get() = "${if (isMovie) "movie" else "show"}-$sourceId-${type.name}-${episodeId ?: 0}-$date"
}

/** A Release Radar card as rendered on Home. */
data class ReleaseRadarItem(
    val event: ReleaseEvent,
    val badgeText: String,
    val subtitle: String,
    val isFollowed: Boolean
)

/** Follow state + filters needed to rank and filter events. */
data class ReleaseRadarSelection(
    val followedMovieIds: Set<Int> = emptySet(),
    val followedSeriesIds: Set<Int> = emptySet(),
    val enabledFilters: Set<ReleaseRadarFilter> = ReleaseRadarFilter.entries.toSet()
) {
    val hasCustomFilters: Boolean get() = enabledFilters != ReleaseRadarFilter.entries.toSet()
    val hasFollowed: Boolean get() = followedMovieIds.isNotEmpty() || followedSeriesIds.isNotEmpty()

    fun isFollowing(event: ReleaseEvent): Boolean =
        if (event.isMovie) event.sourceId in followedMovieIds else event.sourceId in followedSeriesIds

    fun isEnabled(event: ReleaseEvent): Boolean = event.type.filter in enabledFilters

    /**
     * Returns the filter set after toggling [filter]. Like iOS, the last enabled filter cannot be
     * switched off, so this returns null when the toggle must be ignored.
     */
    fun toggled(filter: ReleaseRadarFilter): Set<ReleaseRadarFilter>? = when {
        filter !in enabledFilters -> enabledFilters + filter
        enabledFilters.size <= 1 -> null
        else -> enabledFilters - filter
    }
}

/**
 * Pure port of iOS `ReleaseRadarService` + `CalendarEventBuilder` + the Release Radar parts of
 * `DashboardView`. No Android dependencies so every rule is unit-testable.
 */
object ReleaseRadar {
    const val WINDOW_DAYS = 30L
    const val HOME_LIMIT = 15
    const val HOME_LIMIT_WIDE = 12

    // ---- Parsing -------------------------------------------------------------------------

    /**
     * Radarr release dates are calendar days serialized as midnight UTC, so the date part is the
     * release day regardless of the device time zone.
     */
    fun parseReleaseDay(value: String?): LocalDate? {
        if (value.isNullOrBlank()) return null
        return runCatching { LocalDate.parse(value.trim().take(10)) }.getOrNull()
    }

    /** Sonarr `airDateUtc` is an instant; convert it to the local air day. Plain dates pass through. */
    fun parseAirDay(value: String?, zone: ZoneId = ZoneId.systemDefault()): LocalDate? {
        if (value.isNullOrBlank()) return null
        val trimmed = value.trim()
        if (!trimmed.contains('T')) return parseReleaseDay(trimmed)
        return runCatching { Instant.parse(trimmed).atZone(zone).toLocalDate() }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(trimmed).atZoneSameInstant(zone).toLocalDate() }.getOrNull()
            ?: parseReleaseDay(trimmed)
    }

    private fun parseInstant(value: String?): Instant? {
        if (value.isNullOrBlank()) return null
        return runCatching { Instant.parse(value.trim()) }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(value.trim()).toInstant() }.getOrNull()
    }

    // ---- Event building ------------------------------------------------------------------

    /** Theatrical, digital and physical events for monitored movies. */
    fun eventsFromMovies(movies: List<Movie>): List<ReleaseEvent> = movies
        .filter { it.monitored }
        .flatMap { movie ->
            listOfNotNull(
                parseReleaseDay(movie.inCinemas)?.let { movie.event(ReleaseEventType.THEATRICAL, it) },
                parseReleaseDay(movie.digitalRelease)?.let { movie.event(ReleaseEventType.DIGITAL, it) },
                parseReleaseDay(movie.physicalRelease)?.let { movie.event(ReleaseEventType.PHYSICAL, it) }
            )
        }

    private fun Movie.event(type: ReleaseEventType, date: LocalDate) =
        ReleaseEvent(sourceId = id, type = type, title = title, year = year, date = date, posterUrl = posterUrl)

    /** Episode events from Sonarr's calendar endpoint ("Show — S01E02 - Title"). */
    fun eventsFromCalendar(
        episodes: List<SonarrCalendarEpisode>,
        series: List<Series> = emptyList(),
        zone: ZoneId = ZoneId.systemDefault()
    ): List<ReleaseEvent> {
        val byId = series.associateBy { it.id }
        return episodes.mapNotNull { episode ->
            val date = parseAirDay(episode.airDate, zone) ?: return@mapNotNull null
            val show = byId[episode.seriesId]
            val showTitle = show?.title ?: episode.seriesTitle
            ReleaseEvent(
                sourceId = episode.seriesId,
                type = ReleaseEventType.EPISODE,
                title = "$showTitle — ${episodeDisplayTitle(episode)}",
                year = show?.year ?: date.year,
                date = date,
                posterUrl = episode.posterUrl ?: show?.posterUrl,
                episodeId = episode.id
            )
        }.distinctBy { it.key }
    }

    fun episodeCode(season: Int, episode: Int): String =
        "S${season.toString().padStart(2, '0')}E${episode.toString().padStart(2, '0')}"

    private fun episodeDisplayTitle(episode: SonarrCalendarEpisode): String {
        val code = episodeCode(episode.seasonNumber, episode.episodeNumber)
        val title = episode.episodeTitle.trim()
        return if (title.isEmpty()) code else "$code - $title"
    }

    /** Fallback when the calendar endpoint is unavailable: one event per monitored show's next airing. */
    fun eventsFromNextAiring(series: List<Series>, zone: ZoneId = ZoneId.systemDefault()): List<ReleaseEvent> =
        series.filter { it.monitored }.mapNotNull { show ->
            val date = parseAirDay(show.nextAiring, zone) ?: return@mapNotNull null
            ReleaseEvent(
                sourceId = show.id,
                type = ReleaseEventType.EPISODE,
                title = show.title,
                year = show.year,
                date = date,
                posterUrl = show.posterUrl
            )
        }

    /** Events from today through today + [WINDOW_DAYS] (inclusive), the Home window. */
    fun windowEvents(events: List<ReleaseEvent>, today: LocalDate): List<ReleaseEvent> {
        val end = today.plusDays(WINDOW_DAYS)
        return events.filter { !it.date.isBefore(today) && !it.date.isAfter(end) }
    }

    // ---- Labels --------------------------------------------------------------------------

    /** Digital/physical releases landing today are "now available". */
    fun isNowAvailable(event: ReleaseEvent, today: LocalDate): Boolean =
        (event.type == ReleaseEventType.DIGITAL || event.type == ReleaseEventType.PHYSICAL) && event.date == today

    fun relativeDateLabel(date: LocalDate, today: LocalDate, locale: Locale = Locale.getDefault()): String {
        val offset = ChronoUnit.DAYS.between(today, date)
        return when {
            offset < 0 -> "Released"
            offset == 0L -> "Today"
            offset == 1L -> "Tomorrow"
            offset <= 7 -> "In $offset days"
            else -> date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
        }
    }

    fun radarBadgeText(event: ReleaseEvent, today: LocalDate): String =
        if (isNowAvailable(event, today)) "Now" else event.type.badge

    fun radarTypeLabel(event: ReleaseEvent, today: LocalDate, showLabels: Map<Int, String>): String =
        if (event.isMovie) {
            if (isNowAvailable(event, today)) "Now Available" else event.type.label
        } else {
            showLabels[event.sourceId] ?: event.type.label
        }

    // ---- Ranking -------------------------------------------------------------------------

    /** Home order: followed first, then now-available, then date, then title. */
    fun homeComparator(selection: ReleaseRadarSelection, today: LocalDate): Comparator<ReleaseEvent> =
        compareByDescending<ReleaseEvent> { selection.isFollowing(it) }
            .thenByDescending { isNowAvailable(it, today) }
            .thenBy { it.date }
            .thenBy { it.title }

    /** Calendar day order: followed first, then date, then title. */
    fun calendarComparator(selection: ReleaseRadarSelection): Comparator<ReleaseEvent> =
        compareByDescending<ReleaseEvent> { selection.isFollowing(it) }
            .thenBy { it.date }
            .thenBy { it.title }

    fun homeItems(
        windowEvents: List<ReleaseEvent>,
        selection: ReleaseRadarSelection,
        today: LocalDate,
        showLabels: Map<Int, String> = emptyMap(),
        limit: Int = HOME_LIMIT,
        locale: Locale = Locale.getDefault()
    ): List<ReleaseRadarItem> = windowEvents
        .filter(selection::isEnabled)
        .sortedWith(homeComparator(selection, today))
        .take(limit)
        .map { event ->
            val followed = selection.isFollowing(event)
            ReleaseRadarItem(
                event = event,
                badgeText = when {
                    isNowAvailable(event, today) -> "Now"
                    followed -> "Following"
                    else -> radarBadgeText(event, today)
                },
                subtitle = "${relativeDateLabel(event.date, today, locale)} • ${radarTypeLabel(event, today, showLabels)}",
                isFollowed = followed
            )
        }

    // ---- Section copy --------------------------------------------------------------------

    fun shouldShowSection(windowEvents: List<ReleaseEvent>, selection: ReleaseRadarSelection): Boolean =
        windowEvents.isNotEmpty() || selection.hasCustomFilters || selection.hasFollowed

    fun subtitle(
        windowEvents: List<ReleaseEvent>,
        visibleItemCount: Int,
        selection: ReleaseRadarSelection
    ): String {
        val followedCount = windowEvents.count(selection::isFollowing)
        return when {
            visibleItemCount == 0 && selection.hasCustomFilters && windowEvents.isNotEmpty() ->
                "Your current filters are hiding everything in the next 30 days"
            followedCount > 0 ->
                "$followedCount followed release${if (followedCount == 1) "" else "s"} in the next 30 days"
            else -> "Upcoming releases from your monitored library"
        }
    }

    fun emptyTitle(selection: ReleaseRadarSelection): String = when {
        selection.hasCustomFilters -> "No releases match the current filters"
        selection.hasFollowed -> "No followed releases in the next 30 days"
        else -> "No upcoming releases in the next 30 days"
    }

    fun emptyDescription(selection: ReleaseRadarSelection): String = when {
        selection.hasCustomFilters ->
            "The Home screen filters are hiding every upcoming release right now. Reset the filters to bring Release Radar back immediately."
        selection.hasFollowed ->
            "Your followed titles do not have a release or episode date in the next 30 days yet. They will appear here automatically when dates are available."
        else -> "Release Radar will populate here as upcoming movie and TV events enter the next 30 days."
    }

    // ---- Followed show labels ------------------------------------------------------------

    /**
     * Label for a followed show's next episode: "Series Premiere" (S1E1), "Season Premiere" (E1 of a
     * later season), "Season Finale" (highest episode number in its season) or "New Episode".
     */
    fun followedShowLabel(episodes: List<Episode>, now: Instant = Instant.now()): String {
        val next = episodes
            .mapNotNull { episode -> parseInstant(episode.airDateUtc)?.let { episode to it } }
            .filter { (_, airs) -> !airs.isBefore(now) }
            .minByOrNull { (_, airs) -> airs }
            ?.first
            ?: return ReleaseEventType.EPISODE.label

        val highest = episodes.filter { it.seasonNumber == next.seasonNumber }
            .maxOfOrNull { it.episodeNumber } ?: next.episodeNumber

        return when {
            next.episodeNumber == 1 -> if (next.seasonNumber <= 1) "Series Premiere" else "Season Premiere"
            next.episodeNumber == highest -> "Season Finale"
            else -> ReleaseEventType.EPISODE.label
        }
    }

    // ---- Library rows --------------------------------------------------------------------

    /** Coming Soon movies: monitored and announced / in cinemas (library order, up to 10). */
    fun comingSoonMovies(movies: List<Movie>, limit: Int = 10): List<Movie> = movies
        .filter { it.monitored && (it.status.equals("announced", true) || it.status.equals("inCinemas", true)) }
        .take(limit)

    /** Coming Soon shows: monitored with a future next airing (up to 10). */
    fun comingSoonSeries(series: List<Series>, now: Instant = Instant.now(), limit: Int = 10): List<Series> = series
        .filter { show -> show.monitored && parseInstant(show.nextAiring)?.isAfter(now) == true }
        .take(limit)

    /** A poster row entry shared by Coming Soon and Recently Added. */
    data class LibraryCard(
        val id: Int,
        val isMovie: Boolean,
        val title: String,
        val subtitle: String,
        val posterUrl: String?,
        val added: Instant? = null
    ) {
        val key: String get() = "${if (isMovie) "movie" else "show"}-$id"
    }

    fun comingSoonCards(movies: List<Movie>, series: List<Series>, now: Instant = Instant.now()): List<LibraryCard> =
        comingSoonMovies(movies).map { it.card() } + comingSoonSeries(series, now).map { it.card() }

    /** Most recently added titles across both libraries (top 15 by added date). */
    fun recentlyAddedCards(movies: List<Movie>, series: List<Series>, limit: Int = 15): List<LibraryCard> {
        val movieCards = movies.map { it.card() }.sortedByDescending { it.added ?: Instant.MIN }.take(limit)
        val showCards = series.map { it.card() }.sortedByDescending { it.added ?: Instant.MIN }.take(limit)
        return (movieCards + showCards).sortedByDescending { it.added ?: Instant.MIN }.take(limit)
    }

    private fun Movie.card() = LibraryCard(
        id = id,
        isMovie = true,
        title = title,
        subtitle = year.toString(),
        posterUrl = posterUrl,
        added = parseInstant(added)
    )

    private fun Series.card() = LibraryCard(
        id = id,
        isMovie = false,
        title = title,
        subtitle = network.ifBlank { year.toString() },
        posterUrl = posterUrl,
        added = parseInstant(added)
    )
}
