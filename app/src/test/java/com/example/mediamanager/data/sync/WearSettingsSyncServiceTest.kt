package com.example.mediamanager.data.sync

import com.example.mediamanager.data.local.datastore.ApiSettings
import com.example.mediamanager.data.local.datastore.MovieAddDefaults
import com.example.mediamanager.data.local.datastore.SeriesAddDefaults
import com.google.android.gms.wearable.DataMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WearSettingsSyncServiceTest {

    @Test
    fun populateDataMapOmitsBlankOrNullAddDefaultsSoWatchDefaultsAreNotWiped() {
        val dataMap = DataMap()
        val settings = ApiSettings(
            radarrUrl = "http://radarr.local",
            radarrApiKey = "r-key",
            sonarrUrl = "http://sonarr.local",
            sonarrApiKey = "s-key",
            movieAddDefaults = MovieAddDefaults(qualityProfileId = null, rootFolderPath = "   "),
            seriesAddDefaults = SeriesAddDefaults(qualityProfileId = 0, rootFolderPath = "")
        )

        WearSettingsSyncService.populateDataMap(dataMap, settings, nowMillis = 42L)

        assertEquals("http://radarr.local", dataMap.getString("radarrUrl"))
        assertEquals(42L, dataMap.getLong("timestamp"))
        assertFalse(dataMap.containsKey("radarrDefaultQualityProfileId"))
        assertFalse(dataMap.containsKey("radarrDefaultRootFolderPath"))
        assertFalse(dataMap.containsKey("sonarrDefaultQualityProfileId"))
        assertFalse(dataMap.containsKey("sonarrDefaultRootFolderPath"))
    }

    @Test
    fun populateDataMapIncludesConfiguredAddDefaults() {
        val dataMap = DataMap()
        val settings = ApiSettings(
            movieAddDefaults = MovieAddDefaults(qualityProfileId = 4, rootFolderPath = " /movies "),
            seriesAddDefaults = SeriesAddDefaults(qualityProfileId = 7, rootFolderPath = "/tv")
        )

        WearSettingsSyncService.populateDataMap(dataMap, settings, nowMillis = 99L)

        assertTrue(dataMap.containsKey("radarrDefaultQualityProfileId"))
        assertEquals(4, dataMap.getInt("radarrDefaultQualityProfileId"))
        assertEquals("/movies", dataMap.getString("radarrDefaultRootFolderPath"))
        assertEquals(7, dataMap.getInt("sonarrDefaultQualityProfileId"))
        assertEquals("/tv", dataMap.getString("sonarrDefaultRootFolderPath"))
    }
}
