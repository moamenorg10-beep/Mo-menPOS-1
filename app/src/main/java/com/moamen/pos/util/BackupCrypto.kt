package com.moamen.pos.util

import android.util.Base64
import org.json.JSONObject
import java.security.GeneralSecurityException
import java.security.NoSuchAlgorithmException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class BackupCryptoException(
    message: String,
) : IllegalArgumentException(message)

object BackupCrypto {
    const val FORMAT = "momenpos-encrypted-backup"
    const val ENVELOPE_VERSION = 1
    const val MIN_PASSWORD_LENGTH = 8

    private const val KDF_SHA256 = "PBKDF2WithHmacSHA256"
    private const val KDF_SHA1 = "PBKDF2WithHmacSHA1"
    private const val DEFAULT_ITERATIONS = 210_000
    private const val MIN_ITERATIONS = 10_000
    private const val MAX_ITERATIONS = 1_000_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BITS = 256
    private const val TAG_BITS = 128
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    private val random = SecureRandom()

    fun isEncrypted(content: String): Boolean {
        val trimmed = content.trimStart('\uFEFF', ' ', '\n', '\r', '\t')
        if (!trimmed.startsWith("{") || !trimmed.take(512).contains("\"$FORMAT\"")) return false
        return try {
            JSONObject(trimmed).optString("format") == FORMAT
        } catch (_: org.json.JSONException) {
            false
        }
    }

    fun encrypt(
        data: String,
        password: String,
    ): String {
        if (password.length < MIN_PASSWORD_LENGTH) {
            throw BackupCryptoException("كلمة مرور النسخة يجب ألا تقل عن $MIN_PASSWORD_LENGTH أحرف.")
        }
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val kdf = availableKdf()
        val key = deriveKey(password, salt, DEFAULT_ITERATIONS, kdf)
        try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
            cipher.updateAAD(aad(ENVELOPE_VERSION, kdf, DEFAULT_ITERATIONS))
            val cipherText = cipher.doFinal(data.toByteArray(Charsets.UTF_8))
            return JSONObject()
                .put("format", FORMAT)
                .put("v", ENVELOPE_VERSION)
                .put("kdf", kdf)
                .put("iter", DEFAULT_ITERATIONS)
                .put("salt", b64(salt))
                .put("iv", b64(iv))
                .put("ct", b64(cipherText))
                .toString()
        } finally {
            key.fill(0)
        }
    }

    fun decrypt(
        encryptedData: String,
        password: String,
    ): String? {
        return try {
            val obj = JSONObject(encryptedData.trimStart('\uFEFF', ' ', '\n', '\r', '\t'))
            if (obj.optString("format") != FORMAT || obj.optInt("v", -1) != ENVELOPE_VERSION) {
                return null
            }

            val kdf = obj.optString("kdf")
            if (kdf != KDF_SHA256 && kdf != KDF_SHA1) {
                return null
            }

            val iterations = obj.optInt("iter", -1)
            if (iterations !in MIN_ITERATIONS..MAX_ITERATIONS) {
                return null
            }

            val salt = decode(obj.optString("salt"), SALT_BYTES)
            val iv = decode(obj.optString("iv"), IV_BYTES)
            val cipherText = decode(obj.optString("ct"), minSize = TAG_BITS / 8)

            val key =
                try {
                    deriveKey(password, salt, iterations, kdf)
                } catch (_: NoSuchAlgorithmException) {
                    return null
                }
            try {
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
                cipher.updateAAD(aad(ENVELOPE_VERSION, kdf, iterations))
                String(cipher.doFinal(cipherText), Charsets.UTF_8)
            } catch (_: GeneralSecurityException) {
                null
            } finally {
                key.fill(0)
            }
        } catch (_: org.json.JSONException) {
            null
        } catch (_: GeneralSecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun aad(
        version: Int,
        kdf: String,
        iterations: Int,
    ): ByteArray = "$FORMAT|$version|$kdf|$iterations".toByteArray(Charsets.UTF_8)

    private fun availableKdf(): String =
        try {
            SecretKeyFactory.getInstance(KDF_SHA256)
            KDF_SHA256
        } catch (_: NoSuchAlgorithmException) {
            KDF_SHA1
        }

    private fun deriveKey(
        password: String,
        salt: ByteArray,
        iterations: Int,
        kdf: String,
    ): ByteArray {
        val chars = password.toCharArray()
        val spec = PBEKeySpec(chars, salt, iterations, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance(kdf).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            chars.fill('\u0000')
        }
    }

    private fun b64(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun decode(
        value: String,
        exactSize: Int? = null,
        minSize: Int = 1,
    ): ByteArray {
        val bytes =
            try {
                Base64.decode(value, Base64.NO_WRAP)
            } catch (_: IllegalArgumentException) {
                throw BackupCryptoException("ملف النسخة المشفرة تالف.")
            }
        val sizeOk = if (exactSize != null) bytes.size == exactSize else bytes.size >= minSize
        if (!sizeOk) throw BackupCryptoException("ملف النسخة المشفرة تالف.")
        return bytes
    }
}
