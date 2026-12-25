package com.moamen.pos.util

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** نص سري محفوظ مشفراً بمفتاح من Android Keystore لا يغادر الجهاز. */
class KeystoreSecret(
    private val prefsName: String,
    private val alias: String,
) {
    fun isSet(context: Context): Boolean = prefs(context).contains(VALUE)

    /** الفارغ يمسح السر. يعيد false إن تعذر الحفظ الآمن. */
    fun save(
        context: Context,
        secret: String,
    ): Boolean {
        if (secret.isEmpty()) {
            prefs(context).edit { remove(VALUE) }
            return true
        }
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key())
            val bytes = cipher.iv + cipher.doFinal(secret.toByteArray(Charsets.UTF_8))
            prefs(context).edit { putString(VALUE, Base64.encodeToString(bytes, Base64.NO_WRAP)) }
            true
        } catch (e: GeneralSecurityException) {
            AppLog.w("KeystoreSecret", "save failed: ${e.javaClass.simpleName}")
            false
        }
    }

    /** null = لا يوجد سر. الفشل في قراءته يرمي، فلا يُعامَل كأنه غير موجود. */
    fun load(context: Context): String? {
        val stored = prefs(context).getString(VALUE, null) ?: return null
        val bytes = Base64.decode(stored, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES))
        return String(cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES), Charsets.UTF_8)
    }

    private fun prefs(context: Context) = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)

    private fun key(): SecretKey {
        val store = KeyStore.getInstance(STORE).apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE)
        generator.init(
            KeyGenParameterSpec
                .Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val VALUE = "value"
        const val STORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val TAG_BITS = 128
        const val IV_BYTES = 12
    }
}
