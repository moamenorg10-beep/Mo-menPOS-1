package com.moamen.pos.data.dao

import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.SyncChange
import com.moamen.pos.data.model.SyncIdentityRow
import com.moamen.pos.data.model.SyncPeer
import com.moamen.pos.data.model.SyncState
import kotlinx.coroutines.flow.Flow

/**
 * هيكل المزامنة (المرحلة 5-د): قراءة وكتابة بدائية فقط. **لا منطق هنا**: المنطق في حزمة `sync`.
 * (المرحلة 8) أُضيفت استعلامات المراقبة التي تغذي واجهة المزامنة ومشغّل «الإرسال بعد كل تغيير»؛
 * لا تغيّر مخطط Room ولا بصمته.
 */
interface SyncDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSyncState(state: SyncState)

    @Query("SELECT * FROM sync_state WHERE tableName = :tableName")
    suspend fun getSyncState(tableName: String): SyncState?

    @Query("SELECT * FROM sync_state ORDER BY tableName ASC")
    suspend fun getAllSyncStates(): List<SyncState>

    @Insert
    suspend fun enqueueSyncChange(change: SyncChange): Long

    @Query("SELECT * FROM sync_queue ORDER BY createdAt ASC, id ASC LIMIT :limit")
    suspend fun getPendingSyncChanges(limit: Int): List<SyncChange>

    @Query("SELECT COUNT(*) FROM sync_queue")
    suspend fun countPendingSyncChanges(): Int

    @Query("DELETE FROM sync_queue WHERE id IN (:ids)")
    suspend fun removeSyncChanges(ids: List<Long>)

    // ---------------------------------------------------------------- مراقبة الحالة (المرحلة 8)

    /** هوية المزامنة (المتجر ومفتاح التفعيل). null قبل إنشاء صف `device_info`. */
    @Query("SELECT storeId, syncEnabled FROM device_info WHERE id = 1")
    fun observeSyncIdentity(): Flow<SyncIdentityRow?>

    /**
     * العمليات التي لم تُرفع بعد: ما في `sync_queue` (لم يُجمَّع) زائداً صفوف `sync_outbox` المعلّقة.
     * يتغير مع كل معاملة تكتب في الطابور، فيستعمله «الإرسال بعد كل تغيير» بعد تجميع بضع ثوانٍ.
     */
    @Query(
        "SELECT (SELECT COUNT(*) FROM sync_queue) + " +
            "(SELECT COALESCE(SUM(rowCount), 0) FROM sync_outbox WHERE status = 'PENDING')",
    )
    fun observeUnsentOperations(): Flow<Int>

    @Query("SELECT * FROM sync_peers ORDER BY deviceCode ASC, deviceId ASC")
    fun observePeers(): Flow<List<SyncPeer>>

    /** ورديات الأجهزة الأخرى المفتوحة عندنا (للمدير: إغلاق وردية جهاز ضائع). */
    @Query("SELECT * FROM shifts WHERE status = 'REMOTE_OPEN' ORDER BY startTime DESC")
    fun observeRemoteOpenShifts(): Flow<List<Shift>>
}
