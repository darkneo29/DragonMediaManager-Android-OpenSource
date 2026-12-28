package com.example.mediamanager.car

import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.lifecycle.lifecycleScope
import com.example.mediamanager.data.repository.SabnzbdRepository
import com.example.mediamanager.data.repository.UnraidRepository
import com.example.mediamanager.domain.model.Download
import com.example.mediamanager.domain.model.QueueStatus
import com.example.mediamanager.domain.model.ServerStatus
import com.example.mediamanager.util.Resource
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

internal class CarDownloadsScreen(
    carContext: CarContext,
    private val repository: SabnzbdRepository
) : Screen(carContext) {

    private var state = DownloadsState(isLoading = true)
    private var refreshJob: Job? = null

    init {
        refresh()
    }

    override fun onGetTemplate(): Template {
        val builder = ListTemplate.Builder()
            .setTitle("Downloads")
            .setHeaderAction(Action.BACK)

        val queue = state.queue
        if (state.isLoading && queue == null) return builder.setLoading(true).build()

        val items = ItemList.Builder()
        if (queue == null) {
            items.addItem(
                Row.Builder()
                    .setTitle("Downloads unavailable")
                    .addText(state.error ?: "Tap to try again")
                    .setOnClickListener(::refresh)
                    .build()
            )
        } else {
            val status = if (queue.isPaused) "Paused" else "Running"
            items.addItem(
                Row.Builder()
                    .setTitle("Queue $status")
                    .addText("${queue.downloads.size} items · ${queue.speed.ifBlank { "0 B/s" }} · ${queue.timeLeft.ifBlank { "No ETA" }}")
                    .setOnClickListener(::refresh)
                    .build()
            )
            queue.downloads.take(MAX_DOWNLOAD_ROWS).forEach { items.addItem(it.toCarRow()) }

            if (!state.isActionRunning) {
                val queueAction = Action.Builder()
                    .setTitle(if (queue.isPaused) "Resume" else "Pause")
                    .setOnClickListener { setQueuePaused(!queue.isPaused) }
                    .build()
                builder.setActionStrip(ActionStrip.Builder().addAction(queueAction).build())
            }
        }

        return builder.setSingleList(items.build()).build()
    }

    private fun refresh() {
        refreshJob?.cancel()
        state = state.copy(isLoading = true, error = null)
        invalidate()
        refreshJob = lifecycleScope.launch {
            fetchQueue()
        }
    }

    private suspend fun fetchQueue() {
        val response = withTimeoutOrNull(STATUS_TIMEOUT_MS) { repository.getQueue() }
        state = when (response) {
            is Resource.Success -> state.copy(
                isLoading = false,
                queue = response.data,
                error = null
            )
            is Resource.Error -> state.copy(
                isLoading = false,
                queue = null,
                error = response.message ?: "Could not load the queue"
            )
            else -> state.copy(
                isLoading = false,
                queue = null,
                error = "The queue request timed out"
            )
        }
        invalidate()
    }

    private fun setQueuePaused(paused: Boolean) {
        if (state.isActionRunning) return
        refreshJob?.cancel()
        state = state.copy(isActionRunning = true)
        invalidate()
        lifecycleScope.launch {
            try {
                val response = withTimeoutOrNull(STATUS_TIMEOUT_MS) {
                    if (paused) repository.pauseQueue() else repository.resumeQueue()
                }
                val succeeded = response is Resource.Success
                CarToast.makeText(
                    carContext,
                    if (succeeded) "Queue ${if (paused) "paused" else "resumed"}" else "Queue action failed",
                    CarToast.LENGTH_SHORT
                ).show()
                fetchQueue()
            } finally {
                state = state.copy(isActionRunning = false)
                invalidate()
            }
        }
    }

    private data class DownloadsState(
        val isLoading: Boolean = false,
        val isActionRunning: Boolean = false,
        val queue: QueueStatus? = null,
        val error: String? = null
    )

    companion object {
        private const val STATUS_TIMEOUT_MS = 10_000L
        private const val MAX_DOWNLOAD_ROWS = 4
    }
}

internal class CarServerScreen(
    carContext: CarContext,
    private val repository: UnraidRepository
) : Screen(carContext) {

    private var state = ServerState(isLoading = true)
    private var refreshJob: Job? = null

    init {
        refresh()
    }

    override fun onGetTemplate(): Template {
        val builder = ListTemplate.Builder()
            .setTitle("Server")
            .setHeaderAction(Action.BACK)

        val server = state.server
        if (state.isLoading && server == null) return builder.setLoading(true).build()

        val items = ItemList.Builder()
        if (server == null) {
            items.addItem(
                Row.Builder()
                    .setTitle("Server unavailable")
                    .addText(state.error ?: "Tap to try again")
                    .setOnClickListener(::refresh)
                    .build()
            )
        } else {
            val info = server.systemInfo
            items.addItem(
                Row.Builder()
                    .setTitle(info?.hostname?.ifBlank { "Unraid" } ?: "Unraid")
                    .addText("Online · ${info?.uptimeFormatted?.let { "Uptime $it" } ?: "Status available"}")
                    .setOnClickListener(::refresh)
                    .build()
            )
            server.array?.let { array ->
                items.addItem(
                    Row.Builder()
                        .setTitle("Array ${array.state.name.lowercase().replaceFirstChar { it.titlecase() }}")
                        .addText("${array.usedPercent}% used · ${if (array.isParityValid) "Parity valid" else array.parityStatus}")
                        .build()
                )
            }
            server.containers.take(MAX_CONTAINER_ROWS).forEach { container ->
                items.addItem(
                    Row.Builder()
                        .setTitle(container.name.ifBlank { "Unnamed" })
                        .addText(container.state.name.lowercase().replaceFirstChar { it.titlecase() })
                        .build()
                )
            }
        }

        return builder.setSingleList(items.build()).build()
    }

    private fun refresh() {
        refreshJob?.cancel()
        state = state.copy(isLoading = true, error = null)
        invalidate()
        refreshJob = lifecycleScope.launch {
            val response = withTimeoutOrNull(STATUS_TIMEOUT_MS) { repository.getFullServerStatus() }
            state = when (response) {
                is Resource.Success -> ServerState(server = response.data)
                is Resource.Error -> ServerState(error = response.message ?: "Could not load server status")
                else -> ServerState(error = "The server request timed out")
            }
            invalidate()
        }
    }

    private data class ServerState(
        val isLoading: Boolean = false,
        val server: ServerStatus? = null,
        val error: String? = null
    )

    companion object {
        private const val STATUS_TIMEOUT_MS = 10_000L
        private const val MAX_CONTAINER_ROWS = 3
    }
}

private fun Download.toCarRow(): Row {
    val detail = buildList {
        add("${progress.toInt().coerceIn(0, 100)}%")
        eta.takeIf { it.isNotBlank() }?.let(::add)
        speed.takeIf { it.isNotBlank() }?.let(::add)
    }.joinToString(" · ")
    return Row.Builder()
        .setTitle(name.ifBlank { "Unnamed" })
        .addText(detail)
        .build()
}
