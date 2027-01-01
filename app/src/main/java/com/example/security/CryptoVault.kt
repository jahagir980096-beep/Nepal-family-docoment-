package com.example.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Cryptographic utilities for offline PIN hashing, local Keystore-backed AES-256-GCM
 * file protection, and password-encrypted portable backup archives (.nvault).
 */
object CryptoVault {

    private const val KEYSTORE_ALIAS = "nepali_family_vault_master_key_v1"
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val AES_GCM = "AES/GCM/NoPadding"
    private const val PBKDF2_ALGO = "PBKDF2WithHmacSHA256"
    private const val PIN_ITERATIONS = 100_000
    private const val BACKUP_ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    // Magic header for .nvault encrypted backup format
    private val BACKUP_MAGIC = byteArrayOf('N'.code.toByte(), 'F'.code.toByte(), 'V'.code.toByte(), '1'.code.toByte())

    private val secureRandom = SecureRandom()

    fun generateSalt(): ByteArray = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }

    fun hashSecret(secret: String, salt: ByteArray, iterations: Int = PIN_ITERATIONS): String {
        val spec = PBEKeySpec(secret.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance(PBKDF2_ALGO)
        val hash = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return Base64.encodeToString(hash, Base64.NO_WRAP)
    }

    fun verifySecret(candidate: String, saltBase64: String, expectedHashBase64: String): Boolean {
        if (saltBase64.isBlank() || expectedHashBase64.isBlank()) return false
        return try {
            val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
            val expected = Base64.decode(expectedHashBase64, Base64.NO_WRAP)
            val spec = PBEKeySpec(candidate.toCharArray(), salt, PIN_ITERATIONS, KEY_LENGTH_BITS)
            val actual = SecretKeyFactory.getInstance(PBKDF2_ALGO).generateSecret(spec).encoded
            spec.clearPassword()
            MessageDigest.isEqual(actual, expected)
        } catch (_: Exception) {
            false
        }
    }

    fun encodeBase64(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) sb.append(String.format("%02x", b))
        return sb.toString()
    }

    fun sha256Hex(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            var read: Int
            while (input.read(buffer).also { read = it } != -1) {
                md.update(buffer, 0, read)
            }
        }
        val digest = md.digest()
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) sb.append(String.format("%02x", b))
        return sb.toString()
    }

    private fun deriveBackupKey(password: String, salt: ByteArray): SecretKey {
        val spec = PBEKeySpec(password.toCharArray(), salt, BACKUP_ITERATIONS, KEY_LENGTH_BITS)
        val encoded = SecretKeyFactory.getInstance(PBKDF2_ALGO).generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(encoded, "AES")
    }

    /**
     * Format: [4B magic "NFV1"] [16B salt] [12B IV] [AES-256-GCM ciphertext + 16B tag]
     * Note: payload itself contains JSON manifest with SHA-256 checksums for full verification.
     */
    fun encryptWithPassword(plainBytes: ByteArray, password: String): ByteArray {
        val salt = generateSalt()
        val iv = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }
        val key = deriveBackupKey(password, salt)
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plainBytes)

        val out = ByteArrayOutputStream(BACKUP_MAGIC.size + salt.size + iv.size + ciphertext.size)
        out.write(BACKUP_MAGIC)
        out.write(salt)
        out.write(iv)
        out.write(ciphertext)
        return out.toByteArray()
    }

    fun decryptWithPassword(encryptedBytes: ByteArray, password: String): ByteArray {
        require(encryptedBytes.size > BACKUP_MAGIC.size + SALT_BYTES + IV_BYTES + 16) {
            "Invalid backup archive size"
        }
        for (i in BACKUP_MAGIC.indices) {
            require(encryptedBytes[i] == BACKUP_MAGIC[i]) { "Unrecognized backup format" }
        }
        val saltStart = BACKUP_MAGIC.size
        val ivStart = saltStart + SALT_BYTES
        val dataStart = ivStart + IV_BYTES

        val salt = encryptedBytes.copyOfRange(saltStart, ivStart)
        val iv = encryptedBytes.copyOfRange(ivStart, dataStart)
        val ciphertext = encryptedBytes.copyOfRange(dataStart, encryptedBytes.size)

        val key = deriveBackupKey(password, salt)
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    /** Android Keystore-backed AES-256-GCM key for encrypting local vault blobs at rest */
    private fun getOrCreateKeystoreKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = ks.getKey(KEYSTORE_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(KEY_LENGTH_BITS)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    fun encryptTextLocal(plain: String): String {
        if (plain.isEmpty()) return ""
        return try {
            val cipher = Cipher.getInstance(AES_GCM)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKeystoreKey())
            val iv = cipher.iv
            val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(iv.size + ct.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(ct, 0, combined, iv.size, ct.size)
            "ENC:" + Base64.encodeToString(combined, Base64.NO_WRAP)
        } catch (_: Exception) {
            plain
        }
    }

    fun decryptTextLocal(stored: String): String {
        if (!stored.startsWith("ENC:")) return stored
        return try {
            val combined = Base64.decode(stored.removePrefix("ENC:"), Base64.NO_WRAP)
            val iv = combined.copyOfRange(0, IV_BYTES)
            val ct = combined.copyOfRange(IV_BYTES, combined.size)
            val cipher = Cipher.getInstance(AES_GCM)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKeystoreKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ct), Charsets.UTF_8)
        } catch (_: Exception) {
            stored
        }
    }
}
