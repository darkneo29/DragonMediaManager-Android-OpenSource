package com.example.mediamanager.util

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class NetworkResultTest {
    @Test
    fun `safeApiCall propagates cancellation`() = kotlinx.coroutines.runBlocking {
        val cancellation = kotlinx.coroutines.CancellationException("Screen closed")
        try {
            safeApiCall<String> { throw cancellation }
            org.junit.Assert.fail("Cancellation was swallowed")
        } catch (actual: kotlinx.coroutines.CancellationException) {
            org.junit.Assert.assertSame(cancellation, actual)
        }
    }


    @Test
    fun `toApiError preserves arr message`() {
        val response = Response.error<String>(
            409,
            """{"message":"Path is already configured for another movie"}"""
                .toResponseBody("application/json".toMediaType())
        )

        assertEquals(
            "Failed to add movie (409): Path is already configured for another movie",
            response.toApiError("Failed to add movie")
        )
    }

    @Test
    fun `toApiError flattens validation errors`() {
        val response = Response.error<String>(
            400,
            """{"errors":[{"propertyName":"rootFolderPath","errorMessage":"Folder is not writable"}]}"""
                .toResponseBody("application/json".toMediaType())
        )

        val message = response.toApiError("Failed to update series")
        assertTrue(message.startsWith("Failed to update series (400):"))
        assertTrue(message.contains("Folder is not writable"))
    }

    @Test
    fun `toApiError falls back to status code`() {
        val response = Response.error<String>(
            500,
            "".toResponseBody("text/plain".toMediaType())
        )

        assertEquals("Request failed (500)", response.toApiError("Request failed"))
    }
}
