package com.moamen.pos.sync

import com.moamen.pos.data.model.SyncPeer

/** ما الذي أطلق دورة المزامنة. للتشخيص ولقرارات بسيطة (إعادة التهيئة من اللقطة بعد الاستئناف). */
enum class SyncTrigger { CHANGE, POLL, APP_OPEN, SHIFT_CLOSED, MANUAL, RESUMED, JOINED, WORKER }

/** سبب تخطي الدورة بلا أي طلب شبكة. */
enum class SkipReason {
    /** الجهاز غير مرتبط أو المزامنة متوقفة. */
    NOT_ENABLED,

    /** سُحبت الصلاحية أو حُذف الحساب: لافتة «يلزم ربط Drive من جديد». */
    NEEDS_RELINK,

    /** تعذّر الحصول على رمز الوصول الآن (شبكة أو Play Services). يُعاد لاحقاً دون تنبيه. */
    NO_SESSION,

    /** دورة أخرى جارية؛ طُلب منها تكرار نفسها إن لزم. */
    IN_PROGRESS,

    /** خطة الترخيص الحالية لا تشمل المزامنة: تتوقف الدورات وتبقى البيانات على الجهاز كما هي. */
    PLAN_EXCLUDED,
}

sealed class CycleOutcome {
    data class Skipped(
        val reason: SkipReason,
    ) : CycleOutcome()

    data class Done(
        val result: SyncResult,
        /** null إن لم يحن موعد فحص الصيانة. */
        val maintenance: MaintenanceReport?,
    ) : CycleOutcome()
}

/** نتيجة طلب تشغيل المفتاح أو إطفائه. */
sealed class ToggleResult {
    object Enabled : ToggleResult()

    object Disabled : ToggleResult()

    /** الحالة المطلوبة قائمة أصلاً. */
    object AlreadyInState : ToggleResult()

    /** يلزم إجراء من المدير قبل التشغيل: ربط، أو إعادة ربط، أو انضمام إلى متجر. */
    data class NeedsStep(
        val step: EnableStep,
    ) : ToggleResult()

    /** صيغة المتجر أحدث من هذا التطبيق أو يلزم تحديثه («حدّث التطبيق»). لم يُغيَّر شيء. */
    data class StoreRefused(
        val compatibility: StoreCompatibility,
    ) : ToggleResult()

    data class Failed(
        val message: String,
    ) : ToggleResult()
}

sealed class JoinResult {
    data class Joined(
        val storeId: String,
        val deviceCode: Char,
        val createdStore: Boolean,
    ) : JoinResult()

    data class Refused(
        val compatibility: StoreCompatibility,
    ) : JoinResult()

    object SnapshotNotYetVisible : JoinResult()

    data class AlreadyInAnotherStore(
        val localStoreId: String,
    ) : JoinResult()

    data class Failed(
        val message: String,
    ) : JoinResult()
}

/** نتيجة عملية مدمّرة (استعادة، إعادة تهيئة، مغادرة) محروسة بشرط «ارفع أولاً». */
sealed class GuardedResult<out T> {
    /** منعت العملية: عمليات لم تُرفع وتعذّر رفعها. لم يُمسّ شيء. */
    data class Blocked(
        val unsentOperations: Int,
    ) : GuardedResult<Nothing>()

    data class Done<T>(
        val value: T,
    ) : GuardedResult<T>()
}

/** ماذا يحدث لهوية المزامنة بعد نجاح عملية مدمّرة. */
enum class IdentityReset {
    /** لا شيء (العملية لا تمس هوية الجهاز). */
    NONE,

    /** مغادرة المتجر: يبقى `deviceId` وعدّاد الدفعات ليستأنف الجهاز مساره إن عاد. */
    LEAVE_STORE,

    /** استعادة نسخة: يصير الجهاز جديداً للمتجر (`deviceId` جديد)، ويبقى ربط Drive. */
    NEW_DEVICE,

    /** إعادة تهيئة المصنع: كل شيء يُمسح بما فيه ربط Drive. */
    FACTORY,
}

/** حالة المزامنة كما تعرضها الواجهة. */
data class SyncUiState(
    val mode: SyncMode = SyncMode.UNLINKED,
    val storeId: String = "",
    val linkedEmail: String? = null,
    /** اسم مجلد المزامنة للعرض (الهوية [linkedEmail] عنوانه). */
    val linkedLabel: String? = null,
    val needsRelink: Boolean = false,
    val unsentOperations: Int = 0,
    val running: Boolean = false,
    val lastSyncAt: Long? = null,
    val lastError: String? = null,
    val alerts: List<SyncAlert> = emptyList(),
    val peers: List<SyncPeer> = emptyList(),
    val pausedSinceMs: Long? = null,
    val clockOffsetMs: Long? = null,
) {
    val clockSkewed: Boolean
        get() = SyncSwitchPolicy.isClockSkewed(clockOffsetMs)
}

internal fun enableFailedMessage(e: Throwable): String = "تعذّر التفعيل: ${e.message ?: e.javaClass.simpleName}"

internal fun joinFailedMessage(e: Throwable): String = "تعذّر الانضمام: ${e.message ?: e.javaClass.simpleName}"

internal fun driveUnreachableMessage(e: Throwable): String = "تعذّر الوصول إلى Drive: ${e.message ?: "تحقق من الإنترنت"}"
