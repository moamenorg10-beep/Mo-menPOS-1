package com.moamen.pos.sync

import com.moamen.pos.data.model.AuditEntity
import kotlinx.coroutines.CancellationException

internal fun SyncManager.setApplyingRemote(flag: Int) {
    sqlite.execSQL("UPDATE device_info SET applyingRemote = ? WHERE id = 1", arrayOf(flag))
}

internal suspend fun SyncManager.audit(
    action: String,
    actorUserId: Long?,
    details: String,
    before: String? = null,
    after: String? = null,
) {
    try {
        dao.logAudit(
            action = action,
            entityType = AuditEntity.SYNC,
            entityId = null,
            userId = actorUserId,
            before = before,
            after = after,
            details = details,
        )
    } catch (e: CancellationException) {
        throw e
    } catch (_: android.database.sqlite.SQLiteException) {
        // التدقيق لا يُفشل المزامنة ولا المفتاح
    } catch (_: IllegalStateException) {
        // التدقيق لا يُفشل المزامنة ولا المفتاح
    }
}

internal fun SyncManager.scalarLong(
    sql: String,
    args: Array<Any?> = emptyArray(),
): Long = sqlite.query(sql, args).use { if (it.moveToFirst()) it.getLong(0) else 0L }

/** علامات بسيطة في `sync_state` (جدول الحالة الموجود): قيمة واحدة في `lastSyncedAt`. */
internal fun SyncManager.readMarker(key: String): Long? =
    sqlite.query("SELECT lastSyncedAt FROM sync_state WHERE tableName = ?", arrayOf(key)).use {
        if (it.moveToFirst()) it.getLong(0) else null
    }

internal fun SyncManager.writeMarker(
    key: String,
    value: Long,
) {
    sqlite.execSQL(
        "INSERT OR REPLACE INTO sync_state (tableName, lastSyncedAt, lastAttemptAt, lastError) VALUES (?, ?, ?, NULL)",
        arrayOf<Any>(key, value, value),
    )
}

internal fun SyncManager.deleteMarker(key: String) {
    sqlite.execSQL("DELETE FROM sync_state WHERE tableName = ?", arrayOf(key))
}
