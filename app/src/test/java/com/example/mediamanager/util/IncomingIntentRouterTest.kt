package com.example.mediamanager.util

import com.example.mediamanager.ui.components.ApiKeyGuideService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IncomingIntentRouterTest {

    @Test
    fun `app action features map to deep links`() {
        assertEquals("mediamanager://add/movie", IncomingIntentRouter.deepLinkForFeature("Add Movie"))
        assertEquals("mediamanager://add/movie", IncomingIntentRouter.deepLinkForFeature("radarr"))
        assertEquals("mediamanager://add/tv", IncomingIntentRouter.deepLinkForFeature("add a series"))
        assertEquals("mediamanager://add/tv", IncomingIntentRouter.deepLinkForFeature("Add TV Show"))
        assertEquals("mediamanager://downloads", IncomingIntentRouter.deepLinkForFeature("download queue"))
        assertEquals("mediamanager://calendar", IncomingIntentRouter.deepLinkForFeature("upcoming releases"))
        assertEquals("mediamanager://settings", IncomingIntentRouter.deepLinkForFeature("Settings"))
        assertEquals("mediamanager://library", IncomingIntentRouter.deepLinkForFeature("Search Library"))
        assertEquals("mediamanager://library", IncomingIntentRouter.deepLinkForFeature("library assistant"))
        assertNull(IncomingIntentRouter.deepLinkForFeature("weather"))
        assertNull(IncomingIntentRouter.deepLinkForFeature(null))
    }

    @Test
    fun `every api key guide has five numbered steps`() {
        ApiKeyGuideService.entries.forEach { assertEquals(it.name, 5, it.steps.size) }
        assertEquals("https://www.themoviedb.org/settings/api", ApiKeyGuideService.TMDB.externalUrl)
        assertEquals("Open TMDB API Settings", ApiKeyGuideService.TMDB.externalUrlLabel)
    }

    @Test
    fun `formatFileSize handles petabytes exabytes and Long MAX_VALUE without throwing`() {
        assertEquals("0 B", 0L.formatFileSize())
        assertEquals("1 PB", (1L shl 50).formatFileSize())
        assertEquals("1 EB", (1L shl 60).formatFileSize())
        assertEquals("8 EB", Long.MAX_VALUE.formatFileSize())
    }
}
