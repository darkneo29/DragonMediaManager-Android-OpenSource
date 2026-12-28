package com.example.mediamanager.data.repository

import com.example.mediamanager.data.remote.api.UnraidConnection
import com.example.mediamanager.data.remote.api.UnraidException
import com.example.mediamanager.data.remote.api.UnraidGraphQLClient
import com.example.mediamanager.data.remote.api.UnraidQueries
import com.example.mediamanager.data.remote.dto.UnraidStatsResponse
import com.example.mediamanager.domain.mapper.UnraidSectionParser
import com.example.mediamanager.domain.model.UnraidContainerStats
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.utf8Size
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

/**
 * `graphql-transport-ws` protocol handling for the Docker stats subscription
 * (port of iOS `UnraidContainerStatsStream.swift`). Pure so it can be unit tested.
 */
object UnraidStatsProtocol {
    const val SUBSCRIPTION_ID = "container-stats"
    const val MAX_FRAME_BYTES = 131_072

    sealed interface Step {
        /** Send [text] and mark the subscription as active when [subscribed]. */
        data class Send(val text: String, val subscribed: Boolean) : Step
        data class Value(val stats: UnraidContainerStats) : Step
        data object Ignore : Step
        data object Complete : Step
    }

    /** Unraid's authentication guard reads headers directly from connectionParams. */
    fun connectionInit(gson: Gson, apiKey: String): String = gson.toJson(
        JsonObject().apply {
            addProperty("type", "connection_init")
            add("payload", JsonObject().apply { addProperty("x-api-key", apiKey) })
        }
    )

    fun subscribe(gson: Gson): String = gson.toJson(
        JsonObject().apply {
            addProperty("id", SUBSCRIPTION_ID)
            addProperty("type", "subscribe")
            add("payload", JsonObject().apply { addProperty("query", UnraidQueries.STATS) })
        }
    )

    fun complete(gson: Gson): String = gson.toJson(
        JsonObject().apply {
            addProperty("id", SUBSCRIPTION_ID)
            addProperty("type", "complete")
        }
    )

    /** Interprets one server frame. Throws [UnraidException] for protocol or GraphQL errors. */
    fun process(gson: Gson, text: String, subscribed: Boolean, containerId: String): Step {
        if (text.utf8Size() > MAX_FRAME_BYTES) throw UnraidException.InvalidResponse()
        val frame = runCatching { JsonParser.parseString(text) }.getOrNull()
            ?.takeIf { it.isJsonObject }?.asJsonObject ?: throw UnraidException.InvalidResponse()
        val type = frame.get("type")?.takeIf { it.isJsonPrimitive }?.asString ?: throw UnraidException.InvalidResponse()
        return when (type) {
            "connection_ack" -> if (subscribed) Step.Ignore else Step.Send(subscribe(gson), subscribed = true)
            "ping" -> {
                val pong = JsonObject().apply {
                    addProperty("type", "pong")
                    frame.get("payload")?.let { add("payload", it) }
                }
                Step.Send(gson.toJson(pong), subscribed)
            }
            "next" -> {
                if (frame.get("id")?.takeIf { it.isJsonPrimitive }?.asString != SUBSCRIPTION_ID) return Step.Ignore
                val payload = frame.get("payload")?.takeIf { it.isJsonObject }?.asJsonObject
                    ?: throw UnraidException.InvalidResponse()
                UnraidGraphQLClient.graphQLErrors(payload)?.let { throw UnraidException.GraphQL(it) }
                val data = payload.get("data")?.takeIf { it.isJsonObject } ?: throw UnraidException.NoData()
                val dto = runCatching { gson.fromJson(data, UnraidStatsResponse::class.java) }.getOrNull()
                    ?.dockerContainerStats ?: throw UnraidException.NoData()
                val stats = UnraidSectionParser.stats(dto)
                if (UnraidSectionParser.sameContainer(stats.id, containerId)) Step.Value(stats) else Step.Ignore
            }
            "error" -> {
                val errors = frame.get("payload")?.takeIf { it.isJsonArray }?.asJsonArray
                    ?: throw UnraidException.InvalidResponse()
                val wrapper = JsonObject().apply { add("errors", errors) }
                throw UnraidException.GraphQL(UnraidGraphQLClient.graphQLErrors(wrapper) ?: "Subscription error")
            }
            "complete" -> Step.Complete
            else -> Step.Ignore
        }
    }
}

/** Opens the websocket and emits stats for one container until cancelled or the server completes. */
internal fun containerStatsFlow(
    okHttpClient: OkHttpClient,
    gson: Gson,
    connection: UnraidConnection,
    containerId: String
): Flow<UnraidContainerStats> = flow {
    val events = Channel<SocketEvent>(capacity = 64, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    // OkHttp maps ws/wss to http/https; the GraphQL URL is used as-is.
    val request = Request.Builder()
        .url(connection.url)
        .header("Sec-WebSocket-Protocol", "graphql-transport-ws")
        .header("Origin", connection.origin)
        .build()
    val client = okHttpClient.newBuilder().followRedirects(false).readTimeout(0, TimeUnit.MILLISECONDS).build()
    val socket = client.newWebSocket(request, object : WebSocketListener() {
        override fun onMessage(webSocket: WebSocket, text: String) {
            events.trySend(SocketEvent.Text(text))
        }

        override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
            events.trySend(SocketEvent.Text(bytes.utf8()))
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            events.trySend(SocketEvent.Closed)
            webSocket.close(1000, null)
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            events.trySend(SocketEvent.Closed)
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            val error = when (response?.code) {
                401 -> UnraidException.Unauthorized()
                403 -> UnraidException.Forbidden()
                null -> t
                else -> UnraidException.Http(response.code)
            }
            events.trySend(SocketEvent.Failure(error))
        }
    })
    var subscribed = false
    try {
        socket.send(UnraidStatsProtocol.connectionInit(gson, connection.apiKey))
        while (true) {
            val timeoutMillis = if (subscribed) 30_000L else 15_000L
            val event = withTimeoutOrNull(timeoutMillis) { events.receive() }
                ?: throw SocketTimeoutException("Timed out waiting for resource metrics")
            when (event) {
                is SocketEvent.Failure -> throw event.error
                SocketEvent.Closed -> return@flow
                is SocketEvent.Text -> when (val step = UnraidStatsProtocol.process(gson, event.text, subscribed, containerId)) {
                    is UnraidStatsProtocol.Step.Send -> {
                        subscribed = step.subscribed
                        socket.send(step.text)
                    }
                    is UnraidStatsProtocol.Step.Value -> emit(step.stats)
                    UnraidStatsProtocol.Step.Complete -> return@flow
                    UnraidStatsProtocol.Step.Ignore -> Unit
                }
            }
        }
    } finally {
        if (subscribed) {
            runCatching { socket.send(UnraidStatsProtocol.complete(gson)) }
        }
        val closedGracefully = runCatching { socket.close(1000, "Client closed") }.getOrDefault(false)
        if (!closedGracefully) {
            socket.cancel()
        }
        events.close()
    }
}

internal sealed interface SocketEvent {
    data class Text(val text: String) : SocketEvent
    data class Failure(val error: Throwable) : SocketEvent
    data object Closed : SocketEvent
}
