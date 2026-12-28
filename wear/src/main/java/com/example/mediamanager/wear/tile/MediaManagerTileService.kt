package com.example.mediamanager.wear.tile

import androidx.concurrent.futures.CallbackToFutureAdapter
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.LayoutElementBuilders.Column
import androidx.wear.protolayout.ResourceBuilders.Resources
import androidx.wear.protolayout.TimelineBuilders.Timeline
import androidx.wear.protolayout.material3.Typography.BODY_LARGE
import androidx.wear.protolayout.material3.Typography.BODY_MEDIUM
import androidx.wear.protolayout.material3.materialScope
import androidx.wear.protolayout.material3.primaryLayout
import androidx.wear.protolayout.material3.text
import androidx.wear.protolayout.material3.textButton
import androidx.wear.protolayout.modifiers.clickable
import androidx.wear.protolayout.types.layoutString
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.RequestBuilders.ResourcesRequest
import androidx.wear.tiles.TileBuilders.Tile
import androidx.wear.tiles.TileService
import com.example.mediamanager.wear.MainActivity
import com.example.mediamanager.wear.data.repository.WearSettings
import com.example.mediamanager.wear.data.repository.WearSettingsRepository
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.AndroidEntryPoint
import com.example.mediamanager.wear.data.dashboard.WearDashboardMapper
import com.example.mediamanager.wear.data.dashboard.WearDashboardRepository
import com.example.mediamanager.wear.data.dashboard.WearDashboardSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import javax.inject.Inject

@AndroidEntryPoint
class MediaManagerTileService : TileService() {

    @Inject
    lateinit var settingsRepository: WearSettingsRepository

    @Inject
    lateinit var dashboardRepository: WearDashboardRepository

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<Tile?> =
        CallbackToFutureAdapter.getFuture { completer ->
            val job = serviceScope.launch(Dispatchers.IO) {
                try {
                    val settings = withTimeoutOrNull(1500) { settingsRepository.settings.first() }
                        ?: WearSettings()
                    if (settings.isConfigured) {
                        withTimeoutOrNull(TILE_REFRESH_TIMEOUT_MS) {
                            dashboardRepository.refreshIfStale(TILE_SNAPSHOT_MAX_AGE_MS)
                        }
                    }
                    val lines = tileLines(settings, dashboardRepository.snapshot.value)
                    completer.set(buildTile(requestParams, lines))
                } catch (e: CancellationException) {
                    completer.setCancelled()
                    throw e
                } catch (e: Exception) {
                    try {
                        completer.set(buildTile(requestParams, listOf("Media Manager", "Tap to open")))
                    } catch (_: Exception) {
                        completer.setException(e)
                    }
                }
            }
            completer.addCancellationListener({ job.cancel() }, Runnable::run)
            "MediaManagerTileService.onTileRequest"
        }

    private fun tileLines(settings: WearSettings, snapshot: WearDashboardSnapshot): List<String> {
        if (!settings.isConfigured) return listOf("Open phone setup", "Settings sync from phone")
        val hasSnapshot = snapshot.generatedAtMillis != null
        val downloadLine = when {
            !settings.isSabnzbdConfigured -> null
            !hasSnapshot -> "Downloads: --"
            else -> {
                val downloads = snapshot.downloads
                val speed = if (downloads.activeCount > 0 && !downloads.isPaused) {
                    " · ${WearDashboardMapper.formatBytesPerSecond(downloads.speedBytesPerSecond)}"
                } else ""
                "Downloads: ${downloads.statusText}$speed"
            }
        }
        val upcomingLine = when {
            !settings.isRadarrConfigured && !settings.isSonarrConfigured -> null
            !hasSnapshot -> "Upcoming: --"
            else -> snapshot.upcoming.firstOrNull()?.let {
                "${WearDashboardMapper.relativeDateText(it.date, LocalDate.now())}: ${it.title}"
            } ?: "Nothing upcoming"
        }
        val fallbackLine = when {
            settings.isRadarrConfigured && settings.isSonarrConfigured -> "Movies and TV ready"
            settings.isRadarrConfigured -> "Movies ready"
            settings.isSonarrConfigured -> "TV ready"
            settings.isBazarrConfigured -> "Subtitles ready"
            else -> "Downloads ready"
        }
        return listOfNotNull(downloadLine, upcomingLine).ifEmpty { listOf(fallbackLine) }
    }

    private fun buildTile(requestParams: RequestBuilders.TileRequest, lines: List<String>): Tile =
        Tile.Builder()
            .setResourcesVersion(RESOURCES_VERSION)
            .setFreshnessIntervalMillis(FRESHNESS_INTERVAL_MILLIS)
            .setTileTimeline(
                Timeline.fromLayoutElement(
                    materialScope(this, requestParams.deviceConfiguration) {
                        primaryLayout(
                            titleSlot = {
                                text("Media".layoutString, typography = BODY_MEDIUM)
                            },
                            mainSlot = {
                                val column = Column.Builder()
                                lines.forEachIndexed { index, line ->
                                    column.addContent(
                                        text(
                                            line.layoutString,
                                            typography = if (index == 0) BODY_LARGE else BODY_MEDIUM,
                                            maxLines = 2
                                        )
                                    )
                                }
                                column.build()
                            },
                            bottomSlot = {
                                textButton(
                                    labelContent = { text("Open".layoutString) },
                                    onClick = clickable(openAppAction())
                                )
                            }
                        )
                    }
                )
            )
            .build()

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onTileResourcesRequest(requestParams: ResourcesRequest): ListenableFuture<Resources> {
        return resolvedFuture(Resources.Builder().setVersion(RESOURCES_VERSION).build())
    }

    private fun <T> resolvedFuture(value: T): ListenableFuture<T> {
        return CallbackToFutureAdapter.getFuture { completer ->
            completer.set(value)
            "MediaManagerTileService.resolvedFuture"
        }
    }

    private fun openAppAction(): ActionBuilders.LaunchAction {
        val activity = ActionBuilders.AndroidActivity.Builder()
            .setPackageName(packageName)
            .setClassName(MainActivity::class.java.name)
            .build()
        return ActionBuilders.LaunchAction.Builder()
            .setAndroidActivity(activity)
            .build()
    }

    companion object {
        private const val RESOURCES_VERSION = "1"
        private const val FRESHNESS_INTERVAL_MILLIS = 15 * 60 * 1000L
        private const val TILE_REFRESH_TIMEOUT_MS = 8_000L
        private const val TILE_SNAPSHOT_MAX_AGE_MS = 5 * 60 * 1000L
    }
}
