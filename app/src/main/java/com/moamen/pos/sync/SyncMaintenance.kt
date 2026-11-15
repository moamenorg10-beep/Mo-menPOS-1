package com.moamen.pos.sync

import com.moamen.pos.data.AppDatabase
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.util.zip.GZIPInputStream

/** ملف دفعة على Drive بعد تفكيك اسمه. */
data class BatchFile(
    val id: String,
    val deviceId: String,
    val batchNo: Long,
    val createdTime: Long,
)

/** ما يُحذف في دورة تنظيف (معرّفات ملفات Drive). */
data class CleanupPlan(
    val batchFileIds: List<String>,
    val snapshotFileIds: List<String>,
)

/** ما حُذف فعلاً في دورة التنظيف. */
data class CleanupReport(
    val batchesDeleted: Int,
    val snapshotsDeleted: Int,
)

/** نتيجة دورة الصيانة: هل كُتبت لقطة، وما حُذف بعدها. */
data class MaintenanceReport(
    val snapshotWritten: Boolean,
    val cleanup: CleanupReport,
)

/** كل صفحات قائمة الملفات بالبادئة حتى النهاية. */
suspend fun SyncTransport.listAllFiles(prefix: String): List<RemoteFileInfo> {
    val out = mutableListOf<RemoteFileInfo>()
    var token: String? = null
    do {
        val page = listFiles(prefix = prefix, pageSize = 100, pageToken = token)
        out.addAll(page.files)
        token = page.nextPageToken
    } while (token != null)
    return out
}

/**
 * قواعد التنظيف والاستحقاق كدوال نقية، بلا Drive ولا قاعدة بيانات.
 */
object SyncCleanupPolicy {
    /** لا تُحذف دفعة أحدث من هذا العمر حتى لو غطتها اللقطة (الخطة: 30 يوماً). */
    const val BATCH_RETENTION_MS = 30L * 24 * 60 * 60 * 1000

    private val snapshotOrder = compareBy<RemoteFileInfo>({ it.createdTime }, { it.id })

    /** أحدث لقطة للمتجر. التساوي في الوقت يُحسم بالمعرّف، كما في اختيار `store.json`. */
    fun newestSnapshot(snapshots: List<RemoteFileInfo>): RemoteFileInfo? = snapshots.maxWithOrNull(snapshotOrder)

    /**
     * [coveredThrough]: لكل جهاز، آخر دفعة تدخل في أحدث لقطة (المستخرجة من محتواها).
     * الدفعة التي رقمها ≤ هذا الرقم وعمرها تجاوز الحد تُحذف، لأن أي جهاز ينضم لاحقاً ينزل اللقطة ثم يكمّل بعدها.
     * دفعة لجهاز غير موجود في الخريطة لا تُحذف. ولا تُحذف شيئاً بلا لقطة.
     * الجهاز المتأخر عن هذه الدفعات يُكشف بقاعدة الفجوة فيعيد التهيئة من اللقطة، ولا يبقى عالقاً.
     * تُحذف كل اللقطات عدا أحدثها.
     */
    fun plan(
        batches: List<BatchFile>,
        snapshots: List<RemoteFileInfo>,
        coveredThrough: Map<String, Long>?,
        nowMs: Long,
    ): CleanupPlan {
        val newest = newestSnapshot(snapshots)
        if (newest == null || coveredThrough == null) return CleanupPlan(emptyList(), emptyList())

        val cutoff = nowMs - BATCH_RETENTION_MS
        val batchIds =
            batches
                .filter { batch ->
                    val covered = coveredThrough[batch.deviceId]
                    covered != null && batch.batchNo <= covered && batch.createdTime < cutoff
                }.map { it.id }
        val snapshotIds = snapshots.filter { it.id != newest.id }.map { it.id }
        return CleanupPlan(batchIds, snapshotIds)
    }

    /** عدد الدفعات التي وصلت بعد وقت معيّن (بالوقت الذي يضعه Drive). */
    fun batchesAfter(
        batches: List<BatchFile>,
        timeMs: Long,
    ): Int = batches.count { it.createdTime > timeMs }
}

/**
 * صيانة Drive (المرحلة 7): كتابة اللقطة حين تستحق، ثم تنظيف ما غطّته.
 * يشغّلها الجهاز الذي وجد اللقطة مستحقة، ولا تحتاج قفلاً لأن كل عملية حذف تكرارها آمن.
 */
class SyncMaintenance(
    private val db: AppDatabase,
    private val transport: SyncTransport,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
) {
    private val snapshotWriter = SnapshotWriter(db, transport, nowMs)

    /** اللقطة مستحقة إن لم توجد، أو تجاوزت الدفعات بعدها الحد، أو مرّ عليها أسبوع. */
    suspend fun isSnapshotDue(storeId: String): Boolean {
        val newest = SyncCleanupPolicy.newestSnapshot(listSnapshots(storeId)) ?: return true
        val batchesAfter = SyncCleanupPolicy.batchesAfter(listBatches(), newest.createdTime)
        return SnapshotPolicy.isDue(batchesAfter, nowMs() - newest.createdTime)
    }

    /** إن كانت اللقطة مستحقة تُكتب الآن، ثم يُنظَّف Drive عمّا غطّته أحدث لقطة. */
    suspend fun runMaintenance(
        storeId: String,
        deviceId: String,
    ): MaintenanceReport {
        val written = isSnapshotDue(storeId)
        if (written) snapshotWriter.write(storeId, deviceId)
        return MaintenanceReport(written, cleanup(storeId))
    }

    /** يحذف ما غطّته أحدث لقطة وتجاوز العمر. إن لم تُقرأ اللقطة أو لم توجد فلا يُحذف شيء. */
    suspend fun cleanup(storeId: String): CleanupReport {
        val snapshots = listSnapshots(storeId)
        val newest = SyncCleanupPolicy.newestSnapshot(snapshots) ?: return CleanupReport(0, 0)
        val bytes = transport.downloadFile(newest.id)?.first ?: return CleanupReport(0, 0)
        val json = parseSnapshot(bytes, storeId) ?: return CleanupReport(0, 0)

        val plan = SyncCleanupPolicy.plan(listBatches(), snapshots, coverageOf(json), nowMs())

        var batches = 0
        for (id in plan.batchFileIds) if (transport.deleteFile(id)) batches++
        var snapshotCount = 0
        for (id in plan.snapshotFileIds) if (transport.deleteFile(id)) snapshotCount++
        return CleanupReport(batches, snapshotCount)
    }

    private suspend fun listSnapshots(storeId: String): List<RemoteFileInfo> {
        val prefix = SyncJoinService.snapshotPrefix(storeId)
        return transport.listAllFiles(prefix).filter { it.name.startsWith(prefix) }
    }

    private suspend fun listBatches(): List<BatchFile> =
        transport.listAllFiles("log_").mapNotNull { file ->
            val (deviceId, batchNo) = SyncCoordinator.parseBatchFileName(file.name) ?: return@mapNotNull null
            BatchFile(file.id, deviceId, batchNo, file.createdTime)
        }

    companion object {
        /** ما تغطيه اللقطة لكل جهاز: الكاتب بـ`batchNo`، وبقية الأجهزة بمؤشراتها وقت الالتقاط. */
        fun coverageOf(snapshot: JSONObject): Map<String, Long> {
            val coverage = mutableMapOf<String, Long>()
            val indicators = snapshot.optJSONObject("indicators")
            if (indicators != null) {
                val peers = indicators.keys()
                while (peers.hasNext()) {
                    val peer = peers.next()
                    coverage[peer] = indicators.optLong(peer, 0L)
                }
            }
            val writer = snapshot.optString("deviceId")
            if (writer.isNotEmpty()) coverage[writer] = snapshot.optLong("batchNo", 0L)
            return coverage
        }

        /** null إن تعذّر فك اللقطة أو كانت لمتجر آخر. */
        private fun parseSnapshot(
            bytes: ByteArray,
            storeId: String,
        ): JSONObject? =
            try {
                val text = String(GZIPInputStream(bytes.inputStream()).use { it.readBytes() }, StandardCharsets.UTF_8)
                JSONObject(text).takeIf { it.optString("storeId") == storeId }
            } catch (_: java.io.IOException) {
                null
            } catch (_: org.json.JSONException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
    }
}
