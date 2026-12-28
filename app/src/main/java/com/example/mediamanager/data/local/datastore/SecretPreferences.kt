package com.example.mediamanager.data.local.datastore

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import java.util.concurrent.ConcurrentHashMap

/**
 * A secret preference stored encrypted under [encryptedKey]. [legacyPlaintextKey] is the
 * pre-encryption key, read only as a fallback until migration deletes it.
 */
data class SecretField(
    val legacyPlaintextKey: Preferences.Key<String>,
    val encryptedKey: Preferences.Key<String>
) {
    constructor(name: String) : this(
        legacyPlaintextKey = stringPreferencesKey(name),
        encryptedKey = stringPreferencesKey("${name}_enc")
    )
}

/**
 * Reads/writes secret values in a Preferences DataStore through a [SecretCipher], and migrates
 * legacy plaintext values. Pure JVM so it can be unit tested with a software key.
 */
class SecretPreferences(private val cipher: SecretCipher) {

    // Decrypting through the Keystore is comparatively slow; cache by ciphertext.
    private val decryptCache = ConcurrentHashMap<String, String>()

    /**
     * Returns the decrypted value of [field], falling back to the legacy plaintext value.
     * Returns "" when the stored ciphertext cannot be decrypted (e.g. the Keystore key was lost).
     */
    fun read(preferences: Preferences, field: SecretField): String? {
        val encrypted = preferences[field.encryptedKey]
        if (encrypted != null) {
            decryptCache[encrypted]?.let { return it }
            val plaintext = cipher.decrypt(encrypted) ?: return ""
            cachePut(encrypted, plaintext)
            return plaintext
        }
        return preferences[field.legacyPlaintextKey]
    }

    /** Stores [value] encrypted and removes any plaintext copy. Blank values remove the secret. */
    fun write(preferences: MutablePreferences, field: SecretField, value: String) {
        preferences.remove(field.legacyPlaintextKey)
        if (value.isEmpty()) {
            preferences.remove(field.encryptedKey)
        } else {
            val encrypted = cipher.encrypt(value)
            cachePut(encrypted, value)
            preferences[field.encryptedKey] = encrypted
        }
    }

    /** True if any of [fields] still has a plaintext value on disk. */
    fun needsMigration(preferences: Preferences, fields: List<SecretField> = ALL_FIELDS): Boolean =
        fields.any { preferences.contains(it.legacyPlaintextKey) }

    /**
     * Encrypts every legacy plaintext secret in [fields] and deletes the plaintext key only after
     * verifying the encrypted value can be decrypted. An existing valid encrypted value wins over
     * a stale plaintext one.
     * @return number of fields migrated
     */
    fun migrate(preferences: MutablePreferences, fields: List<SecretField> = ALL_FIELDS): Int {
        var migrated = 0
        fields.forEach { field ->
            val plaintext = preferences[field.legacyPlaintextKey] ?: return@forEach
            val existingEncrypted = preferences[field.encryptedKey]
            if (existingEncrypted != null && cipher.decrypt(existingEncrypted) != null) {
                preferences.remove(field.legacyPlaintextKey)
                migrated++
            } else if (plaintext.isEmpty()) {
                preferences.remove(field.legacyPlaintextKey)
                if (existingEncrypted != null) {
                    preferences.remove(field.encryptedKey)
                }
                migrated++
            } else {
                val encrypted = cipher.encrypt(plaintext)
                if (cipher.decrypt(encrypted) != null) {
                    cachePut(encrypted, plaintext)
                    preferences[field.encryptedKey] = encrypted
                    preferences.remove(field.legacyPlaintextKey)
                    migrated++
                }
            }
        }
        return migrated
    }

    private fun cachePut(encrypted: String, plaintext: String) {
        if (decryptCache.size >= MAX_CACHE_ENTRIES) {
            decryptCache.clear()
        }
        decryptCache[encrypted] = plaintext
    }

    internal fun cacheSizeForTesting(): Int = decryptCache.size

    companion object {
        private const val MAX_CACHE_ENTRIES = 64

        val SONARR_API_KEY = SecretField("sonarr_api_key")
        val RADARR_API_KEY = SecretField("radarr_api_key")
        val BAZARR_API_KEY = SecretField("bazarr_api_key")
        val SABNZBD_API_KEY = SecretField("sabnzbd_api_key")
        val TMDB_TOKEN = SecretField("tmdb_token")
        val UNRAID_API_KEY = SecretField("unraid_api_key")

        /** Multi-instance lists are JSON containing per-instance API keys; the whole JSON is encrypted. */
        val SONARR_INSTANCES = SecretField("sonarr_instances")
        val RADARR_INSTANCES = SecretField("radarr_instances")

        val ALL_FIELDS: List<SecretField> = listOf(
            SONARR_API_KEY,
            RADARR_API_KEY,
            BAZARR_API_KEY,
            SABNZBD_API_KEY,
            TMDB_TOKEN,
            UNRAID_API_KEY,
            SONARR_INSTANCES,
            RADARR_INSTANCES
        )
    }
}
