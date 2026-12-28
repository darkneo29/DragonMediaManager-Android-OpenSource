package com.example.mediamanager.data.repository

import com.example.mediamanager.data.remote.api.UnraidConnection
import com.example.mediamanager.data.remote.api.UnraidException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.job
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

class UnraidReadCacheTest {
    private val server = UnraidConnection("http://tower.test/graphql".toHttpUrl(), "key")
    private var now = 0L

    // Production uses a SupervisorJob scope; mirror that so failed reads do not fail the test scope.
    private fun TestScope.cache() = UnraidReadCache(
        CoroutineScope(backgroundScope.coroutineContext + SupervisorJob(backgroundScope.coroutineContext.job))
    ) { now }

    @Test fun valueIsReusedWithinTtlAndRefetchedAfter() = runTest {
        val cache = cache()
        var calls = 0
        suspend fun read() = cache.get("metrics", server, 10_000, force = false) { ++calls }.value
        assertEquals(1, read())
        now = 9_999
        assertEquals(1, read())
        now = 10_000
        assertEquals(2, read())
        assertEquals(2, calls)
    }

    @Test fun forceBypassesFreshValue() = runTest {
        val cache = cache()
        var calls = 0
        cache.get("hardware", server, 300_000, force = false) { ++calls }
        assertEquals(2, cache.get("hardware", server, 300_000, force = true) { ++calls }.value)
    }

    @Test fun sectionsHaveIndependentClocks() = runTest {
        val cache = cache()
        var metrics = 0
        var hardware = 0
        cache.get("metrics", server, 10_000, false) { ++metrics }
        cache.get("hardware", server, 300_000, false) { ++hardware }
        now = 15_000
        cache.get("metrics", server, 10_000, false) { ++metrics }
        cache.get("hardware", server, 300_000, false) { ++hardware }
        assertEquals(2, metrics)
        assertEquals(1, hardware)
    }

    @Test fun failedManualRefreshCannotMakeStaleDataCurrentAfterBackoff() = runTest {
        val cache = cache()
        cache.get("disks", server, 120_000, false) { "old" }
        now = 1_000
        try {
            cache.get("disks", server, 120_000, true) { throw IOException("offline") }
            fail("expected failure")
        } catch (_: IOException) {
            assertEquals("old", cache.previous("disks", server)?.value)
        }
        now = 11_000
        assertEquals("recovered", cache.get("disks", server, 120_000, false) { "recovered" }.value)
    }

    @Test fun failureKeepsPreviousValueAndBacksOff() = runTest {
        val cache = cache()
        cache.get("storage", server, 30_000, false) { "good" }
        now = 31_000
        var calls = 0
        repeat(2) {
            try {
                cache.get("storage", server, 30_000, false) { calls++; throw IOException("offline") }
                fail("expected failure")
            } catch (e: IOException) {
                assertEquals("offline", e.message)
            }
        }
        // Second read is served from the recorded failure (10 s backoff), not the network.
        assertEquals(1, calls)
        assertEquals("good", cache.previous("storage", server)?.value)
        now = 31_000 + 10_000
        assertEquals("fresh", cache.get("storage", server, 30_000, false) { "fresh" }.value)
    }

    @Test fun concurrentReadsShareOneRequest() = runTest {
        val cache = cache()
        val gate = CompletableDeferred<Unit>()
        var calls = 0
        val first = async { cache.get("vms", server, 15_000, false) { calls++; gate.await(); "vms" } }
        val second = async { cache.get("vms", server, 15_000, false) { calls++; "other" } }
        runCurrent()
        gate.complete(Unit)
        assertEquals("vms", first.await().value)
        assertEquals("vms", second.await().value)
        assertEquals(1, calls)
    }

    @Test fun connectionChangeDiscardsValues() = runTest {
        val cache = cache()
        cache.get("hardware", server, 300_000, false) { "old" }
        val other = UnraidConnection("http://other.test/graphql".toHttpUrl(), "key")
        assertEquals("new", cache.get("hardware", other, 300_000, false) { "new" }.value)
        assertNull(cache.previous("hardware", server))
    }

    @Test fun rateLimitPausesAllSections() = runTest {
        val cache = cache()
        try {
            cache.get("metrics", server, 10_000, false) { throw UnraidException.RateLimited(20.0) }
        } catch (_: UnraidException.RateLimited) {}
        try {
            cache.get("hardware", server, 300_000, force = true) { "never" }
            fail("cooldown should apply to every key")
        } catch (e: UnraidException.RateLimited) {
            assertTrue(e.message!!.contains("20"))
        }
    }

    @Test fun retryDelaysMatchIos() {
        assertEquals(10.0, UnraidReadCache.retryDelaySeconds(IOException(), 1), 0.0)
        assertEquals(40.0, UnraidReadCache.retryDelaySeconds(IOException(), 3), 0.0)
        assertEquals(300.0, UnraidReadCache.retryDelaySeconds(IOException(), 10), 0.0)
        assertEquals(20.0, UnraidReadCache.retryDelaySeconds(UnraidException.Http(503), 2), 0.0)
        assertEquals(300.0, UnraidReadCache.retryDelaySeconds(UnraidException.Unauthorized(), 1), 0.0)
        assertEquals(42.0, UnraidReadCache.retryDelaySeconds(UnraidException.RateLimited(42.0), 1), 0.0)
    }
}
