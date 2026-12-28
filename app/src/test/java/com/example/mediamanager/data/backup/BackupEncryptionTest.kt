package com.example.mediamanager.data.backup

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.fail
import org.junit.Test
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class BackupEncryptionTest {

    private fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it) }

    @Test
    fun `pbkdf2 matches published HMAC-SHA256 test vector`() {
        val key = BackupEncryption.deriveKey("password", "salt".toByteArray(), iterations = 1)
        assertEquals("120fb6cffcf8b32c43e7225256c4f837a86548c92ccc35480805987cb70be17b", hex(key))

        val key4096 = BackupEncryption.deriveKey("password", "salt".toByteArray(), iterations = 4096)
        assertEquals("c5e478d59288c841aa530db6845c4c8d962893a001ce4e11a4963873aa98134a", hex(key4096))
    }

    @Test
    fun `pbkdf2 agrees with the platform implementation`() {
        val salt = ByteArray(16) { it.toByte() }
        val expected = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec("correct horse".toCharArray(), salt, 10_000, 256))
            .encoded
        assertArrayEquals(expected, BackupEncryption.deriveKey("correct horse", salt, 10_000))
    }

    @Test
    fun `encrypt then decrypt round trips and uses iOS layout`() {
        val plaintext = """{"radarrAPIKey":"abc"}""".toByteArray()
        val sealed = BackupEncryption.encrypt(plaintext, "  passphrase!  ")

        assertEquals(16, sealed.salt.size)
        assertEquals(12, sealed.nonce.size)
        assertEquals(16, sealed.tag.size)
        assertEquals(plaintext.size, sealed.ciphertext.size)
        assertEquals(100_000, sealed.iterations)

        // Passphrase is trimmed on both sides, like iOS.
        assertArrayEquals(plaintext, BackupEncryption.decrypt(sealed, "passphrase!"))
    }

    @Test
    fun `fresh salt and nonce per backup`() {
        val a = BackupEncryption.encrypt("x".toByteArray(), "pass1234", iterations = 10_000)
        val b = BackupEncryption.encrypt("x".toByteArray(), "pass1234", iterations = 10_000)
        assertNotEquals(hex(a.salt), hex(b.salt))
        assertNotEquals(hex(a.nonce), hex(b.nonce))
    }

    @Test
    fun `wrong passphrase reports invalid passphrase`() {
        val sealed = BackupEncryption.encrypt("secret".toByteArray(), "right-pass", iterations = 10_000)
        expectError(BackupError.INVALID_PASSPHRASE) { BackupEncryption.decrypt(sealed, "wrong-pass") }
    }

    @Test
    fun `blank passphrase is rejected`() {
        expectError(BackupError.PASSPHRASE_REQUIRED) { BackupEncryption.encrypt("x".toByteArray(), "   ") }
    }

    @Test
    fun `iteration counts outside 10k to 1M are rejected as invalid files`() {
        val sealed = BackupEncryption.encrypt("x".toByteArray(), "pass1234", iterations = 10_000)
        val tooFew = EncryptedBackupSecrets(sealed.salt, sealed.nonce, sealed.ciphertext, sealed.tag, 9_999)
        val tooMany = EncryptedBackupSecrets(sealed.salt, sealed.nonce, sealed.ciphertext, sealed.tag, 1_000_001)
        val badNonce = EncryptedBackupSecrets(sealed.salt, ByteArray(8), sealed.ciphertext, sealed.tag, 10_000)
        expectError(BackupError.INVALID_BACKUP_FILE) { BackupEncryption.decrypt(tooFew, "pass1234") }
        expectError(BackupError.INVALID_BACKUP_FILE) { BackupEncryption.decrypt(tooMany, "pass1234") }
        expectError(BackupError.INVALID_BACKUP_FILE) { BackupEncryption.decrypt(badNonce, "pass1234") }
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
