package com.moamen.pos.data.dao

import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.moamen.pos.data.model.AuditLog
import com.moamen.pos.data.model.DeviceInfo
import com.moamen.pos.data.model.DeviceOrigin
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/**
 * سجل التدقيق (المرحلة 5-ج). جزء من PosDao.
 *
 * **للإضافة فقط:** لا توجد هنا دالة تعديل أو حذف، ولا يجوز إضافة واحدة (يفحص ذلك
 * `Phase5AuditAndSyncReadinessTest.auditDao_hasNoUpdateOrDeleteMethods`). الكتابة الوحيدة هي [logAudit]
 * التي تُستدعى من داخل معاملة العملية الموثَّقة نفسها، فيُتراجع عن السجل معها إن فشلت.
 */
interface AuditDao : NumberingDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAuditLogRow(entry: AuditLog): Long

    @Query("SELECT displayName FROM users WHERE id = :userId")
    suspend fun getUserDisplayNameForAudit(userId: Long): String?

    /** معرّف الوردية المفتوحة حالياً، أو null. تستعمله الحركات لتُنسب للوردية التي حدثت فيها. */
    @Query("SELECT id FROM shifts WHERE status = 'OPEN' ORDER BY startTime DESC LIMIT 1")
    suspend fun currentOpenShiftId(): Long?

    @Query("SELECT * FROM audit_log ORDER BY createdAt DESC, id DESC LIMIT :limit")
    fun observeAuditLog(limit: Int): Flow<List<AuditLog>>

    @Query("SELECT * FROM audit_log ORDER BY createdAt DESC, id DESC LIMIT :limit")
    suspend fun getAuditLogSync(limit: Int): List<AuditLog>

    @Query("SELECT * FROM audit_log WHERE entityType = :entityType AND entityId = :entityId ORDER BY createdAt DESC, id DESC")
    suspend fun getAuditLogForEntity(
        entityType: String,
        entityId: Long,
    ): List<AuditLog>

    @Query("SELECT * FROM audit_log WHERE action = :action ORDER BY createdAt DESC, id DESC")
    suspend fun getAuditLogByAction(action: String): List<AuditLog>

    @Query("SELECT * FROM audit_log ORDER BY id ASC")
    suspend fun getAllAuditLogSync(): List<AuditLog>

    /**
     * استعادة النسخة الاحتياطية فقط (7-ب): الإدراج بلا تعديل أو حذف لأي صف قائم. التكرار (نفس `uuid`) يُتجاهل،
     * فالاستعادة فوق قاعدة فيها السجل نفسه لا تضاعفه. المعرّف المحلي يُعاد توليده (`id = 0`) فلا يصطدم بصفوف الجهاز.
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restoreAuditLogRows(entries: List<AuditLog>): List<Long>

    @Query("SELECT COUNT(*) FROM audit_log")
    suspend fun countAuditLog(): Int

    /**
     * يسجّل صف تدقيق. يُستدعى من داخل معاملة العملية نفسها.
     * [userId] المنفِّذ (اسمه يُخزَّن لقطةً)، [before]/[after] نصان مختصران مقروءان، والوردية المفتوحة تُختم تلقائياً.
     */
    @Transaction
    suspend fun logAudit(
        action: String,
        entityType: String,
        entityId: Long?,
        userId: Long? = null,
        before: String? = null,
        after: String? = null,
        details: String = "",
        shiftId: Long? = null,
    ): Long {
        val origin = currentOrigin()
        val userName = userId?.let { getUserDisplayNameForAudit(it) }.orEmpty()
        return insertAuditLogRow(
            AuditLog(
                action = action,
                entityType = entityType,
                entityId = entityId,
                userId = userId,
                userName = userName,
                beforeValue = before,
                afterValue = after,
                details = details,
                shiftId = shiftId ?: currentOpenShiftId(),
                deviceId = origin.deviceId,
                branchId = origin.branchId,
            ),
        )
    }
}
