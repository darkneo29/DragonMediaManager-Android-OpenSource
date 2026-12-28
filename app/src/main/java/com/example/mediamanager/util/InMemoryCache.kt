package com.example.mediamanager.util

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * A thread-safe in-memory cache with TTL (Time-To-Live) support and LRU eviction.
 *
 * @param T The type of data stored in the cache
 * @param defaultTtlMillis Default time-to-live in milliseconds
 * @param maxEntries Maximum number of entries before LRU eviction (default: 100)
 */
class InMemoryCache<T>(
    private val defaultTtlMillis: Long = DEFAULT_TTL_MILLIS,
    private val maxEntries: Int = MAX_ENTRIES,
    private val nowMillis: () -> Long = { System.nanoTime() / 1_000_000 }
) {
    init {
        require(maxEntries > 0) { "Cache capacity must be positive" }
    }

    private data class CacheEntry<T>(val data: T, val expiresAt: Long)

    // Access ordering remains deterministic even when operations share a timestamp.
    private val cache = LinkedHashMap<String, CacheEntry<T>>(16, 0.75f, true)
    private val mutex = Mutex()

    /**
     * Get cached data if valid, or null if expired/missing
     */
    suspend fun get(key: String): T? = mutex.withLock {
        val entry = cache[key] ?: return@withLock null
        if (nowMillis() >= entry.expiresAt) {
            cache.remove(key)
            return@withLock null
        }
        entry.data
    }

    /**
     * Store data in cache with optional custom TTL
     */
    suspend fun put(key: String, data: T, ttlMillis: Long = defaultTtlMillis) = mutex.withLock {
        val now = nowMillis()
        cache.entries.removeAll { now >= it.value.expiresAt }
        cache.remove(key)
        if (ttlMillis <= 0) return@withLock
        while (cache.size >= maxEntries) {
            cache.remove(cache.keys.first())
        }
        cache[key] = CacheEntry(data, now + ttlMillis)
    }

    /**
     * Invalidate a specific cache entry
     */
    suspend fun invalidate(key: String): Unit = mutex.withLock {
        cache.remove(key)
        Unit
    }

    /**
     * Invalidate all entries matching a prefix
     */
    suspend fun invalidateByPrefix(prefix: String): Unit = mutex.withLock {
        cache.keys.filter { it.startsWith(prefix) }.forEach { cache.remove(it) }
    }

    /**
     * Clear all cached data
     */
    suspend fun clear(): Unit = mutex.withLock {
        cache.clear()
    }

    /**
     * Check if cache has valid (non-expired) entry
     */
    suspend fun has(key: String): Boolean = get(key) != null

    companion object {
        const val DEFAULT_TTL_MILLIS = 5 * 60 * 1000L  // 5 minutes
        const val SHORT_TTL_MILLIS = 1 * 60 * 1000L   // 1 minute
        const val LONG_TTL_MILLIS = 15 * 60 * 1000L   // 15 minutes
        const val MAX_ENTRIES = 100                    // Default max cache size
    }
}
