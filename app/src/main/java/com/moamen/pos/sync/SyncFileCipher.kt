package com.moamen.pos.sync

import java.security.GeneralSecurityException
import java.security.NoSuchAlgorithmException
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

private val MAGIC = "MPSYNC1".toByteArray(Charsets.US_ASCII)
private const val KDF_SHA256: Byte = 1
private const val KDF_SHA1: Byte = 2
private const val ITERATIONS = 210_000
private const val SALT_BYTES = 16
private const val IV_BYTES = 12
private const val KEY_BITS = 256
private const val TAG_BITS = 128
private const val TRANSFORMATION = "AES/GCM/NoPadding"

/**
 * تشفير ملفات المزامنة بكلمة مرور المتجر: AES-GCM، فأي تعديل على الملف يُرفض عند فكه.
 * الصيغة: MAGIC ثم رقم دالة الاشتقاق ثم salt ثم iv ثم النص المشفر.
 * اشتقاق المفتاح بطيء عمداً، لذلك يُحفظ لكل salt في الذاكرة، ويستعمل الجهاز salt واحداً لكل ما يكتبه.
 */
class SyncFileCipher(
    private val password: String,
) {
    private val random = SecureRandom()
    private val writeSalt = ByteArray(SALT_BYTES).also(random::nextBytes)
    private val keys = ConcurrentHashMap<String, SecretKeySpec>()

    fun matches(candidate: String): Boolean = candidate == password

    fun encrypt(plain: ByteArray): ByteArray {
        val kdf = availableKdf()
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val header = MAGIC + kdf + writeSalt + iv
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key(kdf, writeSalt), GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(header)
        return header + cipher.doFinal(plain)
    }

    /** يرمي [GeneralSecurityException] عند كلمة مرور خاطئة أو ملف معدَّل. */
    fun decrypt(data: ByteArray): ByteArray {
        if (!isEncrypted(data) || data.size < HEADER_BYTES + TAG_BITS / Byte.SIZE_BITS) {
            throw GeneralSecurityException("not an encrypted sync file")
        }
        val kdf = data[MAGIC.size]
        val saltStart = MAGIC.size + 1
        val salt = data.copyOfRange(saltStart, saltStart + SALT_BYTES)
        val iv = data.copyOfRange(saltStart + SALT_BYTES, HEADER_BYTES)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(kdf, salt), GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(data, 0, HEADER_BYTES)
        return cipher.doFinal(data, HEADER_BYTES, data.size - HEADER_BYTES)
    }

    private fun key(
        kdf: Byte,
        salt: ByteArray,
    ): SecretKeySpec {
        val algorithm =
            when (kdf) {
                KDF_SHA256 -> "PBKDF2WithHmacSHA256"
                KDF_SHA1 -> "PBKDF2WithHmacSHA1"
                else -> throw GeneralSecurityException("unknown kdf")
            }
        return keys.getOrPut("$kdf:${salt.joinToString(",")}") {
            val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_BITS)
            try {
                SecretKeySpec(SecretKeyFactory.getInstance(algorithm).generateSecret(spec).encoded, "AES")
            } finally {
                spec.clearPassword()
            }
        }
    }

    private fun availableKdf(): Byte =
        try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            KDF_SHA256
        } catch (_: NoSuchAlgorithmException) {
            KDF_SHA1
        }

    companion object {
        private val HEADER_BYTES = MAGIC.size + 1 + SALT_BYTES + IV_BYTES

        fun isEncrypted(data: ByteArray): Boolean = data.size >= MAGIC.size && data.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)
    }
}
