package com.moamen.pos.sync

/** نوع التنبيه الذي تُظهره المزامنة للمدير (تعرضه المرحلة 8). */
enum class SyncAlertType {
    /** رُصدت دفعة برقم أعلى ولم تظهر الدفعة التالية المتوقعة خلال [SyncCoordinator.MISSING_BATCH_ALERT_AFTER_MS]. */
    MISSING_BATCH,

    /** توقف سحب مسار جهاز بعينه (ملف تالف، فجوة، فشل تطبيق...). باقي الأجهزة تستمر ولا تُتخطى الدفعة أبداً. */
    PEER_STOPPED,

    /** ملفان بالاسم نفسه ومجموعاهما (SHA-256) مختلفان في مسار جهاز آخر. */
    DUPLICATE_MISMATCH,

    /** على Drive ملف بنفس اسم دفعة هذا الجهاز لكن بمحتوى مختلف عن الدفعة المثبَّتة في sync_outbox. */
    UPLOAD_CONFLICT,

    /** صفوف في `sync_pending` تنتظر أباها منذ أكثر من 7 أيام (يضيفه [SyncManager] بعد كل دورة). */
    PENDING_STALE,
}

data class SyncAlert(
    val type: SyncAlertType,
    val deviceId: String,
    val batchNo: Long?,
    val message: String,
)

/** نتيجة دورة المزامنة الكاملة. */
data class SyncResult(
    val pushedBatches: Int,
    val pulledBatches: Int,
    val rowsPushed: Int,
    val rowsPulled: Int,
    val clockOffsetMs: Long?,
    /** خطأ تشغيلي (شبكة، صلاحية...) يُعاد المحاولة بعده تلقائياً. التنبيهات التي تحتاج المدير في [alerts]. */
    val error: String? = null,
    val alerts: List<SyncAlert> = emptyList(),
)

data class PushReport(
    val batches: Int,
    val rows: Int,
    val alerts: List<SyncAlert>,
    val error: String?,
)

data class PullReport(
    val batches: Int,
    val rows: Int,
    val alerts: List<SyncAlert>,
    val error: String?,
)

internal fun listFilesFailedMessage(e: Throwable): String = "تعذّر سرد ملفات المزامنة: ${e.message}"

internal fun pullFailedMessage(
    peer: String,
    e: Throwable,
): String = "تعذّر السحب من الجهاز $peer: ${e.message}"

internal fun corruptBatchMessage(e: Throwable): String = "ملف الدفعة تالف أو غير مقروء: ${e.message}"
