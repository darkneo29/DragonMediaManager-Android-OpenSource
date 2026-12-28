package com.example.mediamanager.ui.screens.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.mediamanager.ui.screens.library.SavedTitle
import com.example.mediamanager.ui.screens.library.SavedTitleDialog
import com.example.mediamanager.ui.screens.library.savedTitle
import com.example.mediamanager.ui.screens.library.LibraryWarning
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mediamanager.ui.components.CalendarDayCell
import com.example.mediamanager.ui.components.CalendarEventCard
import com.example.mediamanager.ui.components.CalendarLegend
import com.example.mediamanager.ui.components.PlaceholderView
import com.example.mediamanager.ui.components.ReleaseRadarFilterBar
import com.example.mediamanager.ui.components.adaptive.AdaptiveContent
import com.example.mediamanager.ui.components.adaptive.AdaptiveSupportingPaneLayout
import com.example.mediamanager.ui.screens.dashboard.DashboardLayoutMode
import com.example.mediamanager.ui.screens.dashboard.dashboardLayoutMode
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.Background
import com.example.mediamanager.ui.theme.DividerColor
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.TextSecondary
import com.example.mediamanager.ui.util.LocalMediaWindowState
import com.example.mediamanager.ui.util.MediaWindowPosture
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

private val calendarFormatters = ConcurrentHashMap<Pair<String, Locale>, DateTimeFormatter>()

private fun cachedCalendarFormatter(skeleton: String, locale: Locale): DateTimeFormatter =
    calendarFormatters.computeIfAbsent(skeleton to locale) { (skel, loc) ->
        val pattern = android.text.format.DateFormat.getBestDateTimePattern(loc, skel)
        DateTimeFormatter.ofPattern(pattern, loc)
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    onMovieClick: (Int) -> Unit = {},
    onTVShowClick: (Int) -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onBackClick: (() -> Unit)? = null,
    viewModel: CalendarViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var saved by remember(uiState.offlineMovies, uiState.offlineShows) { mutableStateOf<SavedTitle?>(null) }
    saved?.let { SavedTitleDialog(it) { saved = null } }

    Scaffold(
        containerColor = Background,
        topBar = {
            TopAppBar(
                title = {
                    Text(text = "Calendar", style = AppTypography.LargeTitle, color = TextPrimary)
                },
                navigationIcon = {
                    if (onBackClick != null) {
                        IconButton(onClick = onBackClick) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = TextPrimary
                            )
                        }
                    }
                },
                actions = {
                    TextButton(onClick = viewModel::goToToday) {
                        Text("Today", style = AppTypography.Subheadline.copy(fontWeight = FontWeight.SemiBold), color = Secondary)
                    }
                    IconButton(onClick = onSettingsClick) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = TextMuted)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Background)
            )
        }
    ) { padding ->
        if (!uiState.isConfigured) {
            AdaptiveContent(modifier = Modifier.padding(padding), maxWidth = 1000.dp) { contentModifier ->
                PlaceholderView(
                    icon = Icons.Default.CalendarMonth,
                    title = "No services configured",
                    subtitle = "Configure Radarr or Sonarr to see release calendar",
                    actionText = "Open Settings",
                    actionIcon = Icons.Outlined.Settings,
                    onAction = onSettingsClick,
                    modifier = contentModifier
                )
            }
            return@Scaffold
        }
        PullToRefreshBox(
            isRefreshing = uiState.isLoading,
            onRefresh = viewModel::refresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val twoPanes = dashboardLayoutMode(
                    availableWidthDp = maxWidth.value,
                    hasVerticalSeparatingFold = LocalMediaWindowState.current.posture != MediaWindowPosture.FLAT
                ) != DashboardLayoutMode.STACKED
                val overview: LazyListScope.() -> Unit = { monthOverviewItems(uiState, viewModel) }
                val dayList: LazyListScope.() -> Unit = {
                    selectedDayItems(uiState, onMovieClick = { id ->
                        val movie = uiState.offlineMovies.find { it.id == id }
                        if (movie != null) saved = movie.savedTitle() else onMovieClick(id)
                    }, onTVShowClick = { id ->
                        val show = uiState.offlineShows.find { it.id == id }
                        if (show != null) saved = show.savedTitle() else onTVShowClick(id)
                    })
                }
                if (twoPanes) {
                    AdaptiveSupportingPaneLayout(
                        modifier = Modifier.fillMaxSize(),
                        primaryWeight = 0.55f,
                        supportingWeight = 0.45f,
                        primaryPane = { paneModifier -> CalendarPane(paneModifier, overview) },
                        supportingPane = { paneModifier -> CalendarPane(paneModifier, dayList) }
                    )
                } else {
                    CalendarPane(Modifier.fillMaxSize()) {
                        overview()
                        item(key = "calendar-divider", contentType = "divider") {
                            HorizontalDivider(
                                color = DividerColor,
                                modifier = Modifier.padding(vertical = Spacing.md)
                            )
                        }
                        dayList()
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarPane(modifier: Modifier, content: LazyListScope.() -> Unit) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(top = Spacing.xs, bottom = Spacing.xl),
        content = content
    )
}

private fun LazyListScope.monthOverviewItems(uiState: CalendarUiState, viewModel: CalendarViewModel) {
    item(key = "month-header", contentType = "month_header") {
        MonthHeader(
            month = uiState.currentMonth,
            onPrevious = viewModel::goToPreviousMonth,
            onNext = viewModel::goToNextMonth
        )
    }
    item(key = "filters", contentType = "filter_bar") {
        ReleaseRadarFilterBar(
            enabledFilters = uiState.selection.enabledFilters,
            onToggle = viewModel::toggleFilter,
            modifier = Modifier.padding(vertical = Spacing.sm)
        )
    }
    item(key = "weekdays", contentType = "weekday_headers") { WeekdayHeaders() }
    item(key = "grid", contentType = "month_grid") {
        MonthGrid(uiState = uiState, onSelect = viewModel::selectDate)
    }
    item(key = "legend", contentType = "legend") { CalendarLegend(Modifier.padding(top = Spacing.md)) }
    uiState.error?.let { message ->
        item(key = "error", contentType = "error_message") {
            LibraryWarning(message, uiState.isLoading, viewModel::refresh)
        }
    }
}

private fun LazyListScope.selectedDayItems(
    uiState: CalendarUiState,
    onMovieClick: (Int) -> Unit,
    onTVShowClick: (Int) -> Unit
) {
    item(key = "day-title", contentType = "day_title") {
        val locale = Locale.getDefault()
        val title = remember(uiState.selectedDate, locale) {
            selectedDateTitle(uiState.selectedDate, locale = locale)
        }
        Text(
            text = title,
            style = AppTypography.Headline,
            color = TextPrimary,
            modifier = Modifier
                .padding(horizontal = Spacing.md, vertical = Spacing.xs)
                .semantics { heading() }
        )
    }
    if (uiState.selectedDateEvents.isEmpty()) {
        item(key = "day-empty", contentType = "day_empty") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = Spacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                Icon(Icons.Filled.EventBusy, contentDescription = null, tint = TextMuted, modifier = Modifier.size(40.dp))
                Text("No releases scheduled", style = AppTypography.Subheadline, color = TextSecondary)
            }
        }
    } else {
        items(uiState.selectedDateEvents, key = { it.key }, contentType = { "calendar_event" }) { event ->
            CalendarEventCard(
                event = event,
                isFollowed = uiState.selection.isFollowing(event),
                modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xxs),
                onClick = { if (event.isMovie) onMovieClick(event.sourceId) else onTVShowClick(event.sourceId) }
            )
        }
    }
}

/** "Today, October 10" / "Tomorrow, October 11" / "Saturday, October 10" (localized). */
private fun selectedDateTitle(date: LocalDate, today: LocalDate = LocalDate.now(), locale: Locale = Locale.getDefault()): String {
    val monthDay = date.format(cachedCalendarFormatter("MMMMd", locale))
    return when (date) {
        today -> "Today, $monthDay"
        today.plusDays(1) -> "Tomorrow, $monthDay"
        else -> "${date.dayOfWeek.getDisplayName(TextStyle.FULL, locale)}, $monthDay"
    }
}

@Composable
private fun MonthHeader(month: YearMonth, onPrevious: () -> Unit, onNext: () -> Unit) {
    val locale = Locale.getDefault()
    val title = remember(month, locale) {
        month.atDay(1).format(cachedCalendarFormatter("MMMMyyyy", locale))
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrevious) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month", tint = Secondary)
        }
        Text(
            text = title,
            style = AppTypography.Title2,
            color = TextPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() }
        )
        IconButton(onClick = onNext) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month", tint = Secondary)
        }
    }
}

@Composable
private fun WeekdayHeaders() {
    val locale = Locale.getDefault()
    val weekdayLabels = remember(locale) {
        val firstDay = WeekFields.of(locale).firstDayOfWeek
        (0L until 7L).map { offset -> firstDay.plus(offset).getDisplayName(TextStyle.SHORT, locale) }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.xs, vertical = Spacing.xxs)
    ) {
        weekdayLabels.forEach { label ->
            Text(
                text = label,
                style = AppTypography.Caption.copy(fontWeight = FontWeight.SemiBold),
                color = TextMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MonthGrid(uiState: CalendarUiState, onSelect: (LocalDate) -> Unit) {
    val locale = Locale.getDefault()
    val firstDay = remember(locale) { WeekFields.of(locale).firstDayOfWeek }
    val days = remember(uiState.currentMonth, firstDay) { calendarGridDays(uiState.currentMonth, firstDay) }
    val weeks = remember(days) { days.chunked(7) }
    val today = remember { LocalDate.now() }
    val accessibilityLabels = remember(days, locale) {
        val formatter = cachedCalendarFormatter("EEEEMMMMd", locale)
        days.associateWith { it.format(formatter) }
    }
    Column(
        modifier = Modifier.padding(horizontal = Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xxs)
    ) {
        weeks.forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { date ->
                    CalendarDayCell(
                        day = date.dayOfMonth,
                        isToday = date == today,
                        isSelected = date == uiState.selectedDate,
                        movieCount = uiState.movieCount(date),
                        tvCount = uiState.tvCount(date),
                        isCurrentMonth = YearMonth.from(date) == uiState.currentMonth,
                        accessibilityLabel = accessibilityLabels[date].orEmpty(),
                        onClick = { onSelect(date) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
