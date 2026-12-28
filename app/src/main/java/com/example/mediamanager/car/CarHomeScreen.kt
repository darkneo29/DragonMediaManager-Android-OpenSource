package com.example.mediamanager.car

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.example.mediamanager.data.local.datastore.ApiSettings
import com.example.mediamanager.domain.model.QueueStatus
import com.example.mediamanager.domain.model.ServerStatus
import com.example.mediamanager.util.Resource
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

internal class CarHomeScreen(
    carContext: CarContext,
    private val dependencies: CarAppDependencies
) : Screen(carContext) {

    private var state = HomeState(isLoading = true)
    private var refreshJob: Job? = null

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onResume(owner: LifecycleOwner) {
                refresh()
            }
        })
    }

    override fun onGetTemplate(): Template {
        val builder = ListTemplate.Builder()
            .setTitle("Dragon Media")
            .setHeaderAction(Action.APP_ICON)

        if (state.isLoading && state.settings == null) return builder.setLoading(true).build()

        val settings = state.settings ?: ApiSettings()
        val movieReadiness = settings.addReadiness(CarMediaType.MOVIE)
        val showReadiness = settings.addReadiness(CarMediaType.TV_SHOW)
        val items = ItemList.Builder()
            .addItem(addRow(CarMediaType.MOVIE, movieReadiness))
            .addItem(addRow(CarMediaType.TV_SHOW, showReadiness))
            .addItem(
                Row.Builder()
                    .setTitle("Downloads")
                    .addText(state.downloadSummary)
                    .setBrowsable(true)
                    .setOnClickListener {
                        if (settings.isSabnzbdConfigured) {
                            screenManager.push(CarDownloadsScreen(carContext, dependencies.sabnzbdRepository))
                        } else {
                            showSetup("Downloads", "Configure SABnzbd in Settings on your phone.")
                        }
                    }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle("Server")
                    .addText(state.serverSummary)
                    .setBrowsable(true)
                    .setOnClickListener {
                        if (settings.isUnraidConfigured) {
                            screenManager.push(CarServerScreen(carContext, dependencies.unraidRepository))
                        } else {
                            showSetup("Server", "Configure Unraid in Settings on your phone.")
                        }
                    }
                    .build()
            )
            .build()

        return builder.setSingleList(items).build()
    }

    private fun addRow(mediaType: CarMediaType, readiness: CarAddReadiness): Row {
        return Row.Builder()
            .setTitle("Add ${mediaType.displayName}")
            .addText(readiness.description)
            .setBrowsable(true)
            .setOnClickListener {
                if (readiness.isReady) {
                    screenManager.push(CarMediaSearchScreen(carContext, mediaType, dependencies))
                } else {
                    showSetup("Add ${mediaType.displayName}", readiness.setupMessage)
                }
            }
            .build()
    }

    private fun showSetup(title: String, message: String) {
        screenManager.push(CarMessageScreen(carContext, title, message))
    }

    private fun refresh() {
        refreshJob?.cancel()
        if (state.settings == null) {
            state = state.copy(isLoading = true)
            invalidate()
        }
        refreshJob = lifecycleScope.launch {
            val settings = dependencies.settingsRepository.getCurrentSettings()
            val status = coroutineScope {
                val queue = async {
                    if (settings.isSabnzbdConfigured) {
                        withTimeoutOrNull(STATUS_TIMEOUT_MS) { dependencies.sabnzbdRepository.getQueue() }
                    } else null
                }
                val server = async {
                    if (settings.isUnraidConfigured) {
                        withTimeoutOrNull(STATUS_TIMEOUT_MS) { dependencies.unraidRepository.getFullServerStatus() }
                    } else null
                }
                queue.await() to server.await()
            }

            state = HomeState(
                isLoading = false,
                settings = settings,
                downloadSummary = status.first.toDownloadSummary(settings),
                serverSummary = status.second.toServerSummary(settings)
            )
            invalidate()
        }
    }

    private data class HomeState(
        val isLoading: Boolean,
        val settings: ApiSettings? = null,
        val downloadSummary: String = "Loading status…",
        val serverSummary: String = "Loading status…"
    )

    companion object {
        private const val STATUS_TIMEOUT_MS = 8_000L
    }
}

internal class CarMessageScreen(
    carContext: CarContext,
    private val title: String,
    private val message: String
) : Screen(carContext) {
    override fun onGetTemplate(): Template = MessageTemplate.Builder(message)
        .setTitle(title.ifBlank { "Notice" })
        .setHeaderAction(Action.BACK)
        .build()
}

private fun Resource<QueueStatus>?.toDownloadSummary(settings: ApiSettings): String {
    if (!settings.isSabnzbdConfigured) return "Set up SABnzbd on your phone"
    val queue = (this as? Resource.Success)?.data
    if (queue != null) {
        val state = if (queue.isPaused) "Paused" else "Running"
        val count = queue.downloads.size
        return "$state · $count ${if (count == 1) "item" else "items"} · ${queue.speed.ifBlank { "0 B/s" }}"
    }
    return (this as? Resource.Error)?.message ?: "Status unavailable"
}

private fun Resource<ServerStatus>?.toServerSummary(settings: ApiSettings): String {
    if (!settings.isUnraidConfigured) return "Set up Unraid on your phone"
    val status = (this as? Resource.Success)?.data
    if (status != null) {
        val hostname = status.systemInfo?.hostname?.takeIf { it.isNotBlank() } ?: "Unraid"
        val array = status.array?.state?.name?.lowercase()?.replaceFirstChar { it.titlecase() } ?: "Unknown"
        return "$hostname · Array $array · ${status.containers.count { it.state.name == "RUNNING" }} containers running"
    }
    return (this as? Resource.Error)?.message ?: "Status unavailable"
}
