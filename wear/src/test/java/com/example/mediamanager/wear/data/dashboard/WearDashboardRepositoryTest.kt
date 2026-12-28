package com.example.mediamanager.wear.data.dashboard

import com.example.mediamanager.wear.data.repository.WearBazarrRepository
import com.example.mediamanager.wear.data.repository.WearSettings
import com.example.mediamanager.wear.data.repository.WearSettingsRepository
import com.example.mediamanager.wear.util.RetryInterceptor
import com.google.gson.Gson
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class WearDashboardRepositoryTest {

    private class FakeSettingsRepository(initial: WearSettings) : WearSettingsRepository {
        val state = MutableStateFlow(initial)
        override val settings: Flow<WearSettings> = state
        override suspend fun updateSettings(settings: WearSettings) {
            state.value = settings
        }

        override suspend fun saveAddDefaults(
            mediaType: String,
            qualityProfileId: Int,
            qualityProfileName: String,
            rootFolderPath: String
        ) = Unit
    }

    private fun jsonResponse(request: okhttp3.Request, body: String, code: Int = 200): Response {
        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(if (code == 200) "OK" else "ERR")
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()
    }

    @Test
    fun `snapshot exposes bazarr missing count and invalidating library cache triggers refresh`() = runBlocking {
        val movieCalls = AtomicInteger(0)
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val url = chain.request().url.encodedPath
                when {
                    url.endsWith("/api/v3/movie") -> {
                        val callNum = movieCalls.incrementAndGet()
                        val body = if (callNum == 1) """[{"id":1}]""" else """[{"id":1},{"id":2}]"""
                        jsonResponse(chain.request(), body)
                    }
                    url.endsWith("/api/v3/calendar") -> jsonResponse(chain.request(), "[]")
                    url.endsWith("/api/badges") -> jsonResponse(chain.request(), """{"episodes":3,"movies":2}""")
                    else -> jsonResponse(chain.request(), "{}")
                }
            }
            .build()

        try {
            val settingsRepo = FakeSettingsRepository(
                WearSettings(
                    radarrUrl = "http://radarr.local",
                    radarrApiKey = "key",
                    bazarrUrl = "http://bazarr.local",
                    bazarrApiKey = "bkey"
                )
            )
            val gson = Gson()
            val bazarrRepo = WearBazarrRepository(client, gson, settingsRepo)
            val dashboardRepo = WearDashboardRepository(client, gson, settingsRepo, bazarrRepo)

            dashboardRepo.refresh()
            assertEquals(1, dashboardRepo.snapshot.value.movieCount)
            assertEquals(5, dashboardRepo.snapshot.value.subtitleMissingCount)
            assertEquals(1, movieCalls.get())

            // Within TTL -> no re-fetch
            dashboardRepo.refreshIfStale(maxAgeMillis = 60_000L)
            assertEquals(1, movieCalls.get())

            // Invalidate after add -> refreshIfStale immediately refreshes library
            dashboardRepo.invalidateLibraryCache()
            dashboardRepo.refreshIfStale(maxAgeMillis = 60_000L)
            assertEquals(2, movieCalls.get())
            assertEquals(2, dashboardRepo.snapshot.value.movieCount)
        } finally {
            client.dispatcher.executorService.shutdown()
        }
    }

    @Test
    fun `forced refresh waits for in-flight refresh instead of being dropped`() = runBlocking {
        val firstStarted = CompletableDeferred<Unit>()
        val releaseFirst = CompletableDeferred<Unit>()
        val movieCalls = AtomicInteger(0)

        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val url = chain.request().url.encodedPath
                when {
                    url.endsWith("/api/v3/movie") -> {
                        val callNum = movieCalls.incrementAndGet()
                        if (callNum == 1) {
                            firstStarted.complete(Unit)
                            runBlocking { releaseFirst.await() }
                            jsonResponse(chain.request(), """[{"id":1}]""")
                        } else {
                            jsonResponse(chain.request(), """[{"id":1},{"id":2},{"id":3}]""")
                        }
                    }
                    url.endsWith("/api/v3/calendar") -> jsonResponse(chain.request(), "[]")
                    else -> jsonResponse(chain.request(), "{}")
                }
            }
            .build()

        try {
            val settingsRepo = FakeSettingsRepository(
                WearSettings(radarrUrl = "http://radarr.local", radarrApiKey = "key")
            )
            val gson = Gson()
            val bazarrRepo = WearBazarrRepository(client, gson, settingsRepo)
            val dashboardRepo = WearDashboardRepository(client, gson, settingsRepo, bazarrRepo)

            val firstRefresh = async { dashboardRepo.refresh(forceLibrary = false) }
            firstStarted.await()

            val forcedRefresh = async { dashboardRepo.refresh(forceLibrary = true) }
            releaseFirst.complete(Unit)

            firstRefresh.await()
            forcedRefresh.await()

            assertEquals(2, movieCalls.get())
            assertEquals(3, dashboardRepo.snapshot.value.movieCount)
        } finally {
            client.dispatcher.executorService.shutdown()
        }
    }

    @Test
    fun `library movie list request is not retried on server failure`() = runBlocking {
        val movieCalls = AtomicInteger(0)
        val client = OkHttpClient.Builder()
            .addInterceptor(RetryInterceptor(maxRetries = 2, initialDelayMs = 0, maxDelayMs = 0))
            .addInterceptor { chain ->
                val url = chain.request().url.encodedPath
                when {
                    url.endsWith("/api/v3/movie") -> {
                        movieCalls.incrementAndGet()
                        jsonResponse(chain.request(), "error", code = 500)
                    }
                    url.endsWith("/api/v3/calendar") -> jsonResponse(chain.request(), "[]")
                    else -> jsonResponse(chain.request(), "{}")
                }
            }
            .build()

        try {
            val settingsRepo = FakeSettingsRepository(
                WearSettings(radarrUrl = "http://radarr.local", radarrApiKey = "key")
            )
            val gson = Gson()
            val bazarrRepo = WearBazarrRepository(client, gson, settingsRepo)
            val dashboardRepo = WearDashboardRepository(client, gson, settingsRepo, bazarrRepo)

            dashboardRepo.refresh(forceLibrary = true)
            assertEquals(1, movieCalls.get())
        } finally {
            client.dispatcher.executorService.shutdown()
        }
    }
}
