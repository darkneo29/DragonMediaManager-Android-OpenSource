package com.example.mediamanager.data.local.datastore

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.KeyStoreException
import java.security.UnrecoverableKeyException
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts/decrypts small secrets (API keys, tokens) for storage in DataStore.
 */
interface SecretCipher {
    /** Returns an opaque, storable encoding of [plaintext]. */
    fun encrypt(plaintext: String): String

    /** Returns the plaintext for [encoded], or null if it cannot be decrypted (wrong key, corrupt data). */
    fun decrypt(encoded: String): String?
}

/**
 * AES-256/GCM cipher. Output format: `v1:` + base64(iv[12] + ciphertext+tag).
 *
 * Pure JVM apart from the injected [keyProvider], so it can be unit tested with a software key.
 * Production uses [AndroidKeystoreKeyProvider] so the key never leaves the Keystore.
 */
class AesGcmSecretCipher(
    keyProvider: () -> SecretKey
) : SecretCipher {

    private val key: SecretKey by lazy(LazyThreadSafetyMode.SYNCHRONIZED, keyProvider)

    override fun encrypt(plaintext: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        // Let the provider pick a random IV (AndroidKeyStore requires this).
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        check(iv.size == IV_LENGTH_BYTES) { "Unexpected GCM IV length ${iv.size}" }
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return PREFIX + Base64.getEncoder().encodeToString(iv + ciphertext)
    }

    override fun decrypt(encoded: String): String? {
        if (!encoded.startsWith(PREFIX)) return null
        return try {
            val bytes = Base64.getDecoder().decode(encoded.substring(PREFIX.length))
            if (bytes.size <= IV_LENGTH_BYTES) return null
            val iv = bytes.copyOfRange(0, IV_LENGTH_BYTES)
            val ciphertext = bytes.copyOfRange(IV_LENGTH_BYTES, bytes.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_LENGTH_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (_: GeneralSecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    companion object {
        const val PREFIX = "v1:"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_LENGTH_BYTES = 12
        private const val TAG_LENGTH_BITS = 128
    }
}

/**
 * Creates (once) and loads the AES/GCM key held in the Android Keystore.
 */
object AndroidKeystoreKeyProvider {
    const val DEFAULT_ALIAS = "mediamanager_secrets_v1"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"

    @Synchronized
    fun getOrCreateKey(alias: String = DEFAULT_ALIAS): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = try {
            keyStore.getKey(alias, null) as? SecretKey
        } catch (_: UnrecoverableKeyException) {
            null
        } catch (_: KeyStoreException) {
            null
        } catch (_: GeneralSecurityException) {
            null
        }
        if (existing != null) return existing

        runCatching {
            if (keyStore.containsAlias(alias)) {
                keyStore.deleteEntry(alias)
            }
        }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }
}
