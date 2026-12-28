package com.example.mediamanager.wear.util

import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class RetryCancellationTest {
    @Test fun canceledReadIsNotRetried() {
        var attempts = 0
        val client = OkHttpClient.Builder()
            .addInterceptor(RetryInterceptor(initialDelayMs = 0, maxDelayMs = 0))
            .addInterceptor { chain ->
                attempts++
                chain.call().cancel()
                throw IOException("Canceled")
            }.build()
        try {
            client.newCall(Request.Builder().url("http://test.invalid/api/v3/movie").build()).execute()
            fail("Expected cancellation")
        } catch (_: IOException) {
            assertEquals(1, attempts)
        } finally { client.dispatcher.executorService.shutdown() }
    }
}
