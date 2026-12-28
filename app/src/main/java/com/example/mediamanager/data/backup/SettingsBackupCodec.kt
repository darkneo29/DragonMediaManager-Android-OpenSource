package com.example.mediamanager.data.backup

import com.example.mediamanager.data.local.datastore.ApiSettings
import com.example.mediamanager.data.local.datastore.TemperatureUnit
import com.example.mediamanager.data.local.datastore.UnraidDisplayPreferences
import com.google.gson.GsonBuilder
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Base64
import okio.utf8Size

/**
 * Unraid display preferences carried in the backup `unraid` object. `showMediaStackFirst` and
 * `temperatureUnit` are iOS fields; `storageWarningPercent` is an Android extension that iOS ignores
 * (null when absent from an imported file, meaning "keep the local value").
 */
data class UnraidDisplayPrefs(
    val showMediaStackFirst: Boolean = true,
    val temperatureUnit: String = "celsius",
    val storageWarningPercent: Int? = null
)

/** Snapshot of the locally stored [UnraidDisplayPreferences] in backup form. */
fun UnraidDisplayPreferences.toBackupPrefs(): UnraidDisplayPrefs = UnraidDisplayPrefs(
    showMediaStackFirst = mediaStackFirst,
    temperatureUnit = temperatureUnit.storageValue,
    storageWarningPercent = storageWarningPercent
)

/** Applies imported backup prefs on top of [current]; a missing low-space value keeps the local one. */
fun UnraidDisplayPrefs.applyTo(current: UnraidDisplayPreferences): UnraidDisplayPreferences = current.copy(
    mediaStackFirst = showMediaStackFirst,
    temperatureUnit = TemperatureUnit.fromStorage(temperatureUnit),
    storageWarningPercent = storageWarningPercent ?: current.storageWarningPercent
)

/** A backup file that has been parsed but not yet applied. */
sealed interface ParsedBackup {
    /** Pre-v3 Android plaintext export (a raw [ApiSettings] JSON object). */
    data class LegacyAndroid(val settings: ApiSettings) : ParsedBackup

    /** iOS-compatible `SettingsBackup` envelope (version <= 3). */
    class Envelope(val root: JsonObject, val version: Int) : ParsedBackup {
        val requiresPassphrase: Boolean
            get() = root.objectOrNull(KEY_ENCRYPTED_SECRETS) != null
    }

    val needsPassphrase: Boolean
        get() = this is Envelope && requiresPassphrase
}

data class RestoredBackup(
    val settings: ApiSettings,
    val unraidDisplayPrefs: UnraidDisplayPrefs?
)

private const val KEY_ENCRYPTED_SECRETS = "encryptedSecrets"
private const val KEY_ANDROID_SETTINGS = "androidSettings"

/**
 * Reads and writes the iOS `SettingsBackup` JSON format (version 3) so a `.mediabackup` file moves
 * between the iOS and Android apps in either direction.
 *
 * Envelope (plaintext, matches Swift `Codable` names):
 * `version`, `createdAt` (ISO-8601, no fractional seconds), `radarr{url}`, `sonarr{url}`,
 * `sabnzb{url}`, `tmdb{}`, optional `unraid{url, showMediaStackFirst, temperatureUnit, storageWarningPercent}` and
 * optional `encryptedSecrets{salt, nonce, ciphertext, tag, iterations}`.
 *
 * The encrypted payload is the iOS `StoredCredentials` JSON (`radarrAPIKey`, `sonarrAPIKey`,
 * `sabnzbAPIKey`, `tmdbAccessToken`, `unraidAPIKey`). Android adds an `androidSettings` object
 * inside that payload holding the full Android configuration (Bazarr, extra instances, add
 * defaults, alerts). Swift's synthesized `Decodable` ignores unknown keys, so iOS restores the
 * file normally and simply skips the Android extras.
 */
object SettingsBackupCodec {
    const val CURRENT_VERSION = 3
    const val FILE_EXTENSION = "mediabackup"
    const val MAX_BACKUP_BYTES = 5 * 1024 * 1024

    private val gson = GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create()
    private val isoFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'")
    private val fileNameFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmmss")

    fun generateFileName(now: LocalDateTime = LocalDateTime.now()): String =
        "MediaManager_Backup_${now.format(fileNameFormatter)}.$FILE_EXTENSION"

    fun hasSecrets(settings: ApiSettings): Boolean =
        listOf(
            settings.radarrApiKey,
            settings.sonarrApiKey,
            settings.sabnzbdApiKey,
            settings.tmdbToken,
            settings.unraidApiKey,
            settings.bazarrApiKey
        ).any { it.isNotBlank() } ||
            (settings.radarrInstances + settings.sonarrInstances).any { it.apiKey.isNotBlank() }

    /**
     * Builds a version 3 backup. A passphrase is required whenever any secret is configured,
     * exactly like iOS `BackupService.createBackup`.
     */
    fun export(
        settings: ApiSettings,
        passphrase: String?,
        createdAt: Instant = Instant.now(),
        unraidDisplayPrefs: UnraidDisplayPrefs = UnraidDisplayPrefs(),
        encrypt: (ByteArray, String) -> EncryptedBackupSecrets = { bytes, pass ->
            BackupEncryption.encrypt(bytes, pass)
        }
    ): String {
        val androidSettings = JsonParser.parseString(settings.withoutConnectionState().toJson()).asJsonObject

        val root = JsonObject()
        root.addProperty("version", CURRENT_VERSION)
        root.addProperty("createdAt", isoFormatter.format(createdAt.truncatedTo(ChronoUnit.SECONDS).atOffset(ZoneOffset.UTC)))
        root.add("radarr", JsonObject().apply { addProperty("url", settings.radarrUrl.trim()) })
        root.add("sonarr", JsonObject().apply { addProperty("url", settings.sonarrUrl.trim()) })
        root.add("sabnzb", JsonObject().apply { addProperty("url", settings.sabnzbdUrl.trim()) })
        root.add("tmdb", JsonObject())
        if (settings.unraidUrl.isNotBlank() || settings.unraidApiKey.isNotBlank()) {
            root.add(
                "unraid",
                JsonObject().apply {
                    addProperty("url", settings.unraidUrl.trim())
                    addProperty("showMediaStackFirst", unraidDisplayPrefs.showMediaStackFirst)
                    addProperty("temperatureUnit", unraidDisplayPrefs.temperatureUnit)
                    unraidDisplayPrefs.storageWarningPercent?.let { addProperty("storageWarningPercent", it) }
                }
            )
        }

        if (hasSecrets(settings)) {
            if (passphrase.isNullOrBlank()) throw BackupException(BackupError.PASSPHRASE_REQUIRED)
            val credentials = JsonObject().apply {
                putSecret("radarrAPIKey", settings.radarrApiKey)
                putSecret("sonarrAPIKey", settings.sonarrApiKey)
                putSecret("sabnzbAPIKey", settings.sabnzbdApiKey)
                putSecret("tmdbAccessToken", settings.tmdbToken)
                putSecret("unraidAPIKey", settings.unraidApiKey)
                add(KEY_ANDROID_SETTINGS, androidSettings)
            }
            val sealed = encrypt(gson.toJson(credentials).toByteArray(Charsets.UTF_8), passphrase)
            root.add(KEY_ENCRYPTED_SECRETS, sealed.toJson())
        } else {
            // Nothing secret to protect: keep Android-only preferences in the clear.
            root.add(KEY_ANDROID_SETTINGS, androidSettings)
        }

        val json = gson.toJson(root)
        if (json.utf8Size() > MAX_BACKUP_BYTES) {
            throw BackupException(BackupError.FILE_TOO_LARGE)
        }
        return json
    }

    /** Parses either an iOS-format envelope or a legacy Android plaintext export. */
    fun parse(json: String): ParsedBackup {
        if (json.length > MAX_BACKUP_BYTES || json.utf8Size() > MAX_BACKUP_BYTES) {
            throw BackupException(BackupError.FILE_TOO_LARGE)
        }
        val root = try {
            JsonParser.parseString(json).takeIf { it.isJsonObject }?.asJsonObject
        } catch (e: JsonParseException) {
            throw BackupException(BackupError.DECODING_FAILED, e)
        } ?: throw BackupException(BackupError.INVALID_BACKUP_FILE)

        val isEnvelope = root.has("version") && root.objectOrNull("radarr") != null
        if (isEnvelope) {
            val version = runCatching { root.get("version").asInt }.getOrNull()
                ?: throw BackupException(BackupError.DECODING_FAILED)
            if (version > CURRENT_VERSION) {
                throw BackupException(
                    BackupError.UNSUPPORTED_VERSION,
                    detail = "Backup version $version is not supported"
                )
            }
            listOf("sonarr", "sabnzb").forEach {
                if (root.objectOrNull(it) == null) throw BackupException(BackupError.DECODING_FAILED)
            }
            return ParsedBackup.Envelope(root, version)
        }

        val looksLikeAndroid = listOf("sonarrUrl", "radarrUrl", "sabnzbdUrl", "tmdbToken", "unraidUrl")
            .any { root.has(it) }
        if (!looksLikeAndroid) throw BackupException(BackupError.INVALID_BACKUP_FILE)
        val settings = ApiSettings.fromJson(json) ?: throw BackupException(BackupError.DECODING_FAILED)
        return ParsedBackup.LegacyAndroid(settings.withoutConnectionState())
    }

    /**
     * Produces the settings to persist. iOS fields in the envelope always win; Android-only fields
     * come from the embedded `androidSettings` when present, otherwise from [current] so restoring
     * an iOS backup keeps local Bazarr / add-default / alert preferences.
     */
    fun restore(
        backup: ParsedBackup,
        passphrase: String?,
        current: ApiSettings,
        decrypt: (EncryptedBackupSecrets, String) -> ByteArray = { secrets, pass ->
            BackupEncryption.decrypt(secrets, pass)
        }
    ): RestoredBackup {
        if (backup is ParsedBackup.LegacyAndroid) return RestoredBackup(backup.settings, null)
        val root = (backup as ParsedBackup.Envelope).root

        val encryptedSecrets = root.objectOrNull(KEY_ENCRYPTED_SECRETS)
        val credentials: JsonObject = encryptedSecrets?.let { encrypted ->
            if (passphrase.isNullOrBlank()) throw BackupException(BackupError.PASSPHRASE_REQUIRED)
            val plaintext = decrypt(encrypted.toEncryptedSecrets(), passphrase)
            try {
                JsonParser.parseString(String(plaintext, Charsets.UTF_8)).asJsonObject
            } catch (e: Exception) {
                throw BackupException(BackupError.INVALID_PASSPHRASE, e)
            }
        } ?: legacyPlaintextCredentials(root)

        // Never fall back to unauthenticated plaintext root.androidSettings when encryptedSecrets is present.
        val embeddedJson = if (encryptedSecrets != null) {
            credentials.objectOrNull(KEY_ANDROID_SETTINGS)
        } else {
            credentials.objectOrNull(KEY_ANDROID_SETTINGS) ?: root.objectOrNull(KEY_ANDROID_SETTINGS)
        }
        val embedded = embeddedJson?.let { ApiSettings.fromJson(it.toString()) }
        val base = (embedded ?: current).withoutConnectionState()

        val unraid = root.objectOrNull("unraid")
        val radarrUrl = root.objectOrNull("radarr").stringValue("url")
        val radarrKey = credentials.secret("radarrAPIKey")
        val sonarrUrl = root.objectOrNull("sonarr").stringValue("url")
        val sonarrKey = credentials.secret("sonarrAPIKey")

        val settings = base.copy(
            radarrUrl = radarrUrl,
            radarrApiKey = radarrKey,
            sonarrUrl = sonarrUrl,
            sonarrApiKey = sonarrKey,
            sabnzbdUrl = root.objectOrNull("sabnzb").stringValue("url"),
            sabnzbdApiKey = credentials.secret("sabnzbAPIKey"),
            tmdbToken = credentials.secret("tmdbAccessToken"),
            unraidUrl = unraid.stringValue("url"),
            unraidApiKey = credentials.secret("unraidAPIKey"),
            radarrInstances = base.radarrInstances.map {
                if (it.id == base.activeRadarrInstanceId) it.copy(url = radarrUrl, apiKey = radarrKey) else it
            },
            sonarrInstances = base.sonarrInstances.map {
                if (it.id == base.activeSonarrInstanceId) it.copy(url = sonarrUrl, apiKey = sonarrKey) else it
            }
        )

        val prefs = unraid?.let {
            UnraidDisplayPrefs(
                showMediaStackFirst = it.get("showMediaStackFirst")?.takeIf { v -> v.isJsonPrimitive }?.asBoolean ?: true,
                temperatureUnit = it.stringValue("temperatureUnit").ifBlank { "celsius" },
                storageWarningPercent = it.get("storageWarningPercent")
                    ?.takeIf { v -> v.isJsonPrimitive && v.asJsonPrimitive.isNumber }
                    ?.asInt
                    ?.coerceIn(0, 50)
            )
        }
        return RestoredBackup(settings, prefs)
    }

    /** Pre-encryption iOS backups (v1/v2) stored the secrets in the clear on each service object. */
    private fun legacyPlaintextCredentials(root: JsonObject): JsonObject = JsonObject().apply {
        putSecret("radarrAPIKey", root.objectOrNull("radarr").stringValue("apiKey"))
        putSecret("sonarrAPIKey", root.objectOrNull("sonarr").stringValue("apiKey"))
        putSecret("sabnzbAPIKey", root.objectOrNull("sabnzb").stringValue("apiKey"))
        putSecret("tmdbAccessToken", root.objectOrNull("tmdb").stringValue("accessToken"))
        putSecret("unraidAPIKey", root.objectOrNull("unraid").stringValue("apiKey"))
    }

    private fun ApiSettings.withoutConnectionState() = copy(
        sonarrConnected = null,
        radarrConnected = null,
        bazarrConnected = null,
        sabnzbdConnected = null,
        tmdbConnected = null,
        unraidConnected = null
    )

    private fun EncryptedBackupSecrets.toJson() = JsonObject().apply {
        val encoder = Base64.getEncoder()
        addProperty("salt", encoder.encodeToString(salt))
        addProperty("nonce", encoder.encodeToString(nonce))
        addProperty("ciphertext", encoder.encodeToString(ciphertext))
        addProperty("tag", encoder.encodeToString(tag))
        addProperty("iterations", iterations)
    }

    private fun JsonObject.toEncryptedSecrets(): EncryptedBackupSecrets = try {
        val decoder = Base64.getDecoder()
        EncryptedBackupSecrets(
            salt = decoder.decode(get("salt").asString),
            nonce = decoder.decode(get("nonce").asString),
            ciphertext = decoder.decode(get("ciphertext").asString),
            tag = decoder.decode(get("tag").asString),
            iterations = get("iterations").asInt
        )
    } catch (e: Exception) {
        throw BackupException(BackupError.INVALID_BACKUP_FILE, e)
    }

    private fun JsonObject.putSecret(key: String, value: String) {
        val trimmed = value.trim()
        if (trimmed.isNotEmpty()) addProperty(key, trimmed)
    }

    private fun JsonObject.secret(key: String): String = stringValue(key).trim()
}

internal fun JsonObject.objectOrNull(key: String): JsonObject? =
    get(key)?.takeIf { it.isJsonObject }?.asJsonObject

private fun JsonObject?.stringValue(key: String): String {
    val value: JsonElement = this?.get(key) ?: return ""
    return if (value.isJsonPrimitive) value.asString.trim() else ""
}
