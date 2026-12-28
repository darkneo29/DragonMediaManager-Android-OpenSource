package com.example.mediamanager.car

import com.example.mediamanager.data.local.datastore.ApiSettings
import com.example.mediamanager.data.local.datastore.MovieAddDefaults
import com.example.mediamanager.data.local.datastore.SeriesAddDefaults
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CarModelsTest {

    @Test
    fun movieSearchResultParsesNumericPayloadAndExistingState() {
        val result = CarSearchResult.fromPayload(
            CarMediaType.MOVIE,
            mapOf(
                "id" to 42.0,
                "tmdbId" to 1234.0,
                "title" to "The Odyssey",
                "year" to 2026.0
            )
        )

        assertEquals(1234, result?.sourceId)
        assertEquals(2026, result?.year)
        assertTrue(result?.isAlreadyAdded == true)
    }

    @Test
    fun tvSearchResultRequiresTvdbId() {
        val result = CarSearchResult.fromPayload(
            CarMediaType.TV_SHOW,
            mapOf("title" to "Silo", "year" to 2023)
        )

        assertNull(result)
    }

    @Test
    fun addReadinessRequiresConfigurationAndSavedDefaults() {
        val configuredWithoutDefaults = ApiSettings(
            radarrUrl = "https://radarr.example",
            radarrApiKey = "key"
        )
        assertFalse(configuredWithoutDefaults.addReadiness(CarMediaType.MOVIE).isReady)

        val ready = configuredWithoutDefaults.copy(
            movieAddDefaults = MovieAddDefaults(qualityProfileId = 1, rootFolderPath = "/movies"),
            sonarrUrl = "https://sonarr.example",
            sonarrApiKey = "key",
            seriesAddDefaults = SeriesAddDefaults(qualityProfileId = 2, rootFolderPath = "/tv")
        )
        assertTrue(ready.addReadiness(CarMediaType.MOVIE).isReady)
        assertTrue(ready.addReadiness(CarMediaType.TV_SHOW).isReady)
    }

    @Test
    fun blankTitleIsFilteredOutFromSearchPayload() {
        val result = CarSearchResult.fromPayload(
            CarMediaType.MOVIE,
            mapOf("tmdbId" to 603, "title" to "   ")
        )
        assertNull(result)
    }
}
