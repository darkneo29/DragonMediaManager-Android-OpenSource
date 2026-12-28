package com.example.mediamanager.data.backup

import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.experimental.xor

/**
 * Mirrors iOS `EncryptedBackupSecrets`. Every byte field is encoded as standard (padded) base64
 * in the backup JSON, which is how Swift's `JSONEncoder` encodes `Data`.
 */
class EncryptedBackupSecrets(
    val salt: ByteArray,
    val nonce: ByteArray,
    val ciphertext: ByteArray,
    val tag: ByteArray,
    val iterations: Int
)

/**
 * Kotlin port of iOS `BackupEncryptionService`:
 * PBKDF2-HMAC-SHA256 (100k iterations, 16-byte salt, 32-byte key) + AES-256-GCM with a 12-byte
 * nonce and a detached 16-byte tag. The passphrase is trimmed and encoded as UTF-8, matching
 * CommonCrypto's `CCKeyDerivationPBKDF` call on a Swift C string.
 */
object BackupEncryption {
    const val ITERATIONS = 100_000
    const val MIN_ITERATIONS = 10_000
    const val MAX_ITERATIONS = 1_000_000
    private const val SALT_LENGTH = 16
    private const val KEY_LENGTH = 32
    private const val NONCE_LENGTH = 12
    private const val TAG_LENGTH = 16
    private const val MAX_CIPHERTEXT = 1_048_576

    private val defaultRandom by lazy { SecureRandom() }

    fun encrypt(
        plaintext: ByteArray,
        passphrase: String,
        random: SecureRandom = defaultRandom,
        iterations: Int = ITERATIONS
    ): EncryptedBackupSecrets {
        val normalized = passphrase.trim()
        if (normalized.isEmpty()) throw BackupException(BackupError.PASSPHRASE_REQUIRED)
        try {
            val salt = ByteArray(SALT_LENGTH).also(random::nextBytes)
            val nonce = ByteArray(NONCE_LENGTH).also(random::nextBytes)
            val key = deriveKey(normalized, salt, iterations)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_LENGTH * 8, nonce))
            val sealed = cipher.doFinal(plaintext)
            val ciphertext = sealed.copyOfRange(0, sealed.size - TAG_LENGTH)
            val tag = sealed.copyOfRange(sealed.size - TAG_LENGTH, sealed.size)
            return EncryptedBackupSecrets(salt, nonce, ciphertext, tag, iterations)
        } catch (e: GeneralSecurityException) {
            throw BackupException(BackupError.ENCRYPTION_FAILED, e)
        }
    }

    fun decrypt(secrets: EncryptedBackupSecrets, passphrase: String): ByteArray {
        val normalized = passphrase.trim()
        if (normalized.isEmpty()) throw BackupException(BackupError.PASSPHRASE_REQUIRED)
        val valid = secrets.iterations in MIN_ITERATIONS..MAX_ITERATIONS &&
            secrets.salt.size in 8..64 &&
            secrets.nonce.size == NONCE_LENGTH &&
            secrets.tag.size == TAG_LENGTH &&
            secrets.ciphertext.isNotEmpty() &&
            secrets.ciphertext.size <= MAX_CIPHERTEXT
        if (!valid) throw BackupException(BackupError.INVALID_BACKUP_FILE)

        return try {
            val key = deriveKey(normalized, secrets.salt, secrets.iterations)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(key, "AES"),
                GCMParameterSpec(TAG_LENGTH * 8, secrets.nonce)
            )
            cipher.doFinal(secrets.ciphertext + secrets.tag)
        } catch (e: GeneralSecurityException) {
            throw BackupException(BackupError.INVALID_PASSPHRASE, e)
        }
    }

    /** RFC 8018 PBKDF2 with HMAC-SHA256 over the UTF-8 bytes of [passphrase]. */
    internal fun deriveKey(passphrase: String, salt: ByteArray, iterations: Int, keyLength: Int = KEY_LENGTH): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(passphrase.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        val hashLength = mac.macLength
        val blocks = (keyLength + hashLength - 1) / hashLength
        val output = ByteArray(keyLength)
        var offset = 0
        for (block in 1..blocks) {
            mac.update(salt)
            mac.update(
                byteArrayOf(
                    (block ushr 24).toByte(),
                    (block ushr 16).toByte(),
                    (block ushr 8).toByte(),
                    block.toByte()
                )
            )
            var u = mac.doFinal()
            val t = u.copyOf()
            repeat(iterations - 1) {
                u = mac.doFinal(u)
                for (i in t.indices) t[i] = t[i] xor u[i]
            }
            val count = minOf(hashLength, keyLength - offset)
            System.arraycopy(t, 0, output, offset, count)
            offset += count
        }
        return output
    }
}

/** Error cases and copy match iOS `BackupError`. */
enum class BackupError(val message: String) {
    ENCODING_FAILED("Failed to create backup file"),
    DECODING_FAILED("Failed to read backup file"),
    INVALID_BACKUP_FILE("The selected file is not a valid backup"),
    UNSUPPORTED_VERSION("This backup version is not supported"),
    PASSPHRASE_REQUIRED("A backup passphrase is required for this operation"),
    INVALID_PASSPHRASE("The backup passphrase is incorrect"),
    ENCRYPTION_FAILED("Failed to encrypt or decrypt the backup"),
    FILE_TOO_LARGE("This backup is too large. Choose a Media Manager settings backup smaller than 5 MB.")
}

class BackupException(
    val error: BackupError,
    cause: Throwable? = null,
    detail: String? = null
) : Exception(detail ?: error.message, cause)
