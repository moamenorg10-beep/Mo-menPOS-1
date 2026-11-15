// هيكل المزامنة (بدون منطق): آخر مزامنة لكل جدول وطابور التغييرات. (المرحلة 5-د من خطة قاعدة البيانات)
package com.moamen.pos.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** هوية سجل جديدة للمزامنة (UUID). تُولَّد عند الإنشاء ولا تتغير أبداً (يحرسها مشغّل في AppDatabase.installTriggers). */
fun newRowUuid(): String =
    java.util.UUID
        .randomUUID()
        .toString()

/**
 * آخر مزامنة ناجحة لكل جدول متزامن. صف واحد لكل جدول ([tableName]).
 * هيكل فقط: محرك المزامنة (الإرسال والاستقبال) خارج نطاق خطة المخطط، ولا يوجد كود يقرأ هذا الجدول اليوم.
 *
 * [lastSyncedAt] يُقارَن بـ `updatedAt` (أو `createdAt` للحركات التي لا تُعدَّل) لاختيار ما يُرسل تزايدياً.
 */
@Entity(tableName = "sync_state")
data class SyncState(
    @PrimaryKey val tableName: String,
    val lastSyncedAt: Long = 0L,
    val lastAttemptAt: Long = 0L,
    val lastError: String? = null,
)

/**
 * طابور التغييرات التي لم تُرسل بعد. هيكل فقط (لا يوجد من يكتب فيه أو يقرأ منه بعد).
 * [rowUuid] هو `uuid` السجل لا رقمه المحلي (الأرقام المحلية لا تعني شيئاً خارج هذا الجهاز).
 */
@Entity(
    tableName = "sync_queue",
    indices = [Index("tableName"), Index("createdAt"), Index(value = ["tableName", "rowUuid"])],
)
data class SyncChange(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tableName: String,
    val rowUuid: String,
    val operation: String, // INSERT, UPDATE, DELETE
    val createdAt: Long = System.currentTimeMillis(),
    val attempts: Int = 0,
    val lastError: String? = null,
)

@Entity(tableName = "sync_peers")
data class SyncPeer(
    @PrimaryKey val deviceId: String,
    val deviceCode: String = "",
    val lastBatchApplied: Long = 0L,
    val lastSeenAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "sync_pending",
    indices = [Index("missingParentUuid"), Index("tableName")],
)
data class SyncPending(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tableName: String,
    val rowUuid: String,
    val payload: String,
    val missingParentUuid: String,
    val receivedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "sync_outbox")
data class SyncOutbox(
    @PrimaryKey val batchNo: Long,
    val fileName: String,
    val payload: ByteArray,
    val sha256: String,
    val rowCount: Int,
    val status: String, // PENDING, UPLOADED
    val createdAt: Long = System.currentTimeMillis(),
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as SyncOutbox
        return batchNo == other.batchNo && fileName == other.fileName && sha256 == other.sha256
    }

    override fun hashCode(): Int = batchNo.hashCode()
}

/**
 * هوية المزامنة على هذا الجهاز كما تُقرأ من `device_info` لمراقبة التغيّر (المرحلة 8). ليست كياناً.
 * [storeId] فارغ يعني أن الجهاز غير مرتبط بمتجر، و[syncEnabled] هو مفتاح التفعيل والتعطيل.
 */
data class SyncIdentityRow(
    val storeId: String,
    val syncEnabled: Boolean,
)
