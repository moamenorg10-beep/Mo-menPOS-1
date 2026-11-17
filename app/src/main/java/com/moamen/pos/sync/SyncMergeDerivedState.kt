package com.moamen.pos.sync

import androidx.sqlite.db.SupportSQLiteDatabase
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
            "SELECT id, tableName, rowUuid, payload, missingParentUuid FROM sync_pending ORDER BY id ASC",
        )

    data class PendingRow(
        val id: Long,
        val table: String,
        val rowUuid: String,
        val payloadStr: String,
        val missingUuid: String,
    )
    val pendingRows = mutableListOf<PendingRow>()
    pendingCursor.use {
        while (it.moveToNext()) {
            pendingRows.add(PendingRow(it.getLong(0), it.getString(1), it.getString(2), it.getString(3), it.getString(4)))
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
            SET creditBalance = (
                COALESCE((SELECT SUM(creditAmount) FROM orders WHERE customerId = ? AND status != 'CANCELLED' AND deletedAt IS NULL), 0)
                - COALESCE((SELECT SUM(amount) FROM customer_payments WHERE customerId = ? AND deletedAt IS NULL), 0)
            ),
            totalOrders = COALESCE((SELECT COUNT(*) FROM orders WHERE customerId = ? AND status != 'CANCELLED' AND deletedAt IS NULL), 0),
            points = COALESCE((SELECT SUM(pointsEarned - pointsRedeemed) FROM orders WHERE customerId = ? AND status != 'CANCELLED' AND deletedAt IS NULL), 0)
            WHERE id = ?
            """.trimIndent(),
            arrayOf(cId, cId, cId, cId, cId),
        )
    }

    // 4. أرصدة الموردين: balance
    for (sId in supplierIds) {
        sqlite.execSQL(
            """
            UPDATE suppliers
            SET balance = (
                COALESCE((SELECT SUM(totalAmount - paidAmount) FROM purchase_invoices WHERE supplierId = ? AND paymentStatus != 'CANCELLED' AND deletedAt IS NULL), 0)
                - COALESCE((SELECT SUM(amount) FROM cash_transactions WHERE category = 'SUPPLIER_PAYMENT' AND type = 'OUT' AND refId = ?), 0)
                - COALESCE((SELECT SUM(totalAmount) FROM purchase_return_transactions WHERE supplierId = ? AND deletedAt IS NULL AND refundMethod COLLATE NOCASE NOT IN ('نقدي', 'CASH')), 0)
            )
            WHERE id = ?
            """.trimIndent(),
            arrayOf(sId, sId, sId, sId),
        )
    }
}
