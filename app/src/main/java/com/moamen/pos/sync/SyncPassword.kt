package com.moamen.pos.sync

import android.content.Context
import com.moamen.pos.R
import com.moamen.pos.util.AppDispatchers
import com.moamen.pos.util.KeystoreSecret
import kotlinx.coroutines.withContext

/** كلمة مرور تشفير المزامنة: تُكتب نفسها على كل أجهزة المتجر. */
object SyncPassword {
    const val MIN_LENGTH = 8
    private val secret = KeystoreSecret(prefsName = "sync_secret", alias = "momen_sync")

    fun isSet(context: Context): Boolean = secret.isSet(context)

    fun save(
        context: Context,
        password: String,
    ): Boolean = secret.save(context, password)

    fun load(context: Context): String? = secret.load(context)
}

/** وسيط النقل مع التشفير بكلمة المرور المحفوظة على الجهاز (إن وُجدت). */
internal fun encryptedTransport(
    context: Context,
    delegate: SyncTransport,
): SyncTransport =
    EncryptedSyncTransport(
        delegate,
        SyncCipherMessages(
            plainRejected = context.getString(R.string.sync_error_plain_rejected),
            passwordNeeded = context.getString(R.string.sync_error_password_needed),
            wrongPassword = context.getString(R.string.sync_error_wrong_password),
            passwordUnreadable = context.getString(R.string.sync_error_password_unreadable),
        ),
    ) { SyncPassword.load(context) }

/**
 * يرفع لقطة جديدة بالتشفير الحالي، حتى يجد الجهاز الذي ينضم لاحقاً لقطة يقرؤها بعد تغيير كلمة المرور.
 * يعيد false إن لم يكن الجهاز مرتبطاً بمتجر أو تعذر الرفع.
 */
suspend fun SyncManager.publishSnapshot(): Boolean =
    withContext(AppDispatchers.io) {
        val info = dao.ensureDeviceInfo()
        if (info.storeId.isBlank() || !info.syncEnabled) return@withContext false
        try {
            SnapshotWriter(db, transport, nowMs).write(info.storeId, info.deviceId)
            true
        } catch (_: java.io.IOException) {
            false
        } catch (_: android.database.sqlite.SQLiteException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
