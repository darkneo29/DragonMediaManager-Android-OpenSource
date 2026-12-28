package com.example.mediamanager.data.repository

import com.example.mediamanager.data.remote.dto.sabnzbd.ApiResultDto
import com.example.mediamanager.util.Resource
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Response

class SabnzbdActionResultTest {
    @Test fun `HTTP success with rejected action is an error`() {
        val result = Response.success(ApiResultDto(false, "Queue item not found"))
            .toActionResult("Delete failed")
        assertTrue(result is Resource.Error)
        assertEquals("Queue item not found", result.message)
    }
    @Test fun `empty body does not report success`() {
        val result = Response.success<ApiResultDto>(null).toActionResult("Pause failed")
        assertTrue(result is Resource.Error)
    }
    @Test fun `accepted action reports success`() {
        assertEquals(true, Response.success(ApiResultDto(true, null))
            .toActionResult("Pause failed").data)
    }
}
