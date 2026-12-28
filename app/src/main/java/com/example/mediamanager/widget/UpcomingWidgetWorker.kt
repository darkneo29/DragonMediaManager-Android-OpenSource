package com.example.mediamanager.widget

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.mediamanager.data.repository.RadarrRepository
import com.example.mediamanager.data.repository.SettingsRepository
import com.example.mediamanager.data.repository.SonarrRepository
import com.example.mediamanager.util.Resource
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@EntryPoint
@InstallIn(SingletonComponent::class)
interface UpcomingWidgetEntryPoint {
    fun settingsRepository(): SettingsRepository
    fun radarrRepository(): RadarrRepository
    fun sonarrRepository(): SonarrRepository
}

/** Fetches the next 30 days of Radarr + Sonarr calendar entries and pushes them to the widgets. */
class UpcomingWidgetWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val entryPoint = EntryPointAccessors.fromApplication(
                applicationContext,
                UpcomingWidgetEntryPoint::class.java
            )
            val settings = entryPoint.settingsRepository().getCurrentSettings()
            val configured = settings.isRadarrConfigured || settings.isSonarrConfigured
            if (!configured) {
                UpcomingWidgetStore.publish(applicationContext, UpcomingWidgetSnapshot(false, emptyList()))
                return Result.success()
            }

            val today = LocalDate.now()
            // Start one day early so UTC+ timezones do not drop today's releases returned as UTC midnight.
            val start = today.minusDays(1).format(DateTimeFormatter.ISO_LOCAL_DATE)
            val end = today.plusDays(UpcomingWidgetBuilder.WINDOW_DAYS + 1).format(DateTimeFormatter.ISO_LOCAL_DATE)

            val previousSnapshot = UpcomingWidgetStore.readGlobal(applicationContext)
            val (radarrResult, sonarrResult) = coroutineScope {
                val moviesDeferred = if (settings.isRadarrConfigured) {
                    async { entryPoint.radarrRepository().getCalendarMovies(start, end) }
                } else null
                val episodesDeferred = if (settings.isSonarrConfigured) {
                    async { entryPoint.sonarrRepository().getCalendarEpisodes(start, end) }
                } else null
                moviesDeferred?.await() to episodesDeferred?.await()
            }

            val radarrFailed = settings.isRadarrConfigured && radarrResult !is Resource.Success
            val sonarrFailed = settings.isSonarrConfigured && sonarrResult !is Resource.Success
            val failures = listOf(radarrFailed, sonarrFailed).count { it }
            val expected = listOf(settings.isRadarrConfigured, settings.isSonarrConfigured).count { it }
            if (failures == expected) {
                // Everything failed (likely offline): keep the previous snapshot and retry later.
                return if (runAttemptCount < 2) Result.retry() else Result.success()
            }

            val movieEvents = when {
                !settings.isRadarrConfigured -> emptyList()
                radarrFailed -> UpcomingWidgetBuilder.retainPreviousEvents(previousSnapshot, isMovie = true, today = today)
                else -> UpcomingWidgetBuilder.buildMovies(
                    (radarrResult as Resource.Success).data.orEmpty(),
                    today
                )
            }
            val episodeEvents = when {
                !settings.isSonarrConfigured -> emptyList()
                sonarrFailed -> UpcomingWidgetBuilder.retainPreviousEvents(previousSnapshot, isMovie = false, today = today)
                else -> UpcomingWidgetBuilder.buildEpisodes(
                    (sonarrResult as Resource.Success).data.orEmpty(),
                    today
                )
            }

            val events = UpcomingWidgetBuilder.merge(movieEvents, episodeEvents)
            UpcomingWidgetStore.publish(applicationContext, UpcomingWidgetSnapshot(true, events))
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val PERIODIC_WORK_NAME = "upcoming-widget-refresh"
        const val ONE_TIME_WORK_NAME = "upcoming-widget-refresh-now"
    }
}
