package com.example.mediamanager.data.remote

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ArrPaginationTest {
    private fun pages(total: Int, pageSize: Int = 100): suspend (Int, Int) -> ArrPage<Int> = { page, _ ->
        val start = (page - 1) * pageSize
        ArrPage(page, pageSize, total, (start until minOf(total, start + pageSize)).toList())
    }

    @Test fun collectsAllPagesBeyondTheFirstHundred() = runTest {
        val requested = mutableListOf<Int>()
        val fetch = pages(250)
        val result = ArrPagination.fetchAll(idOf = { it }) { page, size -> requested += page; fetch(page, size) }
        assertEquals((0 until 250).toList(), result)
        assertEquals(listOf(1, 2, 3), requested)
    }

    @Test fun usesServerPageSizeWhenCapped() = runTest {
        val result = ArrPagination.fetchAll(idOf = { it }, fetchPage = pages(25, pageSize = 10))
        assertEquals(25, result.size)
    }

    @Test fun stopsAtThePageCap() = runTest {
        var calls = 0
        val fetch = pages(10_000)
        val result = ArrPagination.fetchAll(maxPages = 3, idOf = { it }) { page, size -> calls++; fetch(page, size) }
        assertEquals(3, calls)
        assertEquals(300, result.size)
    }

    @Test fun emptyPageEndsSnapshotWhenListShrinks() = runTest {
        val result = ArrPagination.fetchAll(idOf = { it }) { page, size ->
            if (page == 1) ArrPage(1, size, 150, (0 until 100).toList()) else ArrPage(page, size, 150, emptyList())
        }
        assertEquals(100, result.size)
    }

    @Test fun overlappingRowsAreDeduplicated() = runTest {
        val result = ArrPagination.fetchAll(idOf = { it }) { page, size ->
            if (page == 1) ArrPage(1, size, 150, (0 until 100).toList()) else ArrPage(2, size, 150, (95 until 150).toList())
        }
        assertEquals((0 until 150).toList(), result)
    }

    @Test fun repeatedPageOrMismatchedPageNumberIsAnError() = runTest {
        try {
            ArrPagination.fetchAll(idOf = { it }) { _, size -> ArrPage(null, size, 500, (0 until 100).toList()) }
            fail("expected repeated-page error")
        } catch (e: ArrPaginationException) {
            assertTrue(e.message!!.contains("repeated"))
        }
        try {
            ArrPagination.fetchAll(idOf = { it }) { _, size -> ArrPage(7, size, 500, (0 until 100).toList()) }
            fail("expected inconsistent-page error")
        } catch (e: ArrPaginationException) {
            assertTrue(e.message!!.contains("inconsistent"))
        }
    }

    @Test fun zeroTotalReturnsFirstPageOnly() = runTest {
        var calls = 0
        val result = ArrPagination.fetchAll(idOf = { it }) { page, size -> calls++; ArrPage(page, size, 0, listOf(1)) }
        assertEquals(listOf(1), result)
        assertEquals(1, calls)
    }
}
