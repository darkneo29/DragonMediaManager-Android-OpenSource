package com.example.mediamanager.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.work.ExistingWorkPolicy
import com.example.mediamanager.MainActivity
import com.example.mediamanager.R
import java.time.LocalDate

/** Accent colours from iOS `WidgetColors`. */
private val MovieAccent = Color(0xFF9966FF)
private val TvAccent = Color(0xFF00CCF2)

private val WidgetColors = ColorProviders(
    light = darkColorScheme(
        primary = MovieAccent,
        secondary = TvAccent,
        background = Color(0xFF0B0E1A),
        surface = Color(0xFF0B0E1A),
        surfaceVariant = Color(0xFF1A1F33),
        onSurface = Color(0xFFF5F5FA),
        onSurfaceVariant = Color(0xFFA0A4B8)
    ),
    dark = darkColorScheme(
        primary = MovieAccent,
        secondary = TvAccent,
        background = Color(0xFF0B0E1A),
        surface = Color(0xFF0B0E1A),
        surfaceVariant = Color(0xFF1A1F33),
        onSurface = Color(0xFFF5F5FA),
        onSurfaceVariant = Color(0xFFA0A4B8)
    )
)

/** "Upcoming Releases" home-screen widget, matching the iOS `UpcomingWidget`. */
class UpcomingWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Responsive(setOf(SMALL, MEDIUM, LARGE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val seed = UpcomingWidgetStore.readGlobal(context)
        if (seed == null) WidgetUpdater.requestRefresh(context, ExistingWorkPolicy.KEEP)

        provideContent {
            val prefs = currentState<Preferences>()
            val snapshot = UpcomingWidgetSnapshot.fromJson(prefs[UpcomingWidgetStore.SnapshotKey]) ?: seed
            val filter = UpcomingWidgetFilter.fromName(prefs[UpcomingWidgetStore.FilterKey])
            GlanceTheme(colors = WidgetColors) {
                WidgetContent(snapshot, filter)
            }
        }
    }

    companion object {
        val SMALL = DpSize(110.dp, 110.dp)
        val MEDIUM = DpSize(250.dp, 110.dp)
        val LARGE = DpSize(250.dp, 250.dp)
    }
}

@Composable
private fun WidgetContent(snapshot: UpcomingWidgetSnapshot?, filter: UpcomingWidgetFilter) {
    val size = LocalSize.current
    val today = LocalDate.now()
    val events = snapshot?.let { filter.apply(it.upcoming(today)) }.orEmpty()
    val family = when {
        size.width < 200.dp -> Family.SMALL
        size.height < 200.dp -> Family.MEDIUM
        else -> Family.LARGE
    }

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .cornerRadius(20.dp)
            .background(GlanceTheme.colors.surface)
            .clickable(openApp(LocalContext.current, null)),
        contentAlignment = Alignment.TopStart
    ) {
        when {
            snapshot == null -> StatusView(family, R.drawable.ic_widget_calendar_check, "Loading…", "Fetching upcoming releases")
            !snapshot.isConfigured -> NotConfigured(family)
            events.isEmpty() -> Empty(family)
            family == Family.SMALL -> SmallEvent(events.first(), today)
            family == Family.MEDIUM -> MediumEvents(events.take(2), today)
            else -> LargeEvents(events, today)
        }
    }
}

private enum class Family { SMALL, MEDIUM, LARGE }

private fun accent(isMovie: Boolean) = ColorProvider(if (isMovie) MovieAccent else TvAccent)
private fun icon(isMovie: Boolean) = if (isMovie) R.drawable.ic_widget_movie else R.drawable.ic_widget_tv

private fun openApp(context: Context, deepLink: String?): Action {
    val intent = if (deepLink != null) {
        Intent(Intent.ACTION_VIEW, Uri.parse(deepLink)).setPackage(context.packageName)
    } else {
        Intent(context, MainActivity::class.java)
    }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    return actionStartActivity(intent)
}

@Composable
private fun TypeLabel(event: UpcomingWidgetEvent, iconSize: Int, textSize: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(
            provider = ImageProvider(icon(event.isMovie)),
            contentDescription = null,
            modifier = GlanceModifier.size(iconSize.dp),
            colorFilter = ColorFilter.tint(accent(event.isMovie))
        )
        Spacer(GlanceModifier.width(4.dp))
        Text(
            text = if (event.isMovie) "Movie" else "TV",
            style = TextStyle(color = accent(event.isMovie), fontSize = textSize.sp, fontWeight = FontWeight.Bold)
        )
    }
}

@Composable
private fun SmallEvent(event: UpcomingWidgetEvent, today: LocalDate) {
    val context = LocalContext.current
    Column(
        modifier = GlanceModifier.fillMaxSize().padding(14.dp).clickable(openApp(context, event.deepLink))
    ) {
        TypeLabel(event, iconSize = 12, textSize = 11)
        Spacer(GlanceModifier.defaultWeight())
        Text(
            text = event.title,
            maxLines = 2,
            style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        )
        Text(
            text = event.displayText(today),
            style = TextStyle(color = accent(event.isMovie), fontSize = 14.sp, fontWeight = FontWeight.Bold)
        )
    }
}

@Composable
private fun MediumEvents(events: List<UpcomingWidgetEvent>, today: LocalDate) {
    val context = LocalContext.current
    Row(modifier = GlanceModifier.fillMaxSize().padding(12.dp)) {
        events.forEachIndexed { index, event ->
            if (index > 0) Spacer(GlanceModifier.width(12.dp))
            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .fillMaxHeight()
                    .cornerRadius(12.dp)
                    .background(GlanceTheme.colors.surfaceVariant)
                    .padding(12.dp)
                    .clickable(openApp(context, event.deepLink))
            ) {
                TypeLabel(event, iconSize = 10, textSize = 10)
                Spacer(GlanceModifier.defaultWeight())
                Text(
                    text = event.title,
                    maxLines = 2,
                    style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                )
                Text(
                    text = event.displayText(today),
                    style = TextStyle(color = accent(event.isMovie), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                )
            }
        }
        if (events.size < 2) {
            Spacer(GlanceModifier.width(12.dp))
            Spacer(GlanceModifier.defaultWeight())
        }
    }
}

@Composable
private fun LargeEvents(events: List<UpcomingWidgetEvent>, today: LocalDate) {
    val context = LocalContext.current
    val movieCount = events.count { it.isMovie }
    val tvCount = events.size - movieCount
    Column(modifier = GlanceModifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 14.dp)) {
        Row(
            modifier = GlanceModifier.fillMaxWidth().padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Upcoming Releases",
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 17.sp, fontWeight = FontWeight.Bold),
                modifier = GlanceModifier.defaultWeight()
            )
            if (movieCount > 0) CountBadge(MovieAccent, movieCount)
            if (movieCount > 0 && tvCount > 0) Spacer(GlanceModifier.width(10.dp))
            if (tvCount > 0) CountBadge(TvAccent, tvCount)
        }
        Spacer(GlanceModifier.height(10.dp))
        events.take(6).forEach { event ->
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .cornerRadius(8.dp)
                    .background(GlanceTheme.colors.surfaceVariant)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .clickable(openApp(context, event.deepLink)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = GlanceModifier
                        .width(4.dp)
                        .height(18.dp)
                        .cornerRadius(3.dp)
                        .background(accent(event.isMovie))
                ) {}
                Spacer(GlanceModifier.width(10.dp))
                Image(
                    provider = ImageProvider(icon(event.isMovie)),
                    contentDescription = if (event.isMovie) "Movie" else "TV",
                    modifier = GlanceModifier.size(14.dp),
                    colorFilter = ColorFilter.tint(accent(event.isMovie))
                )
                Spacer(GlanceModifier.width(10.dp))
                Text(
                    text = event.title,
                    maxLines = 1,
                    style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium),
                    modifier = GlanceModifier.defaultWeight()
                )
                Spacer(GlanceModifier.width(8.dp))
                Text(
                    text = event.displayText(today),
                    style = TextStyle(color = accent(event.isMovie), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                )
            }
            Spacer(GlanceModifier.height(8.dp))
        }
    }
}

@Composable
private fun CountBadge(color: Color, count: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = GlanceModifier.size(8.dp).cornerRadius(4.dp).background(ColorProvider(color))) {}
        Spacer(GlanceModifier.width(4.dp))
        Text(
            text = "$count",
            style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        )
    }
}

@Composable
private fun Empty(family: Family) {
    when (family) {
        Family.SMALL -> StatusView(family, R.drawable.ic_widget_calendar_check, "All caught up!", null)
        Family.MEDIUM -> StatusView(family, R.drawable.ic_widget_calendar_check, "All caught up!", "No releases in the next 30 days")
        Family.LARGE -> StatusView(
            family,
            R.drawable.ic_widget_calendar_check,
            "All caught up!",
            "No releases scheduled in the next 30 days.\nYour library is up to date."
        )
    }
}

@Composable
private fun NotConfigured(family: Family) {
    when (family) {
        Family.SMALL -> StatusView(family, R.drawable.ic_widget_settings, null, "Open app to configure")
        Family.MEDIUM -> StatusView(family, R.drawable.ic_widget_settings, "Setup Required", "Open Dragon Media Manager to configure")
        Family.LARGE -> StatusView(
            family,
            R.drawable.ic_widget_settings,
            "Setup Required",
            "Open Dragon Media Manager\nand configure Radarr or Sonarr\nto see upcoming releases."
        )
    }
}

@Composable
private fun StatusView(family: Family, iconRes: Int, title: String?, message: String?) {
    val muted = GlanceTheme.colors.onSurfaceVariant
    if (family == Family.MEDIUM) {
        Row(
            modifier = GlanceModifier.fillMaxSize().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(ImageProvider(iconRes), null, GlanceModifier.size(32.dp), colorFilter = ColorFilter.tint(muted))
            Spacer(GlanceModifier.width(12.dp))
            Column {
                title?.let {
                    Text(it, style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold))
                }
                message?.let { Text(it, style = TextStyle(color = muted, fontSize = 12.sp)) }
            }
        }
        return
    }
    val large = family == Family.LARGE
    Column(
        modifier = GlanceModifier.fillMaxSize().padding(if (large) 20.dp else 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            ImageProvider(iconRes),
            null,
            GlanceModifier.size(if (large) 48.dp else 26.dp),
            colorFilter = ColorFilter.tint(muted)
        )
        Spacer(GlanceModifier.height(if (large) 12.dp else 8.dp))
        title?.let {
            Text(
                it,
                style = TextStyle(
                    color = if (large) GlanceTheme.colors.onSurface else muted,
                    fontSize = if (large) 16.sp else 12.sp,
                    fontWeight = if (large) FontWeight.Bold else FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
            )
        }
        message?.let {
            Text(
                it,
                style = TextStyle(color = muted, fontSize = if (large) 12.sp else 10.sp, textAlign = TextAlign.Center)
            )
        }
    }
}
