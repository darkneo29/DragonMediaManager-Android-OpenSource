package com.example.mediamanager.data.repository

import com.example.mediamanager.testutil.testSettingsDataStore
import com.example.mediamanager.util.Resource
import com.google.gson.Gson
import com.google.gson.JsonParser
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class UnraidRepositorySectionsTest {

    private fun body(request: Request): String {
        val buffer = Buffer()
        request.body!!.writeTo(buffer)
        return buffer.readUtf8()
    }

    private fun respond(request: Request, json: String, code: Int = 200) = Response.Builder()
        .request(request).protocol(Protocol.HTTP_1_1).code(code).message("x")
        .body(json.toResponseBody("application/json".toMediaType())).build()

    @Test fun failedSectionKeepsLastValueWhileOthersRefresh() = runBlocking {
        val settings = testSettingsDataStore()
        settings.updateUnraidSettings("http://tower.test", "key")
        val metricsDown = AtomicBoolean(false)
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            assertEquals("/graphql", request.url.encodedPath)
            assertEquals("key", request.header("x-api-key"))
            val query = JsonParser.parseString(body(request)).asJsonObject["query"].asString
            when {
                query.startsWith("query Hardware") -> respond(request,
                    """{"data":{"vars":{"version":"7.2.0"},"info":{"os":{"hostname":"Tower","uptime":"2026-01-01T00:00:00Z"},"cpu":{"brand":"CPU","cores":4}}}}""")
                query.startsWith("query Metrics") -> if (metricsDown.get()) respond(request, """{"errors":[{"message":"metrics resolver failed"}]}""", 400)
                    else respond(request, """{"data":{"metrics":{"cpu":{"percentTotal":12.5},"memory":{"total":"100","used":"50","free":"50","available":"60","percentTotal":40}}}}""")
                query.startsWith("query Storage") -> respond(request,
                    """{"data":{"array":{"state":"STARTED","capacity":{"kilobytes":{"total":"100","used":"40","free":"60"}}}}}""")
                query.startsWith("query ContainerSummary") -> respond(request,
                    """{"data":{"docker":{"containers":[{"id":"1","state":"RUNNING"},{"id":"2","state":"EXITED"}]}}}""")
                else -> respond(request, """{"errors":[{"message":"unexpected"}]}""")
            }
        }.build()
        try {
            val repository = UnraidRepositoryImpl(settings, client, Gson())
            val first = (repository.fetchOverview() as Resource.Success).data!!
            assertEquals("Tower", first.system.value?.hostname)
            assertEquals(12.5, first.metrics.value?.cpuPercent!!, 0.0)
            assertEquals(1, first.containers.value?.count { it.state.isRunning })
            assertTrue(first.errors.isEmpty())

            metricsDown.set(true)
            val second = (repository.fetchOverview(forceRefresh = true) as Resource.Success).data!!
            assertEquals("GraphQL error: metrics resolver failed", second.metrics.error)
            assertEquals(12.5, second.metrics.value?.cpuPercent!!, 0.0)
            assertTrue(second.metrics.isStale)
            assertEquals(listOf("Metrics: GraphQL error: metrics resolver failed"), second.errors)
            // System info no longer claims current CPU metrics when the metrics section failed.
            assertNull(second.system.value?.cpu?.usage)
            assertNull(second.storage.error)
        } finally {
            client.dispatcher.executorService.shutdown()
        }
    }

    @Test fun restartFallsBackToStopStartWhenFieldMissing() = runBlocking {
        val settings = testSettingsDataStore()
        settings.updateUnraidSettings("http://tower.test/", "key")
        val mutations = Collections.synchronizedList(mutableListOf<String>())
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val json = JsonParser.parseString(body(request)).asJsonObject
            val query = json["query"].asString
            assertEquals("docker:abc", json["variables"].asJsonObject["id"].asString)
            val action = Regex("result: (\\w+)\\(").find(query)!!.groupValues[1]
            mutations += action
            if (action == "restart") respond(request, """{"errors":[{"message":"Cannot query field \"restart\" on type \"DockerMutations\"."}]}""", 400)
            else respond(request, """{"data":{"docker":{"result":{"id":"docker:abc","state":"RUNNING","status":"Up"}}}}""")
        }.build()
        try {
            val repository = UnraidRepositoryImpl(settings, client, Gson())
            assertTrue(repository.restartContainer("docker:abc") is Resource.Success)
            assertEquals(listOf("restart", "stop", "start"), mutations.toList())
            mutations.clear()
            // The missing field is remembered for this connection.
            assertTrue(repository.restartContainer("docker:abc") is Resource.Success)
            assertEquals(listOf("stop", "start"), mutations.toList())
        } finally {
            client.dispatcher.executorService.shutdown()
        }
    }

    @Test fun restartAlreadyStoppingFinishesOnOriginalServerAfterLeavingScreen() = runBlocking {
        val settings = testSettingsDataStore()
        settings.updateUnraidSettings("http://first.test/", "key")
        val mutations = Collections.synchronizedList(mutableListOf<String>())
        val stopStarted = CompletableDeferred<Unit>()
        val releaseStop = CountDownLatch(1)
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val query = JsonParser.parseString(body(request)).asJsonObject["query"].asString
            val action = Regex("result: (\\w+)\\(").find(query)!!.groupValues[1]
            mutations.add("$action@${request.url.host}")
            when (action) {
                "restart" -> respond(request, """{"errors":[{"message":"Cannot query field \"restart\" on type \"DockerMutations\"."}]}""", 400)
                "stop" -> {
                    stopStarted.complete(Unit)
                    releaseStop.await(5, TimeUnit.SECONDS)
                    respond(request, """{"data":{"docker":{"result":{"id":"docker:abc","state":"STOPPED"}}}}""")
                }
                else -> respond(request, """{"data":{"docker":{"result":{"id":"docker:abc","state":"RUNNING"}}}}""")
            }
        }.build()
        val repository = UnraidRepositoryImpl(settings, client, Gson())
        try {
            withTimeout(10_000) {
                val command = launch { repository.restartContainer("docker:abc") }
                stopStarted.await()
                command.cancel()
                settings.updateUnraidSettings("http://next.test/", "other")
                releaseStop.countDown()
                command.join()
            }
            assertEquals(listOf("restart@first.test", "stop@first.test", "start@first.test"), mutations.toList())
        } finally {
            releaseStop.countDown()
            client.dispatcher.executorService.shutdown()
        }
    }

    @Test fun notConfiguredIsAnError() = runBlocking {
        val repository = UnraidRepositoryImpl(testSettingsDataStore(), OkHttpClient(), Gson())
        assertEquals("Unraid server is not configured", repository.fetchDetails().message)
    }

    @Test fun legacyApiDeduplicatesGraphQlPathSendsOriginAndDoesNotClobberClient() = runBlocking {
        val settings = testSettingsDataStore()
        settings.updateUnraidSettings("  http://tower.test/graphql/  ", "prod-key")
        val seenHosts = Collections.synchronizedList(mutableListOf<String>())
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            assertEquals("/graphql", request.url.encodedPath)
            assertEquals("http://${request.url.host}", request.header("Origin"))
            seenHosts += "${request.url.host}:${request.header("x-api-key")}"
            val query = JsonParser.parseString(body(request)).asJsonObject["query"].asString
            when {
                query.contains("info {") -> respond(
                    request,
                    """{"data":{"info":{"os":{"hostname":"${request.url.host}","uptime":"1d"},"cpu":{"brand":"CPU","cores":4}}}}"""
                )
                query.contains("array {") -> respond(
                    request,
                    """{"data":{"array":{"state":"STARTED","capacity":{"kilobytes":{"total":"100","used":"40","free":"60"}}}}}"""
                )
                query.contains("docker {") -> respond(
                    request,
                    """{"data":{"docker":{"containers":[{"id":"1","names":["/plex"],"image":"plex","state":"RUNNING","status":"Up","autoStart":true}]}}}"""
                )
                else -> respond(request, """{"errors":[{"message":"unexpected"}]}""")
            }
        }.build()
        try {
            val repository = UnraidRepositoryImpl(settings, client, Gson())
            val testResult = repository.testConnection("http://other.test/graphql", "test-key")
            assertTrue(testResult is Resource.Success)

            val full = (repository.getFullServerStatus() as Resource.Success).data!!
            assertEquals("tower.test", full.systemInfo?.hostname)
            assertEquals(1, full.containers.size)
            assertEquals("other.test:test-key", seenHosts.first())
            assertTrue(seenHosts.drop(1).all { it == "tower.test:prod-key" })
        } finally {
            client.dispatcher.executorService.shutdown()
        }
    }

    @Test fun arrayCapacityStaysCurrentWhenDiskInventoryFails() = runBlocking {
        val settings = testSettingsDataStore()
        settings.updateUnraidSettings("http://tower.test", "key")
        val queries = Collections.synchronizedList(mutableListOf<String>())
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val query = JsonParser.parseString(body(request)).asJsonObject["query"].asString
            queries += query
            when {
                query.startsWith("query Hardware") -> respond(
                    request,
                    """{"data":{"vars":{"version":"7.2.0"},"info":{"os":{"hostname":"Tower","uptime":"2026-01-01T00:00:00Z"},"cpu":{"brand":"CPU","cores":4}}}}"""
                )
                query.startsWith("query Metrics") -> respond(
                    request,
                    """{"data":{"metrics":{"cpu":{"percentTotal":10.0},"memory":{"total":"100","used":"50","free":"50","available":"60","percentTotal":40}}}}"""
                )
                query.startsWith("query Storage") -> respond(
                    request,
                    """{"data":{"array":{"state":"STARTED","capacity":{"kilobytes":{"total":"100","used":"40","free":"60"}}}}}"""
                )
                query.startsWith("query Disks") -> respond(request, """{"errors":[{"message":"Disk inventory unavailable"}]}""")
                query.startsWith("query Containers") -> respond(request, """{"data":{"docker":{"containers":[]}}}""")
                query.startsWith("query VMs") -> respond(request, """{"data":{"vms":{"domains":[]}}}""")
                query.startsWith("query Capabilities") -> respond(request, """{"data":{"__schema":{"types":[]}}}""")
                query.startsWith("query Permissions") -> respond(request, """{"data":{"me":{"roles":["ADMIN"],"permissions":[]}}}""")
                query.startsWith("query ApiVersion") -> respond(request, """{"data":{"info":{"versions":{"core":{"api":"4.0"}}}}}""")
                query.startsWith("query Parity") -> respond(request, """{"data":{"array":{"parityCheckStatus":{"status":"COMPLETED"}}}}""")
                else -> respond(request, """{"errors":[{"message":"unexpected query: $query"}]}""")
            }
        }.build()
        try {
            val repository = UnraidRepositoryImpl(settings, client, Gson())
            val details = (repository.fetchDetails(forceRefresh = true) as Resource.Success).data!!
            assertEquals(1, queries.count { it.startsWith("query Storage") })
            assertEquals(1, queries.count { it.startsWith("query Disks") })
            assertTrue(queries.none { it.startsWith("query ContainerSummary") })
            assertNull(details.disks.value)
            assertTrue(details.disks.error!!.contains("Disk inventory unavailable"))
            assertNull(details.overview.storage.error)
            assertNull(details.containers.error)
            assertEquals(emptyList<Any>(), details.containers.value)
            assertEquals(40.0, details.overview.storage.value?.capacity?.usagePercentage ?: -1.0, 0.01)
        } finally {
            client.dispatcher.executorService.shutdown()
        }
    }

    @Test fun missingListsAndDuplicateIdsRetainLastKnownRowsWithAnError() = runBlocking {
        val settings = testSettingsDataStore()
        settings.updateUnraidSettings("http://tower.test", "key")
        val bad = AtomicBoolean(false)
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val query = JsonParser.parseString(body(request)).asJsonObject["query"].asString
            val data = when {
                query.startsWith("query Containers") -> if (bad.get()) """{"docker":{"containers":null}}"""
                    else """{"docker":{"containers":[{"id":"plex","names":["/Plex"],"state":"RUNNING"}]}}"""
                query.startsWith("query VMs") -> if (bad.get()) """{"vms":{"domains":[{"id":"one"},{"id":"one"}]}}"""
                    else """{"vms":{"domains":[{"id":"one","name":"Test VM","state":"RUNNING"}]}}"""
                query.startsWith("query Hardware") -> if (bad.get()) """{"info":null}"""
                    else """{"info":{"os":{"hostname":"Test Tower"}}}"""
                query.startsWith("query Metrics") -> """{"metrics":{"cpu":{"percentTotal":42}}}"""
                else -> "{}"
            }
            respond(request, """{"data":$data}""")
        }.build()
        try {
            val repository = UnraidRepositoryImpl(settings, client, Gson())
            val good = (repository.fetchDetails(true) as Resource.Success).data!!
            assertEquals("Plex", good.containers.value!!.single().displayName)
            assertEquals("one", good.vms.value!!.single().id)
            bad.set(true)
            val partial = (repository.fetchDetails(true) as Resource.Success).data!!
            assertTrue(partial.containers.isStale)
            assertTrue(partial.vms.isStale)
            assertTrue(partial.overview.system.isStale)
            assertEquals("Test Tower", partial.overview.system.value?.hostname)
            assertEquals(good.containers.value, partial.containers.value)
            assertEquals(good.vms.value, partial.vms.value)
            assertNull(partial.overview.metrics.error)
            assertEquals(42.0, partial.overview.metrics.value!!.cpuPercent!!, 0.001)
        } finally {
            client.dispatcher.executorService.shutdown()
        }
    }

    @Test fun mismatchedContainerLogsAndUnacknowledgedCommandsAreNotSuccesses() = runBlocking {
        val settings = testSettingsDataStore()
        settings.updateUnraidSettings("http://tower.test", "key")
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val query = JsonParser.parseString(body(request)).asJsonObject["query"].asString
            when {
                query.startsWith("query ContainerLogs") ->
                    respond(request, """{"data":{"docker":{"logs":{"containerId":"other","lines":[]}}}}""")
                query.contains("result: stop") -> respond(request, """{"data":{"docker":{"result":null}}}""")
                query.contains("result: start") -> respond(request, """{"data":{"docker":{"result":{"id":"other"}}}}""")
                else -> respond(request, """{"data":{}}""")
            }
        }.build()
        try {
            val repository = UnraidRepositoryImpl(settings, client, Gson())
            val logs = repository.fetchContainerLogs("plex")
            assertNull(logs.value)
            assertTrue(logs.error!!.contains("Invalid response"))
            assertTrue(repository.stopContainer("plex") is Resource.Error)
            assertTrue(repository.startContainer("plex") is Resource.Error)
        } finally {
            client.dispatcher.executorService.shutdown()
        }
    }
}
