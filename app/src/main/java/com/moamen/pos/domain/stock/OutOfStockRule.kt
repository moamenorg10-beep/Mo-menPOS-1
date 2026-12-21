package com.moamen.pos.domain.stock

/** سياسة المتجر عند بيع صنف رصيده لا يكفي (المرحلة 5ب). القيمة المخزَّنة هي [key]. */
enum class OutOfStockPolicy(
    val key: String,
) {
    /** يبيع الجميع. */
    ALLOW("allow"),

    /** لا يبيع أحد، ولا المدير. */
    BLOCK("block"),

    /** يبيع صاحب صلاحية `stock.sell_out`، وغيره بموافقة مدير. */
    MANAGER_OVERRIDE("override"),
    ;

    companion object {
        /** null لقيمة فارغة أو غير معروفة = المتجر لم يختر، فيبقى سلوكه السابق. */
        fun fromKey(key: String): OutOfStockPolicy? = entries.firstOrNull { it.key == key }
    }
}

/** قرار البيع بلا رصيد كافٍ. [usesPermission] = القرار مبني على الصلاحية أو إذن المدير، فيُستهلك الإذن بعد البيع. */
data class OutOfStockDecision(
    val allowed: Boolean,
    val usesPermission: Boolean,
)

object OutOfStockRule {
    /**
     * @param storedPolicy قيمة الإعداد، الفارغة = السلوك السابق.
     * @param permissionsEnforced هل صلاحيات العمليات مفعّلة.
     * @param legacyAllow مفتاح «السماح بالرصيد السالب» القديم، يُعمل به حين لا صلاحيات ولا سياسة صريحة.
     * @param authorized هل المستخدم الحالي يملك الصلاحية أو إذن مدير حيّاً.
     */
    fun decide(
        storedPolicy: String,
        permissionsEnforced: Boolean,
        legacyAllow: Boolean,
        authorized: () -> Boolean,
    ): OutOfStockDecision =
        when (effective(storedPolicy, permissionsEnforced, legacyAllow)) {
            OutOfStockPolicy.ALLOW -> OutOfStockDecision(allowed = true, usesPermission = false)
            OutOfStockPolicy.BLOCK -> OutOfStockDecision(allowed = false, usesPermission = false)
            OutOfStockPolicy.MANAGER_OVERRIDE -> OutOfStockDecision(allowed = authorized(), usesPermission = true)
        }

    /** السياسة المطبَّقة فعلاً. «بموافقة مدير» بلا صلاحيات عمليات لا معنى لها فيُرجع للمفتاح القديم. */
    fun effective(
        storedPolicy: String,
        permissionsEnforced: Boolean,
        legacyAllow: Boolean,
    ): OutOfStockPolicy {
        val chosen = OutOfStockPolicy.fromKey(storedPolicy)
        val legacy = if (legacyAllow) OutOfStockPolicy.ALLOW else OutOfStockPolicy.BLOCK
        return when {
            permissionsEnforced -> chosen ?: OutOfStockPolicy.MANAGER_OVERRIDE
            chosen == null || chosen == OutOfStockPolicy.MANAGER_OVERRIDE -> legacy
            else -> chosen
        }
    }
}
