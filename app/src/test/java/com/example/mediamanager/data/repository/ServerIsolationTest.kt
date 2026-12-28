package com.example.mediamanager.data.repository

import com.example.mediamanager.data.local.datastore.SettingsDataStore
import com.example.mediamanager.testutil.testSettingsDataStore
import com.example.mediamanager.util.Resource
import com.google.gson.Gson
import com.google.gson.JsonParser
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class ServerIsolationTest {
    @Test fun lateResponseCannotReplaceNewServerCache() = runBlocking {
        for (isRadarr in listOf(true, false)) {
            val settings = testSettingsDataStore()
            suspend fun select(host: String) {
                if (isRadarr) settings.updateRadarrSettings("http://$host", "key")
                else settings.updateSonarrSettings("http://$host", "key")
            }
            val started = CountDownLatch(1)
            val release = CountDownLatch(1)
            val requests = AtomicInteger()
            val client = OkHttpClient.Builder().addInterceptor { chain ->
                requests.incrementAndGet()
                val host = chain.request().url.host
                if (host == "old.test") {
                    started.countDown()
                    check(release.await(5, TimeUnit.SECONDS))
                }
                response(chain.request(), """[{"id":1,"title":"$host"}]""")
            }.build()
            val radarr = RadarrRepositoryImpl(client, Gson(), settings)
            val sonarr = SonarrRepositoryImpl(client, Gson(), settings)
            suspend fun title() = if (isRadarr) radarr.getMovies(false).data?.single()?.title
                else sonarr.getSeries(false).data?.single()?.title
            try {
                select("old.test")
                val old = async(Dispatchers.IO) { title() }
                assertTrue(started.await(5, TimeUnit.SECONDS))
                select("new.test")
                assertEquals("new.test", title())
                release.countDown()
                assertEquals("old.test", old.await())
                assertEquals("new.test", title())
                assertEquals(2, requests.get())
            } finally {
                release.countDown()
                client.dispatcher.executorService.shutdown()
            }
        }
    }

    @Test fun credentialChangeDoesNotReuseCachedLibrary() = runBlocking {
        val settings = testSettingsDataStore()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            response(chain.request(), """[{"id":1,"title":"${chain.request().header("X-Api-Key")}"}]""")
        }.build()
        try {
            val repository = RadarrRepositoryImpl(client, Gson(), settings)
            settings.updateRadarrSettings("http://server.test", "old-key")
            assertEquals("old-key", repository.getMovies(false).data?.single()?.title)
            settings.updateRadarrSettings("http://server.test", "new-key")
            assertEquals("new-key", repository.getMovies(false).data?.single()?.title)
        } finally { client.dispatcher.executorService.shutdown() }
    }

    @Test fun configCannotBeSubmittedUsingAnotherServersSnapshot() = runBlocking {
        for (isRadarr in listOf(true, false)) {
            val settings = testSettingsDataStore()
            val writes = AtomicInteger()
            val client = OkHttpClient.Builder().addInterceptor { chain ->
                if (chain.request().method != "GET") writes.incrementAndGet()
                response(chain.request(), """[{"id":1,"name":"Indexer","enableRss":true}]""")
            }.build()
            try {
                val radarr = RadarrRepositoryImpl(client, Gson(), settings)
                val sonarr = SonarrRepositoryImpl(client, Gson(), settings)
                settings.updateRadarrSettings("http://old.test", "key")
                settings.updateSonarrSettings("http://old.test", "key")
                if (isRadarr) radarr.getIndexers() else sonarr.getIndexers()
                settings.updateRadarrSettings("http://new.test", "key")
                settings.updateSonarrSettings("http://new.test", "key")
                val result = if (isRadarr) radarr.updateIndexer(1, true, 2) else sonarr.updateIndexer(1, true, 2)
                assertTrue(result is Resource.Error)
                assertEquals(0, writes.get())
            } finally { client.dispatcher.executorService.shutdown() }
        }
    }

    @Test fun changingPriorityPreservesDisabledIndexerModes() = runBlocking {
        for (isRadarr in listOf(true, false)) {
            val settings = testSettingsDataStore()
            var submitted = ""
            val client = OkHttpClient.Builder().addInterceptor { chain ->
                if (chain.request().method == "GET") {
                    response(chain.request(), """[{"id":1,"enableRss":true,"enableAutomaticSearch":false,"enableInteractiveSearch":false}]""")
                } else {
                    submitted = Buffer().also { chain.request().body!!.writeTo(it) }.readUtf8()
                    response(chain.request(), submitted)
                }
            }.build()
            try {
                settings.updateRadarrSettings("http://server.test", "key")
                settings.updateSonarrSettings("http://server.test", "key")
                val radarr = RadarrRepositoryImpl(client, Gson(), settings)
                val sonarr = SonarrRepositoryImpl(client, Gson(), settings)
                if (isRadarr) { radarr.getIndexers(); radarr.updateIndexer(1, true, 7) }
                else { sonarr.getIndexers(); sonarr.updateIndexer(1, true, 7) }
                val json = JsonParser.parseString(submitted).asJsonObject
                assertEquals(7, json["priority"].asInt)
                assertTrue(json["enableRss"].asBoolean)
                assertFalse(json["enableAutomaticSearch"].asBoolean)
                assertFalse(json["enableInteractiveSearch"].asBoolean)
            } finally { client.dispatcher.executorService.shutdown() }
        }
    }

    private fun response(request: okhttp3.Request, json: String) = Response.Builder()
        .request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK")
        .body(json.toResponseBody("application/json".toMediaType())).build()
}
