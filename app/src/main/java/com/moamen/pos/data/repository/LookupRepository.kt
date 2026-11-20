package com.moamen.pos.data.repository

import com.moamen.pos.data.dao.PosDao
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.ReturnItem
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.data.model.StockMovement

/**
 * استعلامات قراءة لمرة واحدة (suspend) تحتاجها عمليات الواجهة (طباعة، مرتجعات، مشتريات) بدل أن تستورد طبقة الـ Dao مباشرة
 * (خطة 3.3: الاتجاه الوحيد المسموح UI ← ViewModel ← Repository ← Dao). القراءة فقط، ولا منطق أعمال هنا.
 * ما كان موجودًا أصلًا في [PosRepository] (المنتجات والمستخدمون وفواتير الشراء...) يبقى هناك ولا يتكرر.
 */
class LookupRepository(
    private val dao: PosDao,
) {
    suspend fun getOrderById(orderId: Long): Order? = dao.getOrderById(orderId)

    suspend fun getOrderItemsForOrderSync(orderId: Long): List<OrderItem> = dao.getOrderItemsForOrderSync(orderId)

    suspend fun getCategoryById(id: Long): Category? = dao.getCategoryById(id)

    /** تصنيف كل منتج من [productIds] (null = منتج بلا تصنيف أو اتحذف). بيتستخدم لتوزيع بون التحضير على المحطات. */
    suspend fun getProductCategoryIds(productIds: Collection<Long>): Map<Long, Long?> =
        productIds.distinct().associateWith { dao.getProductById(it)?.categoryId }

    suspend fun getReturnTransactionById(returnId: Long): ReturnTransaction? = dao.getReturnTransactionById(returnId)

    suspend fun getReturnTransactionsForOrderSync(orderId: Long): List<ReturnTransaction> = dao.getReturnTransactionsForOrderSync(orderId)

    suspend fun getReturnItemsForReturnIdsSync(returnIds: List<Long>): List<ReturnItem> = dao.getReturnItemsForReturnIdsSync(returnIds)

    suspend fun getPurchaseReturnMovements(invoiceId: Long): List<StockMovement> = dao.getPurchaseReturnMovements(invoiceId)
}
