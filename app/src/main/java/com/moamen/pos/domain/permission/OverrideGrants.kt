package com.moamen.pos.domain.permission

/**
 * إذن تجاوز واحد منحه مدير لمستخدم محدد: [actions] هي العمليات التي يغطيها، و[scope] معرّف العملية المقصودة
 * (رقم فاتورة مثلاً) أو null لأي نطاق. يستهلكه استدعاء واحد فقط وينتهي في [expiresAtMs].
 */
data class OverrideGrant(
    val actions: Set<ActionPermission>,
    val requesterId: Long,
    val approverId: Long,
    val scope: Long?,
    val expiresAtMs: Long,
)

/**
 * سجل أذونات التجاوز المعلّقة (في الذاكرة فقط، لا يُحفظ ولا يُزامَن): الموافقة تُمنح بعد إدخال كلمة مرور المدير،
 * وأول عملية مطابقة تستهلكها. هكذا يبقى الفحص في الـViewModel (لا في الواجهة) ولا يُفتح باب دائم بعد موافقة واحدة.
 *
 * مرتبط بالمستخدم الطالب والعمليات ونطاقها ومدّتها ([ttlMs])، وثمة سقف لعدد الأذونات المعلّقة. آمن للاستدعاء من أكثر من خيط.
 */
class OverrideGrants(
    private val ttlMs: Long = DEFAULT_TTL_MS,
    private val maxPending: Int = MAX_PENDING,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    private val grants = mutableListOf<OverrideGrant>()

    /** يمنح إذناً جديداً للطالب [requesterId] بموافقة [approverId]. الأقدم يُحذف إن امتلأ السجل. */
    fun issue(
        actions: Set<ActionPermission>,
        requesterId: Long,
        approverId: Long,
        scope: Long? = null,
    ): OverrideGrant {
        val grant = OverrideGrant(actions.toSet(), requesterId, approverId, scope, clock() + ttlMs)
        synchronized(grants) {
            purgeExpired()
            while (grants.size >= maxPending) grants.removeAt(0)
            grants += grant
        }
        return grant
    }

    /**
     * يستهلك إذناً يغطي كل [actions] للطالب [requesterId] في النطاق [scope]، ويعيد true إن وُجد. إذن بلا نطاق
     * يغطي أي نطاق، وإذن بنطاق لا يغطي غير نطاقه. [actions] الفارغة لا تحتاج إذناً (true بلا استهلاك).
     */
    fun consume(
        actions: Set<ActionPermission>,
        requesterId: Long,
        scope: Long? = null,
    ): Boolean {
        if (actions.isEmpty()) return true
        synchronized(grants) {
            purgeExpired()
            val index =
                grants.indexOfFirst {
                    it.requesterId == requesterId && it.actions.containsAll(actions) && (it.scope == null || it.scope == scope)
                }
            if (index < 0) return false
            grants.removeAt(index)
            return true
        }
    }

    /** هل يوجد إذن حيّ يغطي [actions] للطالب في [scope] دون استهلاكه؟ (للقرار المسبق قبل أن تنجح العملية فعلاً). */
    fun has(
        actions: Set<ActionPermission>,
        requesterId: Long,
        scope: Long? = null,
    ): Boolean {
        if (actions.isEmpty()) return true
        synchronized(grants) {
            purgeExpired()
            return grants.any {
                it.requesterId == requesterId && it.actions.containsAll(actions) && (it.scope == null || it.scope == scope)
            }
        }
    }

    /** يسقط كل أذونات [requesterId] (عند خروجه أو تبديل المستخدم). */
    fun clearFor(requesterId: Long) {
        synchronized(grants) { grants.removeAll { it.requesterId == requesterId } }
    }

    fun clear() {
        synchronized(grants) { grants.clear() }
    }

    /** عدد الأذونات الحية (للاختبار والتشخيص). */
    fun pendingCount(): Int =
        synchronized(grants) {
            purgeExpired()
            grants.size
        }

    private fun purgeExpired() {
        val now = clock()
        grants.removeAll { it.expiresAtMs <= now }
    }

    companion object {
        /** دقيقتان تكفيان لإكمال العملية بعد موافقة المدير، وتقصر نافذة إساءة الاستخدام. */
        const val DEFAULT_TTL_MS = 120_000L
        const val MAX_PENDING = 8
    }
}
