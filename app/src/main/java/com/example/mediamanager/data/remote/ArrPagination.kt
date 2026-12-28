package com.example.mediamanager.data.remote

import java.io.IOException
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive

/** One page of a Radarr/Sonarr paged resource (`page`, `pageSize`, `totalRecords`, `records`). */
data class ArrPage<T>(
    val page: Int?,
    val pageSize: Int?,
    val totalRecords: Int?,
    val records: List<T>
)

/** Thrown when a page request fails or the server returns an inconsistent page. */
class ArrPaginationException(message: String) : IOException(message)

/**
 * Collects complete paged snapshots (queue, wanted, blocklist) before they are published.
 * Port of the iOS `ArrPagination` helper with an additional page cap so a misbehaving or very
 * large server cannot keep the app paging forever.
 */
object ArrPagination {
    const val PAGE_SIZE = 100
    const val DEFAULT_MAX_PAGES = 20

    /**
     * @param maxPages Stop after this many pages and return what was collected so far.
     * @param idOf Stable record id used to drop rows repeated across pages of a live list.
     * @param fetchPage Loads [page] (1-based) with [PAGE_SIZE] rows; throw on HTTP failure.
     */
    suspend fun <T> fetchAll(
        maxPages: Int = DEFAULT_MAX_PAGES,
        idOf: (T) -> Int,
        fetchPage: suspend (page: Int, pageSize: Int) -> ArrPage<T>
    ): List<T> {
        require(maxPages > 0) { "maxPages must be positive" }
        val records = mutableListOf<T>()
        val seen = HashSet<Int>()
        var page = 1
        while (page <= maxPages) {
            coroutineContext.ensureActive()
            val result = fetchPage(page, PAGE_SIZE)
            coroutineContext.ensureActive()
            val pageSize = result.pageSize ?: PAGE_SIZE
            val total = result.totalRecords ?: 0
            if ((result.page != null && result.page != page) || pageSize <= 0 || total < 0) {
                throw ArrPaginationException("Server returned an inconsistent page")
            }
            // A live list may shrink while paging; an empty page ends the snapshot.
            if (result.records.isEmpty()) return records
            val newRecords = result.records.filter { seen.add(idOf(it)) }
            if (newRecords.isEmpty()) throw ArrPaginationException("Server repeated a page")
            records += newRecords
            // Use the server's (possibly capped) page size; overlapping rows never extend paging.
            if (total == 0 || page > (total - 1) / pageSize) return records
            page++
        }
        return records
    }
}
