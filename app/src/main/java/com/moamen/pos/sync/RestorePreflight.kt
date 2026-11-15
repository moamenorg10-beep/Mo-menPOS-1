package com.moamen.pos.sync

import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * الخطوة التي تسبق الاستعادة أو إعادة التهيئة (المرحلة 7): «ارفع أولاً».
 * يرفع كل ما في `sync_outbox` وكل ما في `sync_queue`، ثم يعدّ ما بقي غير مرفوع.
 * النتيجة تُمرَّر إلى [RestoreSafetyPolicy]: صفر يعني أن الاستعادة آمنة، وإلا تُمنع إلا بتأكيد مزدوج من المدير.
 */
class RestorePreflight(
    private val coordinator: SyncCoordinator,
    private val db: SupportSQLiteDatabase,
) {
    /** يرفع ثم يعيد عدد العمليات التي لم تُرفع بعد. */
    suspend fun flushAndCountUnsent(): Int {
        coordinator.pushLocalChangesLocked()
        return unsentOperations()
    }

    /** ما في الطابور لم يُجمَّع بعد، زائداً ما في `sync_outbox` بحالة PENDING. */
    fun unsentOperations(): Int {
        val queued = count("SELECT COUNT(*) FROM sync_queue")
        val pendingOutbox = count("SELECT COALESCE(SUM(rowCount), 0) FROM sync_outbox WHERE status = 'PENDING'")
        return queued + pendingOutbox
    }

    private fun count(sql: String): Int = db.query(sql).use { if (it.moveToFirst()) it.getInt(0) else 0 }
}
