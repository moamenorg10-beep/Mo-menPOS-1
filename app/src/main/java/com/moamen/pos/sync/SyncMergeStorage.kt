@file:Suppress("TooManyFunctions")

package com.moamen.pos.sync

import android.content.ContentValues
import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.zip.GZIPOutputStream

internal fun SyncMergeEngine.trackAffectedEntity(
    sqlite: SupportSQLiteDatabase,
    tableName: String,
    id: Long,
    values: ContentValues,
    affected: AffectedEntities,
) {
    when (tableName) {
        "stock_items" -> affected.stockItems.add(id)
        "suppliers" -> affected.suppliers.add(id)
        "purchase_invoices", "purchase_return_transactions" -> values.getAsLong("supplierId")?.let { affected.suppliers.add(it) }
        else -> affectedCustomerId(sqlite, tableName, id, values)?.let { affected.customers.add(it) }
    }
}

private fun affectedCustomerId(
    sqlite: SupportSQLiteDatabase,
    tableName: String,
    id: Long,
    values: ContentValues,
): Long? =
    when (tableName) {
        "customers" -> id

        "orders", "customer_payments" -> values.getAsLong("customerId")

        // المرتجع لا يحمل العميل: يُعرف من فاتورته، وإلا بقي رصيده بعد الدمج على حاله
        "return_transactions" -> values.getAsLong("orderId")?.let { customerOfOrder(sqlite, it) }

        else -> null
    }

internal fun SyncMergeEngine.insertSyncPending(
    sqlite: SupportSQLiteDatabase,
    tableName: String,
    rowUuid: String,
    payload: String,
    missingParentUuid: String,
) {
    val values =
        ContentValues().apply {
            put("tableName", tableName)
            put("rowUuid", rowUuid)
            put("payload", payload)
            put("missingParentUuid", missingParentUuid)
            put("receivedAt", System.currentTimeMillis())
        }
    sqlite.insert("sync_pending", 0, values)
}

internal fun SyncMergeEngine.getPendingCount(sqlite: SupportSQLiteDatabase): Int {
    val cursor = sqlite.query("SELECT COUNT(*) FROM sync_pending")
    return cursor.use { if (it.moveToFirst()) it.getInt(0) else 0 }
}

internal fun SyncMergeEngine.updateSyncPeer(
    sqlite: SupportSQLiteDatabase,
    deviceId: String,
    batchNo: Long,
) {
    val values =
        ContentValues().apply {
            put("deviceId", deviceId)
            put("lastBatchApplied", batchNo)
            put("lastSeenAt", System.currentTimeMillis())
        }
    val rows = sqlite.update("sync_peers", 0, values, "deviceId = ?", arrayOf(deviceId))
    if (rows == 0) {
        values.put("deviceCode", deviceId.take(4).uppercase())
        sqlite.insert("sync_peers", 0, values)
    }
}

internal fun SyncMergeEngine.getLastBatchApplied(
    sqlite: SupportSQLiteDatabase,
    deviceId: String,
): Long {
    val cursor =
        sqlite.query(
            "SELECT lastBatchApplied FROM sync_peers WHERE deviceId = ? LIMIT 1",
            arrayOf(deviceId),
        )
    return cursor.use { if (it.moveToFirst()) it.getLong(0) else 0L }
}

internal fun SyncMergeEngine.getNextBatchNo(sqlite: SupportSQLiteDatabase): Long {
    val cursor = sqlite.query("SELECT COALESCE(lastBatchNo, 0) + 1 FROM device_info WHERE id = 1 LIMIT 1")
    return cursor.use { if (it.moveToFirst()) it.getLong(0) else 1L }
}

internal fun SyncMergeEngine.getStoreId(sqlite: SupportSQLiteDatabase): String {
    val cursor = sqlite.query("SELECT storeId FROM device_info WHERE id = 1 LIMIT 1")
    return cursor.use { if (it.moveToFirst()) it.getString(0) ?: "" else "" }
}

internal fun SyncMergeEngine.getLocalDeviceId(sqlite: SupportSQLiteDatabase): String {
    val cursor = sqlite.query("SELECT deviceId FROM device_info WHERE id = 1 LIMIT 1")
    return cursor.use { if (it.moveToFirst()) it.getString(0) ?: "" else "" }
}

internal fun SyncMergeEngine.setApplyingRemote(
    sqlite: SupportSQLiteDatabase,
    flag: Int,
) {
    sqlite.execSQL("UPDATE device_info SET applyingRemote = ? WHERE id = 1", arrayOf(flag))
}

internal fun SyncMergeEngine.hasColumn(
    sqlite: SupportSQLiteDatabase,
    table: String,
    column: String,
): Boolean {
    val cursor = sqlite.query("PRAGMA table_info($table)")
    cursor.use {
        while (it.moveToNext()) {
            val colIndex = it.getColumnIndex("name")
            if (colIndex >= 0 && it.getString(colIndex) == column) return true
        }
    }
    return false
}

internal fun SyncMergeEngine.compressGzip(data: ByteArray): ByteArray {
    val byteStream = ByteArrayOutputStream()
    GZIPOutputStream(byteStream).use { it.write(data) }
    return byteStream.toByteArray()
}

internal fun SyncMergeEngine.computeSha256(data: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val hash = digest.digest(data)
    return hash.joinToString("") { "%02x".format(it) }
}

private fun customerOfOrder(
    sqlite: SupportSQLiteDatabase,
    orderId: Long,
): Long? =
    sqlite.query("SELECT customerId FROM orders WHERE id = ?", arrayOf<Any>(orderId)).use {
        if (it.moveToFirst() && !it.isNull(0)) it.getLong(0) else null
    }
