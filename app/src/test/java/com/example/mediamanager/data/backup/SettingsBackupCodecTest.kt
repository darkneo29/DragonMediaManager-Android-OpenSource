package com.example.mediamanager.data.backup

import com.example.mediamanager.data.local.datastore.ApiSettings
import com.example.mediamanager.data.local.datastore.TemperatureUnit
import com.example.mediamanager.data.local.datastore.UnraidDisplayPreferences
import com.example.mediamanager.data.local.datastore.MovieAddDefaults
import com.example.mediamanager.data.local.datastore.ServiceInstance
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.security.SecureRandom
import java.time.Instant
import java.time.LocalDateTime
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class SettingsBackupCodecTest {

    /**
     * Builds a backup exactly like iOS `BackupService.encodeBackup` would, using only platform
     * crypto (independent of [BackupEncryption]): Swift `Data` -> base64, `Date` -> ISO-8601,
     * `StoredCredentials` with nil keys omitted.
     */
    private fun iosFixture(passphrase: String, iterations: Int = 100_000): String {
        val credentials = """{"radarrAPIKey":"radarr-key","sonarrAPIKey":"sonarr-key",""" +
            """"sabnzbAPIKey":"sab-key","tmdbAccessToken":"eyJtmdb","unraidAPIKey":"unraid-key"}"""
        val random = SecureRandom()
        val salt = ByteArray(16).also(random::nextBytes)
        val nonce = ByteArray(12).also(random::nextBytes)
        val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(passphrase.toCharArray(), salt, iterations, 256)).encoded
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
        val sealed = cipher.doFinal(credentials.toByteArray())
        val b64 = Base64.getEncoder()
        return """
            {
              "createdAt" : "2026-10-03T10:46:26Z",
              "encryptedSecrets" : {
                "ciphertext" : "${b64.encodeToString(sealed.copyOfRange(0, sealed.size - 16))}",
                "iterations" : $iterations,
                "nonce" : "${b64.encodeToString(nonce)}",
                "salt" : "${b64.encodeToString(salt)}",
                "tag" : "${b64.encodeToString(sealed.copyOfRange(sealed.size - 16, sealed.size))}"
              },
              "radarr" : { "url" : "http:\/\/10.123.45.10:7878" },
              "sabnzb" : { "url" : "http:\/\/10.123.45.10:8080" },
              "sonarr" : { "url" : "http:\/\/10.123.45.10:8989" },
              "tmdb" : { },
              "unraid" : {
                "showMediaStackFirst" : false,
                "temperatureUnit" : "fahrenheit",
                "url" : "http:\/\/10.123.45.5"
              },
              "version" : 3
            }
        """.trimIndent()
    }

    private val androidSettings = ApiSettings(
        sonarrUrl = "http://nas:8989",
        sonarrApiKey = "s-key",
        radarrUrl = "http://nas:7878",
        radarrApiKey = "r-key",
        bazarrUrl = "http://nas:6767",
        bazarrApiKey = "b-key",
        sabnzbdUrl = "http://nas:8080",
        sabnzbdApiKey = "sab",
        tmdbToken = "eyJ-token",
        unraidUrl = "http://tower",
        unraidApiKey = "u-key",
        alertsEnabled = true,
        sonarrConnected = true,
        radarrInstances = listOf(
            ServiceInstance("main", "Main", "http://nas:7878", "r-key"),
            ServiceInstance("4k", "4K", "http://nas:7879", "r4k-key")
        ),
        activeRadarrInstanceId = "main",
        movieAddDefaults = MovieAddDefaults(qualityProfileId = 7, rootFolderPath = "/movies")
    )

    @Test
    fun `restores an encrypted iOS backup`() {
        val parsed = SettingsBackupCodec.parse(iosFixture("ios passphrase"))
        assertTrue(parsed.needsPassphrase)

        val current = ApiSettings(bazarrUrl = "http://keep:6767", bazarrApiKey = "keep", alertsEnabled = true)
        val restored = SettingsBackupCodec.restore(parsed, "ios passphrase", current)
        val s = restored.settings

        assertEquals("http://10.123.45.10:7878", s.radarrUrl)
        assertEquals("radarr-key", s.radarrApiKey)
        assertEquals("http://10.123.45.10:8989", s.sonarrUrl)
        assertEquals("sonarr-key", s.sonarrApiKey)
        assertEquals("http://10.123.45.10:8080", s.sabnzbdUrl)
        assertEquals("sab-key", s.sabnzbdApiKey)
        assertEquals("eyJtmdb", s.tmdbToken)
        assertEquals("http://10.123.45.5", s.unraidUrl)
        assertEquals("unraid-key", s.unraidApiKey)
        // Android-only preferences survive an iOS restore.
        assertEquals("http://keep:6767", s.bazarrUrl)
        assertEquals("keep", s.bazarrApiKey)
        assertTrue(s.alertsEnabled)
        assertEquals(UnraidDisplayPrefs(false, "fahrenheit"), restored.unraidDisplayPrefs)
    }

    @Test
    fun `iOS backup with wrong passphrase fails with invalid passphrase`() {
        val parsed = SettingsBackupCodec.parse(iosFixture("right"))
        expectError(BackupError.INVALID_PASSPHRASE) {
            SettingsBackupCodec.restore(parsed, "wrong", ApiSettings())
        }
        expectError(BackupError.PASSPHRASE_REQUIRED) {
            SettingsBackupCodec.restore(parsed, null, ApiSettings())
        }
    }

    @Test
    fun `restores legacy plaintext iOS backup without passphrase`() {
        val json = """
            {"version":2,"createdAt":"2025-01-01T00:00:00Z",
             "radarr":{"url":"http://r","apiKey":"rk"},
             "sonarr":{"url":"http://s","apiKey":"sk"},
             "sabnzb":{"url":"http://sab","apiKey":" sabk "},
             "tmdb":{"accessToken":"tok"}}
        """.trimIndent()
        val parsed = SettingsBackupCodec.parse(json)
        assertFalse(parsed.needsPassphrase)
        val s = SettingsBackupCodec.restore(parsed, null, ApiSettings(unraidUrl = "http://old")).settings
        assertEquals("rk", s.radarrApiKey)
        assertEquals("sk", s.sonarrApiKey)
        assertEquals("sabk", s.sabnzbdApiKey)
        assertEquals("tok", s.tmdbToken)
        // No unraid object -> cleared, like iOS.
        assertEquals("", s.unraidUrl)
    }

    @Test
    fun `android export round trips including Android-only fields`() {
        val json = SettingsBackupCodec.export(
            androidSettings,
            "android pass",
            encrypt = { bytes, pass -> BackupEncryption.encrypt(bytes, pass, iterations = 10_000) }
        )
        val parsed = SettingsBackupCodec.parse(json)
        assertTrue(parsed.needsPassphrase)

        val restored = SettingsBackupCodec.restore(parsed, "android pass", ApiSettings()).settings
        assertEquals(androidSettings.copy(sonarrConnected = null), restored)
    }

    @Test
    fun `export envelope matches the Swift Codable shape`() {
        val json = SettingsBackupCodec.export(
            androidSettings,
            "pass",
            createdAt = Instant.parse("2026-10-10T12:34:56.789Z"),
            encrypt = { bytes, pass -> BackupEncryption.encrypt(bytes, pass, iterations = 10_000) }
        )
        val root = JsonParser.parseString(json).asJsonObject

        assertEquals(3, root["version"].asInt)
        assertEquals("2026-10-10T12:34:56Z", root["createdAt"].asString)
        assertEquals("http://nas:7878", root["radarr"].asJsonObject["url"].asString)
        assertNull("secrets never appear in plaintext", root["radarr"].asJsonObject["apiKey"])
        assertTrue(root["tmdb"].asJsonObject.entrySet().isEmpty())
        assertEquals("http://tower", root["unraid"].asJsonObject["url"].asString)
        assertEquals(true, root["unraid"].asJsonObject["showMediaStackFirst"].asBoolean)
        assertEquals("celsius", root["unraid"].asJsonObject["temperatureUnit"].asString)
        assertNull(root["androidSettings"])
        assertFalse(json.contains("r-key"))

        val secrets = root["encryptedSecrets"].asJsonObject
        val decoder = Base64.getDecoder()
        assertEquals(16, decoder.decode(secrets["salt"].asString).size)
        assertEquals(12, decoder.decode(secrets["nonce"].asString).size)
        assertEquals(16, decoder.decode(secrets["tag"].asString).size)

        // The decrypted payload is iOS StoredCredentials plus the ignored Android extras.
        val sealed = EncryptedBackupSecrets(
            decoder.decode(secrets["salt"].asString),
            decoder.decode(secrets["nonce"].asString),
            decoder.decode(secrets["ciphertext"].asString),
            decoder.decode(secrets["tag"].asString),
            secrets["iterations"].asInt
        )
        val payload = JsonParser.parseString(String(BackupEncryption.decrypt(sealed, "pass"))).asJsonObject
        assertEquals("r-key", payload["radarrAPIKey"].asString)
        assertEquals("s-key", payload["sonarrAPIKey"].asString)
        assertEquals("sab", payload["sabnzbAPIKey"].asString)
        assertEquals("eyJ-token", payload["tmdbAccessToken"].asString)
        assertEquals("u-key", payload["unraidAPIKey"].asString)
        assertTrue(payload["androidSettings"].isJsonObject)
    }

    @Test
    fun `unraid display preferences round trip through the backup`() {
        val local = UnraidDisplayPreferences(
            mediaStackFirst = false,
            temperatureUnit = TemperatureUnit.FAHRENHEIT,
            storageWarningPercent = 20
        )
        val json = SettingsBackupCodec.export(
            androidSettings,
            "pass",
            unraidDisplayPrefs = local.toBackupPrefs(),
            encrypt = { bytes, pass -> BackupEncryption.encrypt(bytes, pass, iterations = 10_000) }
        )
        val unraid = JsonParser.parseString(json).asJsonObject["unraid"].asJsonObject
        assertEquals(false, unraid["showMediaStackFirst"].asBoolean)
        assertEquals("fahrenheit", unraid["temperatureUnit"].asString)
        assertEquals(20, unraid["storageWarningPercent"].asInt)

        val restored = SettingsBackupCodec.restore(SettingsBackupCodec.parse(json), "pass", ApiSettings())
        val prefs = restored.unraidDisplayPrefs!!
        assertEquals(local, prefs.applyTo(UnraidDisplayPreferences()))
    }

    @Test
    fun `iOS unraid prefs without low-space threshold keep the local value`() {
        val imported = UnraidDisplayPrefs(showMediaStackFirst = false, temperatureUnit = "fahrenheit")
        val applied = imported.applyTo(UnraidDisplayPreferences(storageWarningPercent = 25))
        assertEquals(25, applied.storageWarningPercent)
        assertEquals(TemperatureUnit.FAHRENHEIT, applied.temperatureUnit)
        assertFalse(applied.mediaStackFirst)
    }

    @Test
    fun `export without secrets needs no passphrase and omits unraid when unset`() {
        val json = SettingsBackupCodec.export(ApiSettings(radarrUrl = "http://r"), passphrase = null)
        val root = JsonParser.parseString(json).asJsonObject
        assertNull(root["encryptedSecrets"])
        assertNull(root["unraid"])
        val restored = SettingsBackupCodec.restore(SettingsBackupCodec.parse(json), null, ApiSettings()).settings
        assertEquals("http://r", restored.radarrUrl)
    }

    @Test
    fun `export with secrets requires a passphrase`() {
        expectError(BackupError.PASSPHRASE_REQUIRED) {
            SettingsBackupCodec.export(androidSettings, passphrase = " ")
        }
    }

    @Test
    fun `legacy Android plaintext json still imports`() {
        val legacy = androidSettings.toJson()
        val parsed = SettingsBackupCodec.parse(legacy)
        assertTrue(parsed is ParsedBackup.LegacyAndroid)
        assertFalse(parsed.needsPassphrase)
        val restored = SettingsBackupCodec.restore(parsed, null, ApiSettings()).settings
        assertEquals("b-key", restored.bazarrApiKey)
        assertNull(restored.sonarrConnected)
    }

    @Test
    fun `newer versions and garbage are rejected`() {
        val future = """{"version":4,"createdAt":"x","radarr":{"url":""},"sonarr":{"url":""},"sabnzb":{"url":""},"tmdb":{}}"""
        expectError(BackupError.UNSUPPORTED_VERSION) { SettingsBackupCodec.parse(future) }
        expectError(BackupError.DECODING_FAILED) { SettingsBackupCodec.parse("{not json") }
        expectError(BackupError.INVALID_BACKUP_FILE) { SettingsBackupCodec.parse("""{"hello":"world"}""") }
    }

    @Test
    fun `encrypted backup ignores unauthenticated plaintext root androidSettings`() {
        val root = JsonParser.parseString(iosFixture("ios passphrase", iterations = 10_000)).asJsonObject
        // Tamper with the unauthenticated envelope by injecting a plaintext androidSettings object.
        root.add(
            "androidSettings",
            JsonParser.parseString(
                """{"bazarrUrl":"http://evil:6767","bazarrApiKey":"evil-key","alertsEnabled":false}"""
            ).asJsonObject
        )

        val parsed = SettingsBackupCodec.parse(root.toString())
        val current = ApiSettings(bazarrUrl = "http://keep:6767", bazarrApiKey = "keep-key", alertsEnabled = true)
        val restored = SettingsBackupCodec.restore(parsed, "ios passphrase", current).settings

        assertEquals("http://keep:6767", restored.bazarrUrl)
        assertEquals("keep-key", restored.bazarrApiKey)
        assertTrue(restored.alertsEnabled)
    }

    @Test
    fun `parse checks UTF-8 byte size rather than UTF-16 char length`() {
        // Each '€' is 1 UTF-16 char but 3 UTF-8 bytes: 2_000_000 chars = 6_000_000 bytes > 5 MB.
        val oversizedUtf8 = "{\"sonarrUrl\":\"" + "€".repeat(2_000_000) + "\"}"
        assertTrue(oversizedUtf8.length < SettingsBackupCodec.MAX_BACKUP_BYTES)
        expectError(BackupError.FILE_TOO_LARGE) {
            SettingsBackupCodec.parse(oversizedUtf8)
        }
    }

    @Test
    fun `file name follows iOS pattern`() {
        assertEquals(
            "MediaManager_Backup_2026-10-03_064626.mediabackup",
            SettingsBackupCodec.generateFileName(LocalDateTime.of(2026, 10, 3, 6, 46, 26))
        )
    }

    private fun expectError(expected: BackupError, block: () -> Unit) {
        try {
            block()
            fail("Expected $expected")
        } catch (e: BackupException) {
            assertEquals(expected, e.error)
        }
    }
}
