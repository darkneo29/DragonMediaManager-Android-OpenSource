package com.example.mediamanager.data.local.datastore

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ApiSettingsTest {
    @Test
    fun fromJson_usesDefaultAddOptionsWhenBackupDoesNotContainThem() {
        val settings = ApiSettings.fromJson(
            """
            {
              "sonarrUrl": "http://sonarr.local",
              "sonarrApiKey": "sonarr-key",
              "radarrUrl": "http://radarr.local",
              "radarrApiKey": "radarr-key"
            }
            """.trimIndent()
        )

        assertEquals(MovieAddDefaults(), settings?.movieAddDefaults)
        assertEquals(SeriesAddDefaults(), settings?.seriesAddDefaults)
    }

    @Test
    fun toJsonAndFromJson_roundTripsAddDefaults() {
        val original = ApiSettings(
            movieAddDefaults = MovieAddDefaults(
                qualityProfileId = 7,
                rootFolderPath = "/movies/uhd",
                monitorMode = "movieAndCollection",
                minimumAvailability = "inCinemas",
                searchForMovie = false
            ),
            seriesAddDefaults = SeriesAddDefaults(
                qualityProfileId = 4,
                rootFolderPath = "/tv/anime",
                monitorMode = "firstSeason",
                searchForMissingEpisodes = false,
                searchForCutoffUnmetEpisodes = true,
                seriesType = "anime",
                seasonFolder = false,
                monitorNewItems = "none"
            )
        )

        val restored = ApiSettings.fromJson(original.toJson())

        assertEquals(original.movieAddDefaults, restored?.movieAddDefaults)
        assertEquals(original.seriesAddDefaults, restored?.seriesAddDefaults)
    }

    @Test
    fun fromJson_returnsNullForMalformedAddDefaults() {
        val settings = ApiSettings.fromJson(
            """
            {
              "movieAddDefaults": {
                "qualityProfileId": "not-a-number"
              }
            }
            """.trimIndent()
        )

        assertNull(settings)
    }

    @Test
    fun toJsonAndFromJson_roundTripsMultipleArrInstances() {
        val original = ApiSettings(
            sonarrInstances = listOf(
                ServiceInstance("sonarr-hd", "HD", "https://sonarr-hd.local", "key-hd"),
                ServiceInstance("sonarr-uhd", "UHD", "https://sonarr-uhd.local", "key-uhd")
            ),
            radarrInstances = listOf(
                ServiceInstance("radarr-main", "Main", "https://radarr.local", "key-main")
            ),
            activeSonarrInstanceId = "sonarr-uhd",
            activeRadarrInstanceId = "radarr-main"
        )

        val restored = ApiSettings.fromJson(original.toJson())

        assertEquals(original.sonarrInstances, restored?.sonarrInstances)
        assertEquals(original.radarrInstances, restored?.radarrInstances)
        assertEquals("sonarr-uhd", restored?.activeSonarrInstanceId)
        assertEquals("radarr-main", restored?.activeRadarrInstanceId)
    }

    @Test
    fun fromJson_handlesMalformedTypesWithoutThrowing() {
        assertNull(ApiSettings.fromJson("[1, 2, 3]"))
        assertNull(ApiSettings.fromJson("null"))
        assertNull(ApiSettings.fromJson("""{"movieAddDefaults":{"qualityProfileId":{"bad":1}}}"""))

        val withWeirdFields = ApiSettings.fromJson(
            """
            {
              "sonarrUrl": {"nested": true},
              "alertsEnabled": [1, 2],
              "sonarrConnected": {"x": 1},
              "sonarrInstances": "not-an-array",
              "radarrInstances": null
            }
            """.trimIndent()
        )
        assertEquals("", withWeirdFields?.sonarrUrl)
        assertEquals(false, withWeirdFields?.alertsEnabled)
        assertNull(withWeirdFields?.sonarrConnected)
        assertEquals(emptyList<ServiceInstance>(), withWeirdFields?.sonarrInstances)
        assertEquals(emptyList<ServiceInstance>(), withWeirdFields?.radarrInstances)
    }
}
