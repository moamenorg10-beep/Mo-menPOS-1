package com.moamen.pos.util

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object PasswordHasher {
    private const val PREFIX = "pbkdf2"
    private const val SHA256_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val SHA1_ALGORITHM = "PBKDF2WithHmacSHA1"
    private const val ITERATIONS = 210_000
    private const val MAX_VERIFICATION_ITERATIONS = 1_000_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_LENGTH_BYTES = 16

    fun hash(password: String): String {
        val salt = ByteArray(SALT_LENGTH_BYTES).also(SecureRandom()::nextBytes)
        val algorithm = availableAlgorithm()
        val derivedKey = deriveKey(password, salt, ITERATIONS, algorithm)
        return listOf(
            PREFIX,
            algorithm,
            ITERATIONS.toString(),
            Base64.encodeToString(salt, Base64.NO_WRAP),
            Base64.encodeToString(derivedKey, Base64.NO_WRAP),
        ).joinToString(":")
    }

    fun isHashed(value: String): Boolean = value.startsWith("$PREFIX:")

    fun verify(
        password: String,
        storedValue: String,
    ): Boolean {
        // لا مسار لكلمات مرور غير مجزّأة: أي قيمة بلا بادئة التجزئة تُرفض (المرحلة 7-ج).
        if (!isHashed(storedValue)) return false

        val parts = storedValue.split(":")
        if (parts.size != 5 || parts[0] != PREFIX) return false
        val algorithm = parts[1]
        if (algorithm != SHA256_ALGORITHM && algorithm != SHA1_ALGORITHM) return false
        val iterations =
            parts[2]
                .toIntOrNull()
                ?.takeIf { it in 1..MAX_VERIFICATION_ITERATIONS } ?: return false
        return try {
            val salt = Base64.decode(parts[3], Base64.NO_WRAP)
            val expectedKey = Base64.decode(parts[4], Base64.NO_WRAP)
            if (salt.size != SALT_LENGTH_BYTES || expectedKey.size != KEY_LENGTH_BITS / 8) return false
            val actualKey = deriveKey(password, salt, iterations, algorithm)
            MessageDigest.isEqual(expectedKey, actualKey)
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    private fun availableAlgorithm(): String =
        try {
            SecretKeyFactory.getInstance(SHA256_ALGORITHM)
            SHA256_ALGORITHM
        } catch (_: java.security.NoSuchAlgorithmException) {
            SHA1_ALGORITHM
        }

    private fun deriveKey(
        password: String,
        salt: ByteArray,
        iterations: Int,
        algorithm: String,
    ): ByteArray {
        val passwordChars = password.toCharArray()
        val keySpec = PBEKeySpec(passwordChars, salt, iterations, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory
                .getInstance(algorithm)
                .generateSecret(keySpec)
                .encoded
        } finally {
            keySpec.clearPassword()
            passwordChars.fill('\u0000')
        }
    }
}
