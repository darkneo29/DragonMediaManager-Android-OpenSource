package com.example.mediamanager.data.local.datastore

import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.mediamanager.testutil.MemoryPreferences
import com.example.mediamanager.testutil.testSecretCipher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SecretStorageTest {

    @Test
    fun aesGcmRoundTripsAndUsesRandomIv() {
        val cipher = testSecretCipher()
        val first = cipher.encrypt("super-secret")
        val second = cipher.encrypt("super-secret")

        assertTrue(first.startsWith(AesGcmSecretCipher.PREFIX))
        assertNotEquals(first, second)
        assertFalse(first.contains("super-secret"))
        assertEquals("super-secret", cipher.decrypt(first))
        assertEquals("super-secret", cipher.decrypt(second))
    }

    @Test
    fun decryptRejectsWrongKeyTamperingAndGarbage() {
        val cipher = testSecretCipher()
        val encoded = cipher.encrypt("token")

        assertNull(testSecretCipher().decrypt(encoded))
        val tampered = encoded.dropLast(2) + if (encoded.endsWith("AA")) "BB" else "AA"
        assertNull(cipher.decrypt(tampered))
        assertNull(cipher.decrypt("plaintext-value"))
        assertNull(cipher.decrypt("v1:not base64!!"))
    }

    @Test
    fun migrateEncryptsPlaintextAndDeletesIt() {
        val secrets = SecretPreferences(testSecretCipher())
        val prefs = mutablePreferencesOf(
            stringPreferencesKey("sonarr_api_key") to "sonarr-key",
            stringPreferencesKey("tmdb_token") to "tmdb-token",
            stringPreferencesKey("sonarr_url") to "http://nas:8989"
        )

        assertTrue(secrets.needsMigration(prefs))
        assertEquals(2, secrets.migrate(prefs))

        assertFalse(secrets.needsMigration(prefs))
        assertNull(prefs[SecretPreferences.SONARR_API_KEY.legacyPlaintextKey])
        assertNull(prefs[SecretPreferences.TMDB_TOKEN.legacyPlaintextKey])
        assertNotEquals("sonarr-key", prefs[SecretPreferences.SONARR_API_KEY.encryptedKey])
        assertEquals("sonarr-key", secrets.read(prefs, SecretPreferences.SONARR_API_KEY))
        assertEquals("tmdb-token", secrets.read(prefs, SecretPreferences.TMDB_TOKEN))
        // Non-secret values are untouched.
        assertEquals("http://nas:8989", prefs[stringPreferencesKey("sonarr_url")])
    }

    @Test
    fun encryptedValueWinsOverStalePlaintext() {
        val secrets = SecretPreferences(testSecretCipher())
        val prefs = mutablePreferencesOf()
        secrets.write(prefs, SecretPreferences.RADARR_API_KEY, "new-key")
        prefs[SecretPreferences.RADARR_API_KEY.legacyPlaintextKey] = "old-key"

        secrets.migrate(prefs)

        assertEquals("new-key", secrets.read(prefs, SecretPreferences.RADARR_API_KEY))
        assertNull(prefs[SecretPreferences.RADARR_API_KEY.legacyPlaintextKey])
    }

    @Test
    fun readFallsBackToPlaintextAndUnreadableCiphertextBecomesBlank() {
        val prefs = mutablePreferencesOf(stringPreferencesKey("unraid_api_key") to "legacy")
        val secrets = SecretPreferences(testSecretCipher())
        assertEquals("legacy", secrets.read(prefs, SecretPreferences.UNRAID_API_KEY))

        secrets.write(prefs, SecretPreferences.UNRAID_API_KEY, "secret")
        val otherDevice = SecretPreferences(testSecretCipher())
        assertEquals("", otherDevice.read(prefs, SecretPreferences.UNRAID_API_KEY))
    }

    @Test
    fun settingsDataStoreMigratesOnFirstReadAndKeepsPublicApi() = runBlocking {
        val memory = MemoryPreferences()
        memory.updateData {
            mutablePreferencesOf(
                stringPreferencesKey("radarr_url") to "http://nas:7878",
                stringPreferencesKey("radarr_api_key") to "radarr-key",
                stringPreferencesKey("sonarr_instances") to
                    """[{"id":"a","name":"Main","url":"http://nas:8989","apiKey":"instance-key"}]"""
            )
        }
        val store = SettingsDataStore(memory, testSecretCipher())

        val settings = store.apiSettings.first()
        assertEquals("radarr-key", settings.radarrApiKey)
        assertEquals("instance-key", settings.sonarrInstances.single().apiKey)

        val onDisk = memory.data.value
        assertNull(onDisk[stringPreferencesKey("radarr_api_key")])
        assertNull(onDisk[stringPreferencesKey("sonarr_instances")])
        assertFalse(onDisk.asMap().values.any { it.toString().contains("radarr-key") })
        assertFalse(onDisk.asMap().values.any { it.toString().contains("instance-key") })

        store.updateTmdbSettings("tmdb")
        assertEquals("tmdb", store.apiSettings.first().tmdbToken)
        assertFalse(memory.data.value.asMap().values.any { it == "tmdb" })
    }

    @Test
    fun migrateKeepsPlaintextWhenCipherCannotDecryptEncryptedOutput() {
        val brokenCipher = object : SecretCipher {
            override fun encrypt(plaintext: String): String = "v1:broken"
            override fun decrypt(encoded: String): String? = null
        }
        val secrets = SecretPreferences(brokenCipher)
        val prefs = mutablePreferencesOf(stringPreferencesKey("radarr_api_key") to "keep-me")

        assertEquals(0, secrets.migrate(prefs))
        assertEquals("keep-me", prefs[SecretPreferences.RADARR_API_KEY.legacyPlaintextKey])
        assertNull(prefs[SecretPreferences.RADARR_API_KEY.encryptedKey])
    }

    @Test
    fun migrateReEncryptsPlaintextWhenExistingEncryptedCopyIsCorrupt() {
        val secrets = SecretPreferences(testSecretCipher())
        val prefs = mutablePreferencesOf(
            SecretPreferences.RADARR_API_KEY.legacyPlaintextKey to "good-plaintext",
            SecretPreferences.RADARR_API_KEY.encryptedKey to "v1:corrupted-ciphertext"
        )

        assertEquals(1, secrets.migrate(prefs))
        assertNull(prefs[SecretPreferences.RADARR_API_KEY.legacyPlaintextKey])
        assertEquals("good-plaintext", secrets.read(prefs, SecretPreferences.RADARR_API_KEY))
    }

    @Test
    fun writeEnforcesDecryptCacheBound() {
        val secrets = SecretPreferences(testSecretCipher())
        val prefs = mutablePreferencesOf()
        repeat(100) { index ->
            secrets.write(prefs, SecretPreferences.RADARR_API_KEY, "secret-$index")
        }
        assertTrue(secrets.cacheSizeForTesting() <= 64)
    }

    @Test
    fun clearAllSettingsPreservesUnrelatedDataStoreKeys() = runBlocking {
        val memory = MemoryPreferences()
        val otherKey = stringPreferencesKey("unrelated_store_key")
        val store = SettingsDataStore(memory, testSecretCipher())
        store.updateRadarrSettings("http://radarr.test", "secret-key")
        memory.updateData { prefs ->
            prefs.toMutablePreferences().apply { this[otherKey] = "keep-this" }
        }

        store.clearAllSettings()

        assertEquals("", store.apiSettings.first().radarrUrl)
        assertEquals("", store.apiSettings.first().radarrApiKey)
        assertEquals("keep-this", memory.data.value[otherKey])
    }
}
