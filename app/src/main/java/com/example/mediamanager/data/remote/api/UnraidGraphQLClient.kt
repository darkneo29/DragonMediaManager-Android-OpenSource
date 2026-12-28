package com.example.mediamanager.data.remote.api

import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.io.InterruptedIOException
import java.lang.reflect.Type
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resumeWithException
import kotlin.math.ceil
import kotlin.math.max

/** Resolved GraphQL endpoint and credentials; caches are keyed by this value. */
data class UnraidConnection(val url: HttpUrl, val apiKey: String) {
    // Let HttpUrl serialize an IPv6 host with brackets and omit default ports.
    val origin: String get() = url.newBuilder().encodedPath("/").build().toString().removeSuffix("/")
    override fun toString(): String = "UnraidConnection(redacted)"
}

/** Error messages match the iOS `UnraidError` descriptions. */
sealed class UnraidException(message: String) : Exception(message) {
    class NotConfigured : UnraidException("Unraid server is not configured")
    class InvalidUrl : UnraidException("Invalid server URL")
    class ConnectionFailed : UnraidException("Could not connect to server")
    class Unauthorized : UnraidException("Invalid or expired API key")
    class Forbidden : UnraidException("The API key does not have permission for this operation")
    class Http(val status: Int) : UnraidException("Server returned error $status")
    class RateLimited(val seconds: Double) :
        UnraidException("Server is limiting requests. Retry in ${ceil(seconds).toLong()} seconds.")
    class CommandInProgress : UnraidException("A command for this resource is already in progress.")
    class FeatureUnavailable(message: String) : UnraidException(message)
    class GraphQL(val detail: String) : UnraidException("GraphQL error: $detail")
    class DecodingFailed : UnraidException("Failed to parse server response")
    class NoData : UnraidException("No data received from server")
    class InvalidResponse : UnraidException("Invalid response from server")
}

/**
 * Minimal GraphQL-over-HTTP client for the Unraid 7.2+ API (`x-api-key` authentication).
 * Ports the request/error handling of iOS `UnraidService.executeQueryWithCredentials`.
 */
class UnraidGraphQLClient(
    okHttpClient: OkHttpClient,
    private val gson: Gson,
    /** Invoked for HTTP 429 so the read cache can apply the server's cooldown. */
    private val onRateLimited: (UnraidConnection, Double) -> Unit = { _, _ -> }
) {

    // Keep API credentials on the configured endpoint. Never replay a control mutation after
    // a broken connection. Long-running Unraid commands need more than the shared read timeout.
    private val client = okHttpClient.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()
    private val commandClient = client.newBuilder().retryOnConnectionFailure(false).build()

    suspend fun <T> execute(
        connection: UnraidConnection,
        query: String,
        type: Type,
        variables: Map<String, Any?> = emptyMap(),
        timeoutSeconds: Long = 15
    ): T = withContext(Dispatchers.IO) {
        val body = JsonObject().apply {
            addProperty("query", query)
            add("variables", gson.toJsonTree(variables))
        }
        val request = Request.Builder()
            .url(connection.url)
            .post(gson.toJson(body).toRequestBody(JSON))
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .header("x-api-key", connection.apiKey)
            .header("Origin", connection.origin)
            .header("Cache-Control", "no-cache")
            .build()
        val transport = if (query.trimStart().startsWith("mutation")) commandClient else client
        val call = transport.newCall(request)
        call.timeout().timeout(timeoutSeconds, TimeUnit.SECONDS)
        val (status, text, retryAfter) = call.await().use { response ->
            Triple(response.code, response.body?.string().orEmpty(), response.header("Retry-After"))
        }
        decode(connection, status, text, retryAfter, type)
    }

    private fun <T> decode(connection: UnraidConnection, status: Int, text: String, retryAfter: String?, type: Type): T {
        val root = runCatching { JsonParser.parseString(text) }.getOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
        // GraphQL validation failures can use HTTP 400; surface the server's error first.
        if (status == 200 || status == 400) {
            graphQLErrors(root)?.let { throw UnraidException.GraphQL(it) }
        }
        if (status == 429) {
            val seconds = retryAfterSeconds(retryAfter, System.currentTimeMillis())
            onRateLimited(connection, seconds)
            throw UnraidException.RateLimited(seconds)
        }
        if (status !in 200..299) {
            throw when (status) {
                403 -> UnraidException.Forbidden()
                401 -> UnraidException.Unauthorized()
                else -> UnraidException.Http(status)
            }
        }
        root ?: throw UnraidException.DecodingFailed()
        val data = root.get("data")
        if (data == null || data.isJsonNull) throw UnraidException.NoData()
        return try {
            gson.fromJson<T>(data, type) ?: throw UnraidException.NoData()
        } catch (e: UnraidException) {
            throw e
        } catch (e: Exception) {
            throw UnraidException.DecodingFailed()
        }
    }

    companion object {
        private val JSON = "application/json".toMediaType()

        /** Joined GraphQL error messages, or null when none. */
        fun graphQLErrors(root: JsonObject?): String? {
            val errors = root?.get("errors")?.takeIf { it.isJsonArray }?.asJsonArray ?: return null
            val messages = errors.mapNotNull { element: JsonElement ->
                element.takeIf { it.isJsonObject }?.asJsonObject?.get("message")
                    ?.takeIf { it.isJsonPrimitive }?.asString
            }
            return messages.takeIf { it.isNotEmpty() }?.joinToString("\n")
        }

        /**
         * Normalises a user-entered server address to its `/graphql` endpoint.
         * Rejects non-HTTP schemes, credentials, queries and fragments.
         */
        fun graphQLUrl(value: String): HttpUrl {
            val trimmed = value.trim()
            val lower = trimmed.lowercase()
            if (!lower.startsWith("http://") && !lower.startsWith("https://")) throw UnraidException.InvalidUrl()
            if (trimmed.contains('#') || trimmed.any { it.isWhitespace() || it == '\\' } ||
                trimmed.substringAfter("://").substringBefore('/').isBlank()) throw UnraidException.InvalidUrl()
            val url = trimmed.toHttpUrlOrNull() ?: throw UnraidException.InvalidUrl()
            if (url.host.isEmpty() || url.username.isNotEmpty() || url.password.isNotEmpty() || url.query != null) {
                throw UnraidException.InvalidUrl()
            }
            var path = url.encodedPath
            while (path.endsWith("/")) path = path.dropLast(1)
            if (!path.endsWith("/graphql")) path += "/graphql"
            return url.newBuilder().encodedPath(path).build()
        }

        /** Seconds from a Retry-After header (delta seconds or HTTP date); defaults to 30. */
        fun retryAfterSeconds(header: String?, nowMillis: Long): Double {
            header ?: return 30.0
            header.trim().toDoubleOrNull()?.let { if (it.isFinite()) return max(1.0, it) }
            return runCatching {
                val format = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US)
                format.timeZone = TimeZone.getTimeZone("GMT")
                val date = format.parse(header.trim()) ?: return 30.0
                max(1.0, (date.time - nowMillis) / 1000.0)
            }.getOrDefault(30.0)
        }

        fun isConnectivityFailure(error: Throwable): Boolean = when (error) {
            is UnknownHostException, is ConnectException, is NoRouteToHostException, is SocketTimeoutException -> true
            is InterruptedIOException -> error.message?.contains("timeout", ignoreCase = true) == true
            is UnraidException.ConnectionFailed -> true
            else -> false
        }

        fun shouldRetryRead(error: Throwable): Boolean = when (error) {
            is UnraidException.RateLimited -> true
            is UnraidException.Http -> error.status == 429 || error.status in 500..599
            else -> isConnectivityFailure(error)
        }
    }
}

internal suspend fun Call.await(): Response = suspendCancellableCoroutine { continuation ->
    enqueue(object : Callback {
        override fun onResponse(call: Call, response: Response) {
            continuation.resume(response) { _, received, _ -> received.close() }
        }

        override fun onFailure(call: Call, e: IOException) {
            if (!continuation.isCancelled) continuation.resumeWithException(e)
        }
    })
    continuation.invokeOnCancellation { runCatching { cancel() } }
}
