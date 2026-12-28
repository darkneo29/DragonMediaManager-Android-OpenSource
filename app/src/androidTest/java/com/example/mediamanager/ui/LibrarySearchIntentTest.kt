package com.example.mediamanager.ui

import android.app.SearchManager
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.mediamanager.util.IncomingIntentRouter
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibrarySearchIntentTest {
    @Test fun specialCharactersStayInsideOneSearchParameter() {
        val query = "A + B / 夏 & query=other #1"
        val intent = Intent(Intent.ACTION_SEARCH).putExtra(SearchManager.QUERY, query)
        val routed = requireNotNull(IncomingIntentRouter.rewrite(intent))
        assertEquals(Intent.ACTION_VIEW, routed.action)
        assertEquals("mediamanager", routed.data?.scheme)
        assertEquals("library", routed.data?.host)
        assertEquals(listOf(query), routed.data?.getQueryParameters("query"))
    }

    @Test fun incomingSearchIsBoundedAndReadOnly() {
        val intent = Intent(Intent.ACTION_SEARCH).putExtra(SearchManager.QUERY, "a".repeat(2000))
        val routed = requireNotNull(IncomingIntentRouter.rewrite(intent))
        assertEquals("library", routed.data?.host)
        assertEquals(500, routed.data?.getQueryParameter("query")?.length)
    }
}
