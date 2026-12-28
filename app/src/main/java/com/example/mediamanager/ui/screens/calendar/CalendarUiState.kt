package com.example.mediamanager.ui.screens.calendar

import com.example.mediamanager.domain.model.Movie
import com.example.mediamanager.domain.model.Series
import com.example.mediamanager.domain.releaseradar.ReleaseEvent
import com.example.mediamanager.domain.releaseradar.ReleaseRadar
import com.example.mediamanager.domain.releaseradar.ReleaseRadarSelection
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

data class CalendarUiState(
    val isLoading: Boolean = false,
    val isConfigured: Boolean = false,
    val error: String? = null,
    val offlineMovies: List<Movie> = emptyList(),
    val offlineShows: List<Series> = emptyList(),
    val currentMonth: YearMonth = YearMonth.now(),
    val selectedDate: LocalDate = LocalDate.now(),
    /** Every event known for the loaded range (unfiltered). */
    val events: List<ReleaseEvent> = emptyList(),
    val selection: ReleaseRadarSelection = ReleaseRadarSelection(),
    /** Events that pass the shared Release Radar filters, indexed by day and pre-sorted. */
    val eventsByDate: Map<LocalDate, List<ReleaseEvent>> = buildEventsByDate(events, selection)
) {
    fun movieCount(date: LocalDate): Int = eventsByDate[date]?.count { it.isMovie } ?: 0
    fun tvCount(date: LocalDate): Int = eventsByDate[date]?.count { !it.isMovie } ?: 0

    /** Selected-day list: followed first, then date, then title (iOS `releaseRadarSort`). */
    val selectedDateEvents: List<ReleaseEvent>
        get() = eventsByDate[selectedDate].orEmpty()
}

/** Filters, groups by date, and sorts each day's events with [ReleaseRadar.calendarComparator]. */
internal fun buildEventsByDate(
    events: List<ReleaseEvent>,
    selection: ReleaseRadarSelection
): Map<LocalDate, List<ReleaseEvent>> {
    if (events.isEmpty()) return emptyMap()
    val comparator = ReleaseRadar.calendarComparator(selection)
    return events
        .filter(selection::isEnabled)
        .groupBy { it.date }
        .mapValues { (_, dayEvents) -> dayEvents.sortedWith(comparator) }
}

/** Days shown for [month], padded to whole weeks starting on [firstDayOfWeek] (locale-aware grid). */
fun calendarGridDays(month: YearMonth, firstDayOfWeek: DayOfWeek): List<LocalDate> {
    val start = month.atDay(1).with(TemporalAdjusters.previousOrSame(firstDayOfWeek))
    val lastDayOfWeek = firstDayOfWeek.plus(6)
    val end = month.atEndOfMonth().with(TemporalAdjusters.nextOrSame(lastDayOfWeek))
    return generateSequence(start) { it.plusDays(1) }.takeWhile { !it.isAfter(end) }.toList()
}
