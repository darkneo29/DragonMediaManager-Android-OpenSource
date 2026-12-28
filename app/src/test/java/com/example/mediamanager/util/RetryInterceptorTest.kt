package com.example.mediamanager.util

import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test

class RetryInterceptorTest {
    private fun attempts(url: String, method: String = "GET"): Int {
        var attempts = 0
        val client = OkHttpClient.Builder()
            .addInterceptor(RetryInterceptor(initialDelayMs = 0, maxDelayMs = 0))
            .addInterceptor { chain ->
                attempts++
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                    .code(503).message("Unavailable").body("".toResponseBody()).build()
            }.build()
        val request = Request.Builder().url(url).method(method, null).build()
        client.newCall(request).execute().close()
        return attempts
    }

    @Test fun `read requests retry transient failures`() {
        assertEquals(3, attempts("https://example.test/api?mode=queue"))
        assertEquals(3, attempts("https://example.test/api/v3/movie"))
    }

    @Test fun `SAB commands using GET are not replayed`() {
        assertEquals(1, attempts("https://example.test/api?mode=pause"))
        assertEquals(1, attempts("https://example.test/api?mode=queue&name=delete&value=123"))
        assertEquals(1, attempts("https://example.test/api?mode=queue&name=resume&value=123"))
    }

    @Test fun `mutating HTTP methods are not retried`() {
        assertEquals(1, attempts("https://example.test/api/v3/movie/1", "DELETE"))
    }
}
