package com.example.mediamanager.wear.data.repository

import com.google.gson.Gson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class WearCancellationTest {
    private val cancellation = CancellationException("Search replaced")
    private val settings = object : WearSettingsRepository {
        override val settings: Flow<WearSettings> = flow { throw cancellation }
        override suspend fun updateSettings(settings: WearSettings) = Unit
        override suspend fun saveAddDefaults(mediaType: String, qualityProfileId: Int,
            qualityProfileName: String, rootFolderPath: String) = Unit
    }

    @Test fun `movie lookup propagates cancellation`() = runBlocking {
        try {
            WearRadarrRepositoryImpl(OkHttpClient(), Gson(), settings).lookupMovie("movie")
            fail("Cancellation was swallowed")
        } catch (actual: CancellationException) {
            assertEquals(cancellation.message, actual.message)
        }
    }

    @Test fun `series lookup propagates cancellation`() = runBlocking {
        try {
            WearSonarrRepositoryImpl(OkHttpClient(), Gson(), settings).lookupSeries("series")
            fail("Cancellation was swallowed")
        } catch (actual: CancellationException) {
            assertEquals(cancellation.message, actual.message)
        }
    }
}
