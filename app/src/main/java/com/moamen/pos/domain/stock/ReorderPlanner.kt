package com.moamen.pos.domain.stock

/** صنف مرشّح لإعادة الطلب: الكمية المفضلة والرصيد الحالي بالميلي-وحدة، والمورد اختياري. */
data class ReorderCandidate(
    val itemId: Long,
    val supplierId: Long?,
    val preferredQty: Long,
    val balance: Long,
)

data class ReorderLine(
    val itemId: Long,
    val required: Long,
)

/** طلب لمورد واحد ([supplierId] فارغ = أصناف بلا مورد محدد). */
data class SupplierOrder(
    val supplierId: Long?,
    val lines: List<ReorderLine>,
)

/**
 * قائمة إعادة الطلب (المرحلة 5ب): المطلوب = الكمية المفضلة − الرصيد، ويُستبعد من لا كمية مفضلة له أو رصيده
 * يكفيها. تُجمَّع حسب المورد، والترتيب ثابت: الموردون بأرقامهم ثم «بلا مورد» أخيراً، والأصناف بأرقامها.
 */
object ReorderPlanner {
    fun plan(items: List<ReorderCandidate>): List<SupplierOrder> =
        items
            .filter { it.preferredQty > 0L && it.balance < it.preferredQty }
            .groupBy { it.supplierId }
            .entries
            .sortedWith(compareBy(nullsLast<Long>()) { it.key })
            .map { (supplier, group) ->
                SupplierOrder(supplier, group.sortedBy { it.itemId }.map { ReorderLine(it.itemId, it.preferredQty - it.balance) })
            }
}
