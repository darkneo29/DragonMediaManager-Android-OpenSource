package com.example.mediamanager.util

import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException
import kotlin.math.min

/**
 * Retries idempotent network reads for transient local-network failures.
 */
class RetryInterceptor(
    private val maxRetries: Int = 2,
    private val initialDelayMs: Long = 250L,
    private val maxDelayMs: Long = 1_000L
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val sabMode = request.url.queryParameter("mode")
        val isSabCommand = sabMode != null &&
            (sabMode !in setOf("version", "queue", "history") || request.url.queryParameter("name") != null)
        if ((request.method != "GET" && request.method != "HEAD") || isSabCommand) {
            return chain.proceed(request)
        }

        var attempt = 0
        var delayMs = initialDelayMs
        var lastException: IOException? = null

        while (attempt <= maxRetries) {
            if (chain.call().isCanceled()) throw IOException("Canceled")
            try {
                val response = chain.proceed(request)
                if (!response.isTransientServerFailure() || attempt == maxRetries) {
                    return response
                }
                response.close()
            } catch (exception: IOException) {
                lastException = exception
                if (attempt == maxRetries || chain.call().isCanceled()) throw exception
            }

            sleepQuietly(delayMs)
            delayMs = min(delayMs * 2, maxDelayMs)
            attempt++
        }

        throw lastException ?: IOException("Network request failed")
    }

    private fun Response.isTransientServerFailure(): Boolean {
        return code == 408 || code == 429 || code in 500..599
    }

    private fun sleepQuietly(delayMs: Long) {
        try {
            Thread.sleep(delayMs)
        } catch (exception: InterruptedException) {
            Thread.currentThread().interrupt()
            throw IOException("Retry interrupted", exception)
        }
    }
}
