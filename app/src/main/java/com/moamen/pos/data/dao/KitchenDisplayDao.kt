package com.moamen.pos.data.dao

import androidx.room.Query
import com.moamen.pos.data.model.HeldInvoice
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import kotlinx.coroutines.flow.Flow

/**
 * استعلامات شاشة التحضير وتحديث حالة بنود المطبخ ووقت الطلب (خطة الطاولات، المرحلة 6). جزء من PosDao.
 *
 * السطر بيتحدد بـ(الطلب، الصنف، الحجم، الدفعة) بدل معرّف الصف، لأن نفس المعيار بيحدد السطر في السلة
 * (`KitchenBatches`). الحجم الفاضي (null) بيتقارن بـ`IFNULL(variantId, 0)` لأن `NULL = NULL` في SQL مش صحيح.
 * الأسطر الملغية (`kitchenCancelledAt`) ما بتتغيّرش. وقت الجاهزية بيتحسب جوّه الاستعلام بدقة الثانية
 * (الحالة `READY` = [com.moamen.pos.data.model.KitchenItemStatus.READY])، وبيتمسح لما الحالة ترجع لغير جاهز.
 */
interface KitchenDisplayDao {
    /**
     * الفواتير المعلّقة اللي فيها أصناف اتبعتت للمطبخ. الاستعلام بيربط جدول البنود، فأي تغيير حالة بند
     * بيعيد إصدار القائمة (مراقبة جدول الفواتير لوحده ما كانتش هتشوف تغيير البنود).
     */
    @Query(
        "SELECT DISTINCT h.* FROM held_invoices h " +
            "INNER JOIN held_invoice_items i ON i.heldInvoiceId = h.id " +
            "WHERE i.kitchenBatch > 0 ORDER BY h.createdAt",
    )
    fun observeHeldWithSentItems(): Flow<List<HeldInvoice>>

    /**
     * الطلبات المدفوعة (غير الملغية) اللي فيها أصناف اتبعتت للمطبخ من [sinceMillis]. نفس فكرة الربط بجدول البنود
     * علشان تغيير الحالة يتشاف. الطلب الأقدم من الفترة بيختفي حتى لو فيه صنف ما اتعلّمش جاهز.
     */
    @Query(
        "SELECT DISTINCT o.* FROM orders o " +
            "INNER JOIN order_items i ON i.orderId = o.id " +
            "WHERE i.kitchenBatch > 0 AND i.kitchenSentAt >= :sinceMillis AND i.deletedAt IS NULL " +
            "AND o.deletedAt IS NULL AND o.status <> 'CANCELLED' ORDER BY o.createdAt",
    )
    fun observeOrdersWithSentItems(sinceMillis: Long): Flow<List<Order>>

    /** بنود المطبخ (اللي اتبعتت) للطلبات المدفوعة دي. */
    @Query("SELECT * FROM order_items WHERE orderId IN (:orderIds) AND kitchenBatch > 0 AND deletedAt IS NULL ORDER BY id")
    suspend fun getKitchenOrderItems(orderIds: List<Long>): List<OrderItem>

    @Query(
        "UPDATE held_invoice_items SET kitchenStatus = :status, " +
            "kitchenReadyAt = CASE WHEN :status = 'READY' THEN CAST(strftime('%s', 'now') AS INTEGER) * 1000 ELSE NULL END " +
            "WHERE heldInvoiceId = :heldInvoiceId AND productId = :productId " +
            "AND IFNULL(variantId, 0) = IFNULL(:variantId, 0) AND kitchenBatch = :batch AND kitchenCancelledAt IS NULL",
    )
    suspend fun setHeldItemKitchenStatus(
        heldInvoiceId: Long,
        productId: Long,
        variantId: Long?,
        batch: Int,
        status: String,
    ): Int

    @Query(
        "UPDATE order_items SET kitchenStatus = :status, " +
            "kitchenReadyAt = CASE WHEN :status = 'READY' THEN CAST(strftime('%s', 'now') AS INTEGER) * 1000 ELSE NULL END " +
            "WHERE orderId = :orderId AND productId = :productId " +
            "AND IFNULL(variantId, 0) = IFNULL(:variantId, 0) AND kitchenBatch = :batch AND kitchenCancelledAt IS NULL",
    )
    suspend fun setOrderItemKitchenStatus(
        orderId: Long,
        productId: Long,
        variantId: Long?,
        batch: Int,
        status: String,
    ): Int

    /** يعلّم كل أصناف الفاتورة المعلّقة المرسلة (غير الملغية وغير الجاهزة) جاهزة. */
    @Query(
        "UPDATE held_invoice_items SET kitchenStatus = 'READY', kitchenReadyAt = CAST(strftime('%s', 'now') AS INTEGER) * 1000 " +
            "WHERE heldInvoiceId = :heldInvoiceId AND kitchenBatch > 0 AND kitchenCancelledAt IS NULL AND kitchenStatus <> 'READY'",
    )
    suspend fun markAllHeldItemsReady(heldInvoiceId: Long): Int

    /** يعلّم كل أصناف الطلب المدفوع المرسلة (غير الملغية وغير الجاهزة) جاهزة. */
    @Query(
        "UPDATE order_items SET kitchenStatus = 'READY', kitchenReadyAt = CAST(strftime('%s', 'now') AS INTEGER) * 1000 " +
            "WHERE orderId = :orderId AND kitchenBatch > 0 AND kitchenCancelledAt IS NULL AND kitchenStatus <> 'READY'",
    )
    suspend fun markAllOrderItemsReady(orderId: Long): Int

    /** تعديل الشيف لوقت الفاتورة المعلّقة بالثواني، أو null لإرجاعه لحساب أطول صنف. */
    @Query("UPDATE held_invoices SET prepSecondsOverride = :seconds WHERE id = :heldInvoiceId")
    suspend fun setHeldPrepOverride(
        heldInvoiceId: Long,
        seconds: Int?,
    ): Int

    /** تعديل الشيف لوقت الطلب المدفوع بالثواني، أو null لإرجاعه لحساب أطول صنف. */
    @Query("UPDATE orders SET prepSecondsOverride = :seconds WHERE id = :orderId")
    suspend fun setOrderPrepOverride(
        orderId: Long,
        seconds: Int?,
    ): Int
}
