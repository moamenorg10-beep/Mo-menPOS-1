package com.moamen.pos.sync

/**
 * حالة المزامنة على هذا الجهاز (المرحلة 8، قسم «تفعيل المزامنة وتعطيلها»).
 *
 * - [UNLINKED]: لا متجر على الجهاز (`storeId` فارغ). المفتاح مطفأ.
 * - [ENABLED]: عضو في المتجر والمزامنة تعمل.
 * - [PAUSED]: عضو في المتجر والمزامنة معطّلة (إيقاف مؤقت، لا مغادرة). لا شبكة، والتقاط التغييرات مستمر.
 */
enum class SyncMode { UNLINKED, ENABLED, PAUSED }

/** ما تحتاجه خطوة «تفعيل» من المستخدم قبل أن تبدأ المزامنة فعلاً. */
enum class EnableStep {
    /** المزامنة مفعّلة أصلاً. */
    ALREADY_ENABLED,

    /** لا متجر على الجهاز: يُفتح مسار «ربط Drive» وتأكيد المتجر (الانضمام بإنترنت مرة واحدة). */
    NEEDS_JOIN,

    /** عضو في متجر لكن لا حساب Drive مختار (مثلاً بعد إعادة تهيئة الربط). */
    NEEDS_LINK,

    /** سُحبت الصلاحية أو حُذف الحساب: لافتة «يلزم ربط Drive من جديد». */
    NEEDS_RELINK,

    /** يُتحقق من رقم صيغة المتجر ثم تُفعَّل المزامنة وتبدأ دورة فورية. */
    PROCEED,
}

/** شدة تحذير الإيقاف الطويل. */
enum class PauseSeverity {
    /** لا إيقاف. */
    NONE,

    /** لافتة دائمة على الجهاز طوال الإيقاف. */
    BANNER,

    /** مرّت 24 ساعة: تنبيه للمدير. */
    ALERT_24H,

    /** مرّت 7 أيام (عتبة `sync_pending` نفسها): تنبيه أشد يذكر حجم الطابور. */
    ALERT_7D,
}

/**
 * قواعد المفتاح والجدولة كدوال نقية، بلا شبكة ولا قاعدة بيانات ولا Android، فتُختبر مباشرة.
 */
object SyncSwitchPolicy {
    const val HOUR_MS = 60L * 60 * 1000
    const val DAY_MS = 24L * HOUR_MS

    /** تنبيه المدير بعد 24 ساعة من الإيقاف. */
    const val PAUSE_ALERT_AFTER_MS = DAY_MS

    /** تنبيه أشد بعد 7 أيام (نفس عتبة صفوف `sync_pending`). */
    const val PAUSE_STRONG_ALERT_AFTER_MS = 7 * DAY_MS

    /** تجميع التغييرات المتقاربة: يُطلب الإرسال بعد هدوء بضع ثوانٍ. */
    const val CHANGE_DEBOUNCE_MS = 3_000L

    /** السحب الدوري والتطبيق مفتوح: بين 30 و60 ثانية (الخطة). يُقاس معدل الطلبات في المرحلة 9. */
    const val FOREGROUND_POLL_INTERVAL_MS = 45_000L

    /** أقل فاصل للعمل الدوري في الخلفية في أندرويد. */
    const val PERIODIC_INTERVAL_MINUTES = 15L

    /** فحص استحقاق اللقطة والتنظيف مرة كل نصف ساعة على الأكثر، لا في كل دورة. */
    const val MAINTENANCE_INTERVAL_MS = 30L * 60 * 1000

    /** أقصى عدد دورات متتالية يجريها عامل الخلفية الواحد إن وصلت تغييرات أثناء عمله. */
    const val MAX_WORKER_CYCLES = 3

    /** فرق الساعة الذي تظهر عنده لافتة «ساعة الجهاز غير مضبوطة» (دقيقتان). */
    const val CLOCK_WARNING_THRESHOLD_MS = 2L * 60 * 1000

    fun modeOf(
        storeId: String,
        syncEnabled: Boolean,
    ): SyncMode =
        when {
            storeId.isBlank() -> SyncMode.UNLINKED
            syncEnabled -> SyncMode.ENABLED
            else -> SyncMode.PAUSED
        }

    /** الشبكة مسموحة في حالة واحدة فقط. التعطيل لا يُخرج أي طلب. */
    fun allowsNetwork(mode: SyncMode): Boolean = mode == SyncMode.ENABLED

    /**
     * التقاط التغييرات المحلية شرطه وجود متجر لا تفعيل المزامنة، فلا يضيع شيء أثناء الإيقاف.
     * (مرآة لشرط المشغّلات؛ تُستعمل في الاختبارات والتوثيق.)
     */
    fun capturesChanges(storeId: String): Boolean = storeId.isNotBlank()

    /** المفتاح للمدير صاحب صلاحية الإعدادات فقط (شرط ربط Drive نفسه). غيره يرى الحالة للقراءة. */
    fun canChangeSwitch(
        isAdmin: Boolean,
        hasSettingsPermission: Boolean,
    ): Boolean = isAdmin && hasSettingsPermission

    /** الخطوة اللازمة عند محاولة التشغيل. */
    fun enableStep(
        mode: SyncMode,
        linkedEmail: String?,
        needsRelink: Boolean,
    ): EnableStep =
        when (mode) {
            SyncMode.ENABLED -> {
                EnableStep.ALREADY_ENABLED
            }

            SyncMode.UNLINKED -> {
                EnableStep.NEEDS_JOIN
            }

            SyncMode.PAUSED -> {
                when {
                    linkedEmail.isNullOrBlank() -> EnableStep.NEEDS_LINK
                    needsRelink -> EnableStep.NEEDS_RELINK
                    else -> EnableStep.PROCEED
                }
            }
        }

    /** شدة التحذير بحسب مدة الإيقاف. [pausedSinceMs] هو وقت الإيقاف، أو null إن لم يُعرف. */
    fun pauseSeverity(
        mode: SyncMode,
        pausedSinceMs: Long?,
        nowMs: Long,
    ): PauseSeverity {
        if (mode != SyncMode.PAUSED) return PauseSeverity.NONE
        val pausedFor = if (pausedSinceMs == null) 0L else (nowMs - pausedSinceMs).coerceAtLeast(0L)
        return when {
            pausedFor >= PAUSE_STRONG_ALERT_AFTER_MS -> PauseSeverity.ALERT_7D
            pausedFor >= PAUSE_ALERT_AFTER_MS -> PauseSeverity.ALERT_24H
            else -> PauseSeverity.BANNER
        }
    }

    /** نص اللافتة الدائمة أثناء الإيقاف، أو null خارجه. */
    fun pausedBannerText(
        mode: SyncMode,
        unsentOperations: Int,
    ): String? = if (mode == SyncMode.PAUSED) "المزامنة متوقفة، $unsentOperations عملية لم تُرسل" else null

    /** نص تنبيه الإيقاف الطويل، أو null إن لم يبلغ العتبة. */
    fun pauseAlertText(
        severity: PauseSeverity,
        unsentOperations: Int,
    ): String? =
        when (severity) {
            PauseSeverity.ALERT_24H -> {
                "المزامنة متوقفة منذ أكثر من 24 ساعة. في الطابور $unsentOperations عملية لم تُرسل."
            }

            PauseSeverity.ALERT_7D -> {
                "المزامنة متوقفة منذ أكثر من 7 أيام ويتأخر هذا الجهاز عن بقية المتجر. " +
                    "في الطابور $unsentOperations عملية لم تُرسل، وقد يلزم بعد التفعيل إعادة تهيئة من اللقطة."
            }

            else -> {
                null
            }
        }

    /** هل يُستعمل عدّ الأرقام من الطابور (يفيد وصفاً للمدير). كلا الحالتين تحسبان الطابور وصندوق الصادر. */
    fun unsentOperations(
        queuedRows: Int,
        pendingOutboxRows: Int,
    ): Int = queuedRows.coerceAtLeast(0) + pendingOutboxRows.coerceAtLeast(0)

    /** هل مرّ على آخر فحص صيانة ما يكفي لإجراء فحص جديد. */
    fun isMaintenanceDue(
        lastMaintenanceMs: Long?,
        nowMs: Long,
    ): Boolean = lastMaintenanceMs == null || nowMs - lastMaintenanceMs >= MAINTENANCE_INTERVAL_MS

    /** فرق الساعة المقيس أكبر من العتبة فتظهر اللافتة (دون منع بيع ولا تعديل). */
    fun isClockSkewed(clockOffsetMs: Long?): Boolean = clockOffsetMs != null && kotlin.math.abs(clockOffsetMs) > CLOCK_WARNING_THRESHOLD_MS

    /**
     * هل يُحاول رفع الطابور قبل استعادة أو إعادة تهيئة. في الإيقاف لا شبكة، فلا محاولة:
     * العمليات غير المرفوعة تمنع العملية حتى تُفعَّل المزامنة وتُرفع أو يؤكد المدير مرتين.
     */
    fun mayFlushBeforeDestructiveChange(mode: SyncMode): Boolean = mode == SyncMode.ENABLED

    /**
     * قرار «ارفع أولاً» للاستعادة وإعادة التهيئة بعد محاولة الرفع (إن أُجريت).
     * بلا متجر على الجهاز لا شيء يُرفع ولا شيء يُنشر، فالعملية مسموحة.
     */
    fun destructiveGate(
        mode: SyncMode,
        unsentOperations: Int,
        managerConfirmedTwice: Boolean,
    ): RestoreGate =
        if (mode == SyncMode.UNLINKED) {
            RestoreGate.Allowed
        } else {
            RestoreSafetyPolicy.evaluate(unsentOperations, managerConfirmedTwice)
        }
}
