package com.example.mediamanager.util

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class InMemoryCacheTest {
    @Test fun `updating full cache preserves unrelated entries`() = runBlocking {
        val cache = InMemoryCache<String>(maxEntries = 2)
        cache.put("a", "first")
        cache.put("b", "second")
        cache.put("b", "updated")
        assertEquals("first", cache.get("a"))
        assertEquals("updated", cache.get("b"))
    }

    @Test fun `access order breaks timestamp ties`() = runBlocking {
        val cache = InMemoryCache<String>(maxEntries = 2, nowMillis = { 0 })
        cache.put("a", "first")
        cache.put("b", "second")
        cache.get("a")
        cache.put("c", "third")
        assertNull(cache.get("b"))
        assertEquals("first", cache.get("a"))
    }

    @Test fun `expires at ttl boundary`() = runBlocking {
        var now = 0L
        val cache = InMemoryCache<String>(defaultTtlMillis = 10, nowMillis = { now })
        cache.put("a", "value")
        now = 9
        assertEquals("value", cache.get("a"))
        now = 10
        assertNull(cache.get("a"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `zero capacity fails instead of looping forever`() {
        InMemoryCache<String>(maxEntries = 0)
    }

    @Test fun `zero ttl removes previous value`() = runBlocking {
        val cache = InMemoryCache<String>()
        cache.put("a", "old")
        cache.put("a", "new", ttlMillis = 0)
        assertNull(cache.get("a"))
    }
}
