package com.moamen.pos.sync

/** الكيانات التي تُعاد حساب أرصدتها بعد تطبيق الدفعة. */
internal class AffectedEntities(
    val stockItems: MutableSet<Long>,
    val customers: MutableSet<Long>,
    val suppliers: MutableSet<Long>,
)
