package com.example.mediamanager.ui.screens.calendar

import com.example.mediamanager.data.repository.ReleaseRadarFilter
import com.example.mediamanager.domain.model.SonarrCalendarEpisode
import com.example.mediamanager.domain.releaseradar.ReleaseEvent
import com.example.mediamanager.domain.releaseradar.ReleaseEventType
import com.example.mediamanager.domain.releaseradar.ReleaseRadar
import com.example.mediamanager.domain.releaseradar.ReleaseRadarSelection
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class CalendarUiStateTest {

    private val day = LocalDate.of(2026, 10, 14)

    private fun event(id: Int, type: ReleaseEventType, title: String, date: LocalDate = day) =
        ReleaseEvent(sourceId = id, type = type, title = title, year = 2026, date = date, posterUrl = null)

    @Test
    fun `same day episodes stay distinct while linking to the same series`() {
        val episodes = listOf(
            SonarrCalendarEpisode(100, 10, "Show", 1, 1, "One", "2026-09-07", null),
            SonarrCalendarEpisode(101, 10, "Show", 1, 2, "Two", "2026-09-07", null),
            SonarrCalendarEpisode(100, 10, "Show", 1, 1, "One", "2026-09-07", null)
        )
        val events = ReleaseRadar.eventsFromCalendar(episodes, zone = ZoneOffset.UTC)
        assertEquals(2, events.size)
        assertEquals(events[0].sourceId, events[1].sourceId)
        assertNotEquals(events[0].key, events[1].key)
    }

    @Test
    fun `day counts and selected list honour filters and follow order`() {
        val state = CalendarUiState(
            selectedDate = day,
            events = listOf(
                event(1, ReleaseEventType.DIGITAL, "B movie"),
                event(2, ReleaseEventType.THEATRICAL, "A movie"),
                event(3, ReleaseEventType.EPISODE, "Z show"),
                event(4, ReleaseEventType.PHYSICAL, "Hidden")
            ),
            selection = ReleaseRadarSelection(
                followedSeriesIds = setOf(3),
                enabledFilters = setOf(ReleaseRadarFilter.DIGITAL, ReleaseRadarFilter.THEATERS, ReleaseRadarFilter.TV_EPISODES)
            )
        )
        assertEquals(2, state.movieCount(day))
        assertEquals(1, state.tvCount(day))
        assertEquals(0, state.movieCount(day.plusDays(1)))
        assertEquals(listOf(3, 2, 1), state.selectedDateEvents.map { it.sourceId })
        val copied = state.copy(selectedDate = day.plusDays(1))
        org.junit.Assert.assertSame(state.eventsByDate, copied.eventsByDate)
    }

    @Test
    fun `grid pads to whole weeks from the locale's first weekday`() {
        val sundayGrid = calendarGridDays(YearMonth.of(2026, 10), DayOfWeek.SUNDAY)
        assertEquals(LocalDate.of(2026, 9, 27), sundayGrid.first())
        assertEquals(LocalDate.of(2026, 10, 31), sundayGrid.last())
        assertEquals(0, sundayGrid.size % 7)

        val mondayGrid = calendarGridDays(YearMonth.of(2026, 10), DayOfWeek.MONDAY)
        assertEquals(LocalDate.of(2026, 9, 28), mondayGrid.first())
        assertEquals(LocalDate.of(2026, 11, 1), mondayGrid.last())
        assertEquals(DayOfWeek.MONDAY, mondayGrid.first().dayOfWeek)
    }
}
