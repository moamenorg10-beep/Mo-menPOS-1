package com.moamen.pos.sync

import androidx.sqlite.db.SupportSQLiteDatabase
import com.moamen.pos.data.OrderPointsSnapshot
import com.moamen.pos.data.RefundCalculator
import com.moamen.pos.data.ReturnSettlement
import org.json.JSONObject

internal fun SyncMergeEngine.retrySyncPending(
    sqlite: SupportSQLiteDatabase,
    incomingDeviceId: String,
    localDeviceId: String,
    affectedStockItems: MutableSet<Long>,
    affectedBatches: MutableSet<Long>,
    affectedCustomers: MutableSet<Long>,
    affectedSuppliers: MutableSet<Long>,
): Int {
    val pendingCursor =
        sqlite.query(
            "SELECT id, tableName, rowUuid, payload FROM sync_pending ORDER BY id ASC",
        )

    data class PendingRow(
        val id: Long,
        val table: String,
        val rowUuid: String,
        val payloadStr: String,
    )
    val pendingRows = mutableListOf<PendingRow>()
    pendingCursor.use {
        while (it.moveToNext()) {
            pendingRows.add(PendingRow(it.getLong(0), it.getString(1), it.getString(2), it.getString(3)))
        }
    }

    var resolvedCount = 0
    for (pending in pendingRows) {
        val payload = JSONObject(pending.payloadStr)
        val deserialized = SyncPayloadConverter.jsonToRowValues(sqlite, pending.table, payload)
        if (deserialized is DeserializedRowResult.Success) {
            val applied =
                applyRowByConflictPolicy(
                    sqlite = sqlite,
                    tableName = pending.table,
                    rowUuid = pending.rowUuid,
                    values = deserialized.values,
                    incomingHlc = deserialized.hlc,
                    incomingDeviceId = incomingDeviceId,
                    localDeviceId = localDeviceId,
                    affectedStockItems = affectedStockItems,
                    affectedBatches = affectedBatches,
                    affectedCustomers = affectedCustomers,
                    affectedSuppliers = affectedSuppliers,
                )
            if (applied) {
                sqlite.delete("sync_pending", "id = ?", arrayOf(pending.id))
                resolvedCount++
            }
        }
    }
    return resolvedCount
}

/**
 * إعادة حساب الأرصدة المشتقة بعد تطبيق الدفعة.
 */
internal fun SyncMergeEngine.recalculateDerivedBalances(
    sqlite: SupportSQLiteDatabase,
    stockItemIds: Set<Long>,
    batchIds: Set<Long>,
    customerIds: Set<Long>,
    supplierIds: Set<Long>,
) {
    // 1. stock_items.stockQuantity = مجموع qtyDelta للحركات
    for (itemId in stockItemIds) {
        sqlite.execSQL(
            """
            UPDATE stock_items
            SET stockQuantity = COALESCE((SELECT SUM(qtyDelta) FROM stock_movements WHERE itemId = ?), 0)
            WHERE id = ?
            """.trimIndent(),
            arrayOf(itemId, itemId),
        )
    }

    // 2. stock_batches.qtyRemaining = مجموع qtyDelta للحركات المرتبطة بهذه الدفعة
    for (batchId in batchIds) {
        sqlite.execSQL(
            """
            UPDATE stock_batches
            SET qtyRemaining = COALESCE((SELECT SUM(qtyDelta) FROM stock_movements WHERE batchId = ?), 0)
            WHERE id = ?
            """.trimIndent(),
            arrayOf(batchId, batchId),
        )
    }

    // 3. أرصدة العملاء: creditBalance, points, totalOrders
    for (cId in customerIds) {
        sqlite.execSQL(
            """
            UPDATE customers
            SET creditBalance = ?,
            totalOrders = COALESCE((SELECT COUNT(*) FROM orders WHERE customerId = ? AND status != 'CANCELLED' AND deletedAt IS NULL), 0),
            points = ?
            WHERE id = ?
            """.trimIndent(),
            arrayOf<Any>(customerCreditBalance(sqlite, cId), cId, derivedCustomerPoints(sqlite, cId), cId),
        )
    }

    // 4. أرصدة الموردين: balance
    for (sId in supplierIds) {
        sqlite.execSQL("UPDATE suppliers SET balance = ? WHERE id = ?", arrayOf<Any>(derivedSupplierBalance(sqlite, sId), sId))
    }
}

/** رصيد المورد من دفاتره: الفواتير − السداد − المرتجعات غير النقدية. */
internal fun derivedSupplierBalance(
    sqlite: SupportSQLiteDatabase,
    supplierId: Long,
): Long =
    sqlite
        .query(
            """
            SELECT
                COALESCE((SELECT SUM(totalAmount - paidAmount) FROM purchase_invoices WHERE supplierId = ? AND paymentStatus != 'CANCELLED' AND deletedAt IS NULL), 0)
                - COALESCE((SELECT SUM(amount) FROM cash_transactions WHERE category = 'SUPPLIER_PAYMENT' AND type = 'OUT' AND refId = ?), 0)
                - COALESCE((SELECT SUM(totalAmount) FROM purchase_return_transactions WHERE supplierId = ? AND deletedAt IS NULL AND refundMethod COLLATE NOCASE NOT IN ('نقدي', 'CASH')), 0)
            """.trimIndent(),
            arrayOf<Any>(supplierId, supplierId, supplierId),
        ).use { if (it.moveToFirst()) it.getLong(0) else 0L }

/** نقاط العميل من فواتيره ناقص ما خصمته المرتجعات. */
internal fun derivedCustomerPoints(
    sqlite: SupportSQLiteDatabase,
    customerId: Long,
): Long {
    val fromOrders =
        sqlite
            .query(
                "SELECT COALESCE(SUM(pointsEarned - pointsRedeemed), 0) FROM orders " +
                    "WHERE customerId = ? AND status != 'CANCELLED' AND deletedAt IS NULL",
                arrayOf<Any>(customerId),
            ).use { if (it.moveToFirst()) it.getLong(0) else 0L }
    return (fromOrders - returnedPoints(sqlite, customerId)).coerceAtLeast(0L)
}

/**
 * رصيد العميل من دفاتره، بنفس معادلة `reconcileCustomerBalances`:
 * الآجل − الدين الملغي بالمرتجعات − السداد − المرتجعات المضافة لحسابه.
 */
private fun customerCreditBalance(
    sqlite: SupportSQLiteDatabase,
    customerId: Long,
): Long {
    fun sum(query: String): Long = sqlite.query(query, arrayOf<Any>(customerId)).use { if (it.moveToFirst()) it.getLong(0) else 0L }

    val creditSales =
        sum("SELECT COALESCE(SUM(creditAmount), 0) FROM orders WHERE customerId = ? AND status != 'CANCELLED' AND deletedAt IS NULL")
    val payments = sum("SELECT COALESCE(SUM(amount), 0) FROM customer_payments WHERE customerId = ? AND deletedAt IS NULL")
    val methods = ReturnSettlement.CUSTOMER_CREDIT_METHODS.joinToString { "'$it'" }
    val creditRefunds =
        sum(
            "SELECT COALESCE(SUM(rt.settledAmount), 0) FROM return_transactions rt JOIN orders o ON o.id = rt.orderId " +
                "WHERE o.customerId = ? AND rt.deletedAt IS NULL AND rt.refundMethod COLLATE NOCASE IN ($methods)",
        )
    var reversed = 0L
    sqlite
        .query(
            "SELECT o.creditAmount, o.totalAmount - MAX(o.roundingAdjustment, 0), SUM(rt.totalRefundAmount) " +
                "FROM orders o JOIN return_transactions rt ON rt.orderId = o.id " +
                "WHERE o.customerId = ? AND o.creditAmount > 0 AND o.status != 'CANCELLED' " +
                "AND o.deletedAt IS NULL AND rt.deletedAt IS NULL GROUP BY o.id",
            arrayOf<Any>(customerId),
        ).use {
            while (it.moveToNext()) {
                reversed +=
                    ReturnSettlement.creditReversal(
                        creditAmount = it.getLong(0),
                        totalAmount = it.getLong(1),
                        previouslyRefunded = 0L,
                        refundNow = it.getLong(2),
                    )
            }
        }
    return creditSales - reversed - payments - creditRefunds
}

// ترتيب أعمدة استعلام [returnedPoints]
private const val COL_TOTAL = 0
private const val COL_ROUNDING = 1
private const val COL_DELIVERY = 2
private const val COL_TAX = 3
private const val COL_POINTS = 4
private const val COL_REFUNDED = 5

/** النقاط التي خصمتها المرتجعات، حتى لا تعود للعميل بعد المزامنة. */
private fun returnedPoints(
    sqlite: SupportSQLiteDatabase,
    customerId: Long,
): Long {
    var reversed = 0L
    sqlite
        .query(
            "SELECT o.totalAmount, o.roundingAdjustment, o.deliveryFee, o.taxAmount, o.pointsEarned, SUM(rt.totalRefundAmount) " +
                "FROM orders o JOIN return_transactions rt ON rt.orderId = o.id " +
                "WHERE o.customerId = ? AND o.pointsEarned > 0 AND o.status != 'CANCELLED' " +
                "AND o.deletedAt IS NULL AND rt.deletedAt IS NULL GROUP BY o.id",
            arrayOf<Any>(customerId),
        ).use {
            while (it.moveToNext()) {
                val order =
                    OrderPointsSnapshot(
                        it.getLong(COL_TOTAL),
                        it.getLong(COL_ROUNDING),
                        it.getLong(COL_DELIVERY),
                        it.getLong(COL_TAX),
                        it.getLong(COL_POINTS),
                    )
                reversed += RefundCalculator.reversedPoints(order, it.getLong(COL_REFUNDED))
            }
        }
    return reversed
}
