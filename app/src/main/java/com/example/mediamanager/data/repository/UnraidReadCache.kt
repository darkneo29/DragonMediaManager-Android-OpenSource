package com.example.mediamanager.data.repository

import com.example.mediamanager.data.remote.api.UnraidConnection
import com.example.mediamanager.data.remote.api.UnraidException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Per-section read cache (port of iOS `UnraidReadCache`).
 *
 * Independent clocks and failures prevent one resolver from holding the whole screen hostage:
 * each key has its own TTL, in-flight request de-duplication, and failure backoff. A server-directed
 * cooldown (HTTP 429) pauses every key for the connection. Changing the connection clears everything.
 */
class UnraidReadCache(
    private val scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis
) {
    data class Payload(val value: Any?, val updatedAt: Long)

    private class Flight(val token: Any, val deferred: Deferred<Payload>)
    private class Failure(val error: Throwable, val count: Int, val retryAt: Long)

    private val mutex = Mutex()
    private var connection: UnraidConnection? = null
    private val values = HashMap<String, Payload>()
    private val flights = HashMap<String, Flight>()
    private val failures = HashMap<String, Failure>()
    private var serverCooldown: Failure? = null

    /** Returns a fresh value, an in-flight request, a recorded failure, or starts [operation]. */
    suspend fun get(
        key: String,
        connection: UnraidConnection,
        ttlMillis: Long,
        force: Boolean,
        operation: suspend () -> Any?
    ): Payload = task(key, connection, ttlMillis, force, operation).await()

    private suspend fun task(
        key: String,
        connection: UnraidConnection,
        ttlMillis: Long,
        force: Boolean,
        operation: suspend () -> Any?
    ): Deferred<Payload> = mutex.withLock {
        val now = clock()
        if (this.connection != connection) {
            invalidateLocked(null)
            this.connection = connection
            serverCooldown = null
        }
        flights[key]?.let { return@withLock it.deferred }
        failures[key]?.let { failure ->
            if (now < failure.retryAt && (!force || serverDirected(failure.error))) {
                return@withLock CompletableDeferred<Payload>().apply { completeExceptionally(failure.error) }
            }
        }
        // A failed manual refresh can leave a still-young cached value. It is only a
        // fallback until the next successful read, even after the retry delay expires.
        if (!force && key !in failures) {
            values[key]?.let { value ->
                if (now - value.updatedAt < ttlMillis) return@withLock CompletableDeferred(value)
            }
        }
        serverCooldown?.let { cooldown ->
            if (now < cooldown.retryAt) {
                return@withLock CompletableDeferred<Payload>().apply { completeExceptionally(cooldown.error) }
            }
        }
        val token = Any()
        val deferred = scope.async(start = CoroutineStart.LAZY) {
            try {
                val value = operation()
                val result = Payload(value, clock())
                mutex.withLock {
                    if (flights[key]?.token === token) {
                        values[key] = result
                        failures.remove(key)
                        flights.remove(key)
                    }
                }
                result
            } catch (e: Throwable) {
                val failedAt = clock()
                mutex.withLock {
                    if (flights[key]?.token === token) {
                        flights.remove(key)
                        if (e !is CancellationException) {
                            val count = (failures[key]?.count ?: 0) + 1
                            val delay = retryDelaySeconds(e, count)
                            failures[key] = Failure(e, count, failedAt + (delay * 1000).toLong())
                            if (serverDirected(e)) recordRateLimitLocked(connection, delay, failedAt)
                        }
                    }
                }
                throw e
            }
        }
        flights[key] = Flight(token, deferred)
        deferred.start()
        deferred
    }

    /** Value from the last successful read for [connection], used when a refresh fails. */
    suspend fun previous(key: String, connection: UnraidConnection): Payload? = mutex.withLock {
        if (this.connection == connection) values[key] else null
    }

    suspend fun recordRateLimit(connection: UnraidConnection, seconds: Double, now: Long = clock()) =
        mutex.withLock { recordRateLimitLocked(connection, seconds, now) }

    private fun recordRateLimitLocked(connection: UnraidConnection, seconds: Double, now: Long) {
        // An old server's response must not throttle a newly selected connection.
        if (this.connection != null && this.connection != connection) return
        this.connection = connection
        val until = now + (max(1.0, seconds) * 1000).toLong()
        val current = serverCooldown
        if (current == null || current.retryAt < until) {
            serverCooldown = Failure(UnraidException.RateLimited(seconds), 1, until)
        }
    }

    /** Drops cached values, failures and in-flight requests for [keys] (or everything). */
    suspend fun invalidate(keys: Set<String>? = null) = mutex.withLock { invalidateLocked(keys) }

    private fun invalidateLocked(keys: Set<String>?) {
        if (keys != null) {
            for (key in keys) {
                flights.remove(key)?.deferred?.cancel()
                values.remove(key)
                failures.remove(key)
            }
        } else {
            flights.values.forEach { it.deferred.cancel() }
            flights.clear()
            values.clear()
            failures.clear()
        }
    }

    companion object {
        private fun serverDirected(error: Throwable): Boolean = error is UnraidException.RateLimited

        /** Backoff before a failed key is retried without a forced refresh. */
        fun retryDelaySeconds(error: Throwable, attempt: Int): Double {
            if (error is UnraidException.RateLimited) return max(1.0, error.seconds)
            val exponential = min(300.0, 10 * 2.0.pow(min(5, max(0, attempt - 1))))
            if (error is IOException) return exponential
            if (error is UnraidException.Http && error.status >= 500) return exponential
            return 300.0 // Bad key, denied permission, or unsupported schema: no aggressive retry loop.
        }
    }
}
