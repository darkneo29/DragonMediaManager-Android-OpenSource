package com.example.mediamanager.data.repository

import android.content.Context
import com.example.mediamanager.util.Constants
import com.example.mediamanager.util.InMemoryCache
import com.google.gson.Gson
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Private, disposable snapshots. Keys include both the service and a digest of endpoint + credential. */
@Singleton
class OfflineLibraryStore internal constructor(private val directory: File?, private val gson: Gson) {
    @Inject constructor(@ApplicationContext context: Context, gson: Gson) :
        this(File(context.cacheDir, "libraries-v1"), gson)

    private val lock = Mutex()

    // Give each request a stable revision so a late response cannot undo a deletion or reset.
    internal data class Revision(val key: String, val number: Long) {
        val memoryKey get() = "$key:$number"
    }

    private val versions = mutableMapOf<String, Long>()
    private var generation = 0L
    internal suspend fun revision(key: String) = lock.withLock {
        Revision(key, versions.getOrPut(key) { ++generation })
    }

    internal suspend fun invalidate(key: String) = withContext(Dispatchers.IO) {
        lock.withLock {
            versions[key] = ++generation
            directory?.let { File(it, "$key.json").delete() }
        }
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        lock.withLock {
            versions.clear()
            directory?.listFiles()?.forEach { it.delete() }
        }
    }

    internal suspend fun <T> save(revision: Revision, rows: List<T>) {
        val key = revision.key
        val dir = directory ?: return
        withContext(Dispatchers.IO) {
            lock.withLock {
                if (versions[key] != revision.number) return@withLock
                try {
                    dir.mkdirs()
                    val file = File(dir, "$key.json")
                    val temp = File.createTempFile("snapshot", ".tmp", dir)
                    try {
                        temp.bufferedWriter().use { gson.toJson(rows, it) }
                        ensureActive()
                        Files.move(temp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE,
                            StandardCopyOption.REPLACE_EXISTING)
                    } finally {
                        temp.delete()
                    }
                    dir.listFiles()?.filter { it.extension == "json" }
                        ?.sortedByDescending { it.lastModified() }?.drop(8)?.forEach { it.delete() }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // A full or evicted cache must never turn a successful fetch into an error.
                }
            }
        }
    }

    internal suspend fun <T, R> read(revision: Revision, type: Class<Array<T>>, map: (T) -> R): List<R>? {
        val dir = directory ?: return null
        return withContext(Dispatchers.IO) {
            lock.withLock {
                if (versions[revision.key] != revision.number) return@withLock null
                val file = File(dir, "${revision.key}.json")
                try {
                    if (!file.exists()) return@withLock null
                    file.bufferedReader().use { gson.fromJson(it, type) }.map(map)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    file.delete()
                    null
                }
            }
        }
    }
}

/** Mutations invalidate both layers. A network outage drops only the live cache. */
internal class LibraryCache<R>(val snapshots: OfflineLibraryStore) {
    val live = InMemoryCache<List<R>>(Constants.Cache.LIBRARY_TTL_MS, maxEntries = 8)

    suspend fun invalidate(key: String) {
        val revision = snapshots.revision(key)
        snapshots.invalidate(key)
        live.invalidate(revision.memoryKey)
    }
}
