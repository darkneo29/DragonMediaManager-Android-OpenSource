package com.example.mediamanager.ui.screens.settings

import com.example.mediamanager.data.local.datastore.ApiSettings
import com.example.mediamanager.testutil.testSettingsDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsDraftTest {
    @Test fun onlyLoadedIdleFormsMaySave() {
        val loaded = SettingsUiState(loaded = true)
        assertFalse(SettingsUiState().canSave)
        assertTrue(loaded.canSave)
        assertFalse(loaded.copy(isTesting = TestingService.RADARR).canSave)
        assertFalse(loaded.copy(isSaving = true).canSave)
        assertFalse(loaded.copy(isRestoringSettings = true).canSave)
    }

    @Test fun instanceSwitchPreservesOtherEditsAndDetectsConflicts() {
        val before = ApiSettings(radarrUrl = "https://a.example")
        val after = before.copy(radarrUrl = "https://b.example", activeRadarrInstanceId = "b")
        val draft = SettingsUiState(radarrUrl = before.radarrUrl, sonarrUrl = "https://draft.example",
            radarrTestResult = TestResult(true, "Connected"))
        val merged = requireNotNull(draft.withLatestInstances(before, after))
        assertTrue(merged.sonarrUrl == draft.sonarrUrl)
        assertTrue(merged.radarrUrl == after.radarrUrl)
        assertTrue(merged.radarrTestResult == null)
        assertTrue(draft.copy(radarrApiKey = "draft").withLatestInstances(before, after) == null)
    }

    @Test fun switchingInstancesOrCredentialsInvalidatesTheOldForm() {
        val initial = ApiSettings(radarrUrl = "https://a.example", radarrApiKey = "a")
        assertTrue(initial.sameServiceConfiguration(initial.copy(radarrConnected = true)))
        listOf(
            initial.copy(activeRadarrInstanceId = "other"),
            initial.copy(activeSonarrInstanceId = "other"),
            initial.copy(radarrUrl = "https://b.example"),
            initial.copy(radarrApiKey = "b"),
            initial.copy(sonarrApiKey = "b"),
            initial.copy(bazarrApiKey = "b"),
            initial.copy(sabnzbdApiKey = "b"),
            initial.copy(unraidApiKey = "b"),
            initial.copy(tmdbToken = "b")
        ).forEach { assertFalse(initial.sameServiceConfiguration(it)) }
    }

    @Test fun unraidTestRequiresCompleteAndValidCredentials() {
        val draft = SettingsUiState(loaded = true, unraidUrl = "  https://tower.local/unraid/// ", unraidApiKey = "fixture")
        assertTrue(draft.canTestUnraid)
        assertEquals("https://tower.local/unraid", draft.normalizedUnraidUrl)
        assertFalse(draft.copy(unraidApiKey = " ").canTestUnraid)
        assertFalse(draft.copy(isTesting = TestingService.UNRAID).canTestUnraid)
        listOf("http://tower.local\\path", "http://", "http:///missing", "tower.local", "https://host/a b",
            "http://user@example.com", "https://tower?q=x", "https://tower#fragment").forEach { value ->
            assertFalse(value, draft.copy(unraidUrl = value).canTestUnraid)
        }
    }

    @Test fun unraidSaveDoesNotOverwriteOtherServicesOrAcceptAStaleTest() = runTest {
        val store = testSettingsDataStore()
        val initial = ApiSettings(sonarrUrl = "https://series.local", sonarrApiKey = "fixture")
        store.updateAllSettings(initial)
        val before = store.apiSettings.first()
        assertTrue(store.updateUnraidSettings("https://tower.local", "one", true, before))
        assertFalse(store.updateUnraidSettings("https://old.local", "two", true, before))
        val after = store.apiSettings.first()
        assertEquals("https://tower.local", after.unraidUrl)
        assertEquals("one", after.unraidApiKey)
        assertEquals(true, after.unraidConnected)
        assertEquals(before.sonarrUrl, after.sonarrUrl)
        assertEquals(before.sonarrApiKey, after.sonarrApiKey)
        val draft = SettingsUiState(sonarrUrl = "https://unsaved.local")
        val merged = requireNotNull(draft.withLatestInstances(before, after))
        assertEquals(after.unraidUrl, merged.unraidUrl)
        assertEquals(draft.sonarrUrl, merged.sonarrUrl)
        assertEquals(null, draft.copy(unraidEdited = true).withLatestInstances(before, after))
    }
}
