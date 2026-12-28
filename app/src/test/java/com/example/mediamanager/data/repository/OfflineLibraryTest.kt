package com.example.mediamanager.data.repository

import com.example.mediamanager.testutil.testSettingsDataStore
import com.example.mediamanager.util.Resource
import com.google.gson.Gson
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLHandshakeException
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class OfflineLibraryTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun lateResponsesCannotRestoreInvalidatedOrClearedLibraries() = runBlocking {
        val dir = folder.newFolder()
        val store = OfflineLibraryStore(dir, Gson())
        val first = store.revision("movies")
        val second = store.revision("shows")
        store.save(first, listOf("Orbit Station"))
        store.save(second, listOf("Space Patrol"))
        store.invalidate("movies")
        store.save(first, listOf("late"))
        assertNull(store.read(store.revision("movies"), Array<String>::class.java) { it })
        assertEquals(listOf("Space Patrol"), store.read(second, Array<String>::class.java) { it })
        store.clear()
        store.save(second, listOf("late"))
        assertNull(store.read(store.revision("shows"), Array<String>::class.java) { it })
        assertTrue(dir.listFiles()!!.isEmpty())
    }

    @Test fun lanBudgetAppliesOnlyToLocalReads() {
        listOf("localhost", "MEDIA.local.", "home.lan", "server.home.arpa", "127.0.0.1",
            "10.0.0.1", "10.123.45.1", "172.16.1.2", "172.31.255.255", "169.254.0.1",
            "[::1]", "fd00::a", "febf::1").forEach { assertTrue(it, isLanHost(it)) }
        listOf("example.com", "172.32.1.2", "172.15.1.2", "192.169.1.1", "10.0.0.999",
            "2001:db8::1", "fec0::1", "notlocal").forEach { assertFalse(it, isLanHost(it)) }
        val client = OkHttpClient()
        val url = "http://media.local/"
        val request = Request.Builder().url(url).build()
        val factory = client.forArr(url)
        assertEquals(TimeUnit.SECONDS.toNanos(8), factory.newCall(request).timeout().timeoutNanos())
        assertEquals(0L, factory.newCall(request.newBuilder().delete().build()).timeout().timeoutNanos())
        assertSame(client, client.forArr("https://example.org"))
        assertFalse(SSLHandshakeException("bad certificate").isConnectivityFailure())
        assertTrue(SocketTimeoutException().isConnectivityFailure())
    }

    @Test fun restartOfflineIsReadOnlyScopedAndRecovers() = runBlocking {
        val dir = folder.newFolder()
        val settings = testSettingsDataStore()
        settings.updateRadarrSettings("http://a.test", "value-a")
        settings.updateSonarrSettings("http://a.test", "value-a")
        var status = 200
        var empty = false
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            if (status == 0) throw UnknownHostException()
            val title = chain.request().url.pathSegments.last()
            val json = if (empty) "[]" else """[{"id":1,"title":"$title","year":2026}]"""
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(status).message("test").body(json.toResponseBody("application/json".toMediaType())).build()
        }.build()
        fun movies() = RadarrRepositoryImpl(client, Gson(), settings, OfflineLibraryStore(dir, Gson()))
        fun shows() = SonarrRepositoryImpl(client, Gson(), settings, OfflineLibraryStore(dir, Gson()))
        try {
            assertTrue(movies().getMovies().isSuccess)
            assertTrue(shows().getSeries().isSuccess)
            assertEquals(2, dir.listFiles()!!.size)
            assertTrue(dir.listFiles()!!.none { it.name.contains("value-a") || it.readText().contains("value-a") })
            status = 0
            val repo = movies()
            val offline = repo.getMovies()
            assertTrue(offline is Resource.Error && offline.isOffline)
            assertEquals("movie", offline.data!!.single().title)
            assertEquals("series", shows().getSeries().data!!.single().title)
            settings.updateRadarrSettings("http://a.test", "value-b")
            assertNull(repo.getMovies().data)
            settings.updateRadarrSettings("http://b.test", "value-a")
            assertNull(repo.getMovies().data)
            settings.updateRadarrSettings("http://a.test", "value-a")
            status = 401
            val auth = repo.getMovies()
            assertTrue(auth is Resource.Error && !auth.isOffline)
            assertNull(auth.data)
            assertTrue((auth as Resource.Error).isAccessDenied)
            status = 0
            assertNull(movies().getMovies().data)
            assertNotNull(shows().getSeries().data)
            status = 200
            assertTrue(repo.getMovies().isSuccess)
            status = 0
            assertTrue(repo.getMovies(true).isError)
            assertTrue(repo.getMovies().isError)
            status = 200
            empty = true
            assertTrue(repo.getMovies(true).isSuccess)
            status = 0
            assertEquals(0, movies().getMovies().data!!.size)
            dir.listFiles()!!.forEach { it.writeText("[broken") }
            assertNull(shows().getSeries().data)
        } finally {
            client.dispatcher.executorService.shutdown()
        }
    }
}
