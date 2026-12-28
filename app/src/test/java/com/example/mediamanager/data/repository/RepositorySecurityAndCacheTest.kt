package com.example.mediamanager.data.repository

import com.example.mediamanager.domain.model.RadarrCollection
import com.example.mediamanager.testutil.testSettingsDataStore
import com.example.mediamanager.util.Resource
import com.google.gson.Gson
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class RepositorySecurityAndCacheTest {

    private fun respond(request: Request, json: String, code: Int = 200) = Response.Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(code)
        .message("OK")
        .body(json.toResponseBody("application/json".toMediaType()))
        .build()

    @Test
    fun radarrAndSonarrHandleJsonNullFieldsInManualImportsAndCollections() = runBlocking {
        val settings = testSettingsDataStore()
        settings.updateRadarrSettings("  http://radarr.test  ", "r-key")
        settings.updateSonarrSettings("  http://sonarr.test  ", "s-key")

        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val path = request.url.encodedPath
            when {
                path.endsWith("/api/v3/collection") -> respond(
                    request,
                    """[{"id":1,"title":"Null Movies Collection","movies":null,"statistics":null,"monitored":true}]"""
                )
                request.url.host == "radarr.test" && path.endsWith("/api/v3/manualimport") -> respond(
                    request,
                    """[{"path":"/downloads/unmatched.mkv","name":"unmatched.mkv","size":1234,"movie":null,"quality":null,"rejections":null}]"""
                )
                request.url.host == "sonarr.test" && path.endsWith("/api/v3/manualimport") -> respond(
                    request,
                    """[{"path":"/downloads/ep.mkv","name":"ep.mkv","size":5678,"series":null,"episodes":null,"quality":{"quality":null},"rejections":null}]"""
                )
                else -> respond(request, "[]")
            }
        }.build()

        try {
            val radarr = RadarrRepositoryImpl(client, Gson(), settings)
            val sonarr = SonarrRepositoryImpl(client, Gson(), settings)

            val collections = (radarr.getCollections() as Resource.Success).data!!
            assertEquals(1, collections.size)
            assertEquals(0, collections.single().movieCount)

            val radarrImports = (radarr.getManualImports("/downloads") as Resource.Success).data!!
            assertEquals(1, radarrImports.size)
            assertEquals("", radarrImports.single().mediaTitle)
            assertEquals(emptyList<String>(), radarrImports.single().rejections)

            val sonarrImports = (sonarr.getManualImports("/downloads") as Resource.Success).data!!
            assertEquals(1, sonarrImports.size)
            assertEquals("", sonarrImports.single().mediaTitle)
            assertEquals(emptyList<Int>(), sonarrImports.single().episodeNumbers)
            assertEquals(emptyList<String>(), sonarrImports.single().rejections)
        } finally {
            client.dispatcher.executorService.shutdown()
        }
    }

    @Test
    fun unconfiguredRadarrAndSonarrRejectConfigAndManualImportWithoutNetworkCalls() = runBlocking {
        val settings = testSettingsDataStore()
        val calls = AtomicInteger(0)
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            calls.incrementAndGet()
            respond(chain.request(), "[]")
        }.build()

        try {
            val radarr = RadarrRepositoryImpl(client, Gson(), settings)
            val sonarr = SonarrRepositoryImpl(client, Gson(), settings)

            assertTrue(radarr.updateCollection(RadarrCollection(1, "C", "", true, 1, "/m", 0, 0, false)) is Resource.Error)
            assertTrue(radarr.getManualImports("/downloads") is Resource.Error)
            assertTrue(radarr.importManually(listOf("/downloads/a.mkv")) is Resource.Error)
            assertTrue(radarr.getIndexers() is Resource.Error)
            assertTrue(radarr.getDownloadClients() is Resource.Error)
            assertTrue(radarr.updateIndexer(1, true, 1) is Resource.Error)
            assertTrue(radarr.updateDownloadClient(1, true, 1) is Resource.Error)
            assertTrue(radarr.testAllIndexers() is Resource.Error)
            assertTrue(radarr.testAllDownloadClients() is Resource.Error)

            assertTrue(sonarr.getManualImports("/downloads") is Resource.Error)
            assertTrue(sonarr.importManually(listOf("/downloads/a.mkv")) is Resource.Error)
            assertTrue(sonarr.getIndexers() is Resource.Error)
            assertTrue(sonarr.getDownloadClients() is Resource.Error)
            assertTrue(sonarr.updateIndexer(1, true, 1) is Resource.Error)
            assertTrue(sonarr.updateDownloadClient(1, true, 1) is Resource.Error)
            assertTrue(sonarr.testAllIndexers() is Resource.Error)
            assertTrue(sonarr.testAllDownloadClients() is Resource.Error)

            assertEquals(0, calls.get())
        } finally {
            client.dispatcher.executorService.shutdown()
        }
    }

    @Test
    fun deleteMovieFileAndSonarrMutationsInvalidateCachesAndCacheAllEpisodes() = runBlocking {
        val settings = testSettingsDataStore()
        settings.updateRadarrSettings("http://radarr.test", "r-key")
        settings.updateSonarrSettings("http://sonarr.test", "s-key")

        val radarrMovieGets = AtomicInteger(0)
        val sonarrSeriesGets = AtomicInteger(0)
        val sonarrEpisodeGets = AtomicInteger(0)
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val path = request.url.encodedPath
            when {
                request.url.host == "radarr.test" && path == "/api/v3/movie" -> {
                    radarrMovieGets.incrementAndGet()
                    respond(request, """[{"id":1,"title":"Movie ${radarrMovieGets.get()}"}]""")
                }
                request.url.host == "radarr.test" && path.startsWith("/api/v3/moviefile/") ->
                    respond(request, "{}")
                request.url.host == "sonarr.test" && path == "/api/v3/series" -> {
                    sonarrSeriesGets.incrementAndGet()
                    respond(request, """[{"id":10,"title":"Series ${sonarrSeriesGets.get()}"}]""")
                }
                request.url.host == "sonarr.test" && path == "/api/v3/episode" -> {
                    sonarrEpisodeGets.incrementAndGet()
                    respond(request, """[{"id":100,"seriesId":10,"seasonNumber":1,"episodeNumber":1,"title":"Pilot","hasFile":false,"monitored":true}]""")
                }
                request.url.host == "sonarr.test" && path == "/api/v3/command" ->
                    respond(request, """{"id":55,"name":"RefreshSeries","status":"queued"}""")
                request.url.host == "sonarr.test" && path.startsWith("/api/v3/episodefile/") ->
                    respond(request, "{}")
                else -> respond(request, "{}")
            }
        }.build()

        try {
            val radarr = RadarrRepositoryImpl(client, Gson(), settings)
            assertEquals("Movie 1", (radarr.getMovies(false) as Resource.Success).data!!.single().title)
            assertEquals("Movie 1", (radarr.getMovies(false) as Resource.Success).data!!.single().title)
            assertEquals(1, radarrMovieGets.get())
            assertTrue(radarr.deleteMovieFile(99) is Resource.Success)
            assertEquals("Movie 2", (radarr.getMovies(false) as Resource.Success).data!!.single().title)
            assertEquals(2, radarrMovieGets.get())

            val sonarr = SonarrRepositoryImpl(client, Gson(), settings)
            assertEquals("Series 1", (sonarr.getSeries(false) as Resource.Success).data!!.single().title)
            assertEquals(1, (sonarr.getAllEpisodes(10) as Resource.Success).data!!.size)
            // Cached hit on getAllEpisodes
            assertEquals(1, (sonarr.getAllEpisodes(10) as Resource.Success).data!!.size)
            assertEquals(1, sonarrEpisodeGets.get())

            // refreshSeriesCommand invalidates series & episodes caches
            assertTrue(sonarr.refreshSeriesCommand(10) is Resource.Success)
            assertEquals("Series 2", (sonarr.getSeries(false) as Resource.Success).data!!.single().title)
            assertEquals(1, (sonarr.getAllEpisodes(10) as Resource.Success).data!!.size)
            assertEquals(2, sonarrSeriesGets.get())
            assertEquals(2, sonarrEpisodeGets.get())

            // deleteEpisodeFile invalidates series & episodes caches
            assertTrue(sonarr.deleteEpisodeFile(77) is Resource.Success)
            assertEquals("Series 3", (sonarr.getSeries(false) as Resource.Success).data!!.single().title)
            assertEquals(1, (sonarr.getAllEpisodes(10) as Resource.Success).data!!.size)
            assertEquals(3, sonarrSeriesGets.get())
            assertEquals(3, sonarrEpisodeGets.get())
        } finally {
            client.dispatcher.executorService.shutdown()
        }
    }

    @Test
    fun tmdbNeverServesStaleCacheAfterTokenClearedOrChanged() = runBlocking {
        val settings = testSettingsDataStore()
        val requests = AtomicInteger(0)
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val count = requests.incrementAndGet()
            respond(chain.request(), """{"results":[{"id":$count,"title":"Movie $count"}]}""")
        }.build()

        try {
            val tmdb = TmdbRepositoryImpl(settings, client, Gson())
            settings.updateTmdbSettings("token-1")
            assertEquals("Movie 1", (tmdb.getTrendingMovies(false) as Resource.Success).data!!.single().title)
            // Cache hit with same token
            assertEquals("Movie 1", (tmdb.getTrendingMovies(false) as Resource.Success).data!!.single().title)
            assertEquals(1, requests.get())

            // Clearing token must return Error, not cached movies
            settings.updateTmdbSettings("")
            assertTrue(tmdb.getTrendingMovies(false) is Resource.Error)
            assertTrue(tmdb.getMovieList(TmdbMovieList.TRENDING, false) is Resource.Error)
            assertEquals(1, requests.get())

            // Switching token namespaces cache and refetches
            settings.updateTmdbSettings("token-2")
            assertEquals("Movie 2", (tmdb.getTrendingMovies(false) as Resource.Success).data!!.single().title)
            assertEquals(2, requests.get())
        } finally {
            client.dispatcher.executorService.shutdown()
        }
    }

    @Test
    fun testConnectionTrimsUrlsAndDoesNotClobberCachedProductionServices() = runBlocking {
        val settings = testSettingsDataStore()
        settings.updateRadarrSettings("  http://radarr-prod.test  ", "r-key")
        settings.updateSonarrSettings("  http://sonarr-prod.test  ", "s-key")
        settings.updateBazarrSettings("  http://bazarr-prod.test  ", "b-key")
        settings.updateSabnzbdSettings("  http://sab-prod.test  ", "sab-key")

        val hosts = java.util.Collections.synchronizedList(mutableListOf<String>())
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val req = chain.request()
            hosts += req.url.host
            when {
                req.url.host.startsWith("bazarr") -> respond(req, """{"data":{"bazarr_version":"1.4"}}""")
                req.url.host.startsWith("sab") -> respond(req, """{"version":"4.3.0","queue":{"status":"Idle","slots":[]}}""")
                req.url.encodedPath.endsWith("/system/status") -> respond(req, """{"version":"5.0"}""")
                else -> respond(req, "[]")
            }
        }.build()

        try {
            val radarr = RadarrRepositoryImpl(client, Gson(), settings)
            val sonarr = SonarrRepositoryImpl(client, Gson(), settings)
            val bazarr = BazarrRepositoryImpl(client, Gson(), settings)
            val sab = SabnzbdRepositoryImpl(client, Gson(), settings)

            assertTrue(radarr.testConnection(" http://radarr-probe.test ", "k") is Resource.Success)
            assertTrue(radarr.getMovies(forceRefresh = true) is Resource.Success)

            assertTrue(sonarr.testConnection(" http://sonarr-probe.test ", "k") is Resource.Success)
            assertTrue(sonarr.getSeries(forceRefresh = true) is Resource.Success)

            assertTrue(bazarr.testConnection(" http://bazarr-probe.test ", "k") is Resource.Success)
            assertTrue(bazarr.getSystemStatus() is Resource.Success)

            assertTrue(sab.testConnection(" http://sab-probe.test ", "k") is Resource.Success)
            assertTrue(sab.getQueue() is Resource.Success)

            assertEquals(
                listOf(
                    "radarr-probe.test", "radarr-prod.test",
                    "sonarr-probe.test", "sonarr-prod.test",
                    "bazarr-probe.test", "bazarr-prod.test",
                    "sab-probe.test", "sab-prod.test"
                ),
                hosts
            )
        } finally {
            client.dispatcher.executorService.shutdown()
        }
    }
}
