package com.moamen.pos.sync

import android.content.ContentValues
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteQuery
import com.moamen.pos.data.SyncPolicy
import com.moamen.pos.data.model.CashCategory
import com.moamen.pos.data.model.ShiftStatus

/**
 * تطبيق صف فردي وفق سياسة حل التعارض.
 */
internal fun SyncMergeEngine.applyRowByConflictPolicy(
    sqlite: SupportSQLiteDatabase,
    tableName: String,
    rowUuid: String,
    values: ContentValues,
    incomingHlc: Long,
    incomingDeviceId: String,
    localDeviceId: String,
    affectedStockItems: MutableSet<Long>,
    affectedBatches: MutableSet<Long>,
    affectedCustomers: MutableSet<Long>,
    affectedSuppliers: MutableSet<Long>,
): Boolean {
    val policy = SyncPolicy.tables[tableName] ?: return false
    val conflict = policy.conflict
    val affected = AffectedEntities(affectedStockItems, affectedCustomers, affectedSuppliers)

    val existingCursor =
        sqlite.query(
            "SELECT id, ${if (hasColumn(sqlite, tableName, "hlc")) "hlc" else "0 AS hlc"} FROM $tableName WHERE uuid = ? LIMIT 1",
            arrayOf(rowUuid),
        )

    var existingId: Long? = null
    var localHlc: Long = 0L

    existingCursor.use {
        if (it.moveToFirst()) {
            existingId = it.getLong(0)
            localHlc = it.getLong(1)
        }
    }

    when (conflict) {
        SyncPolicy.Conflict.LAST_WRITE_WINS -> {
            if (existingId == null) {
                resolveUniqueConstraintsBeforeInsert(sqlite, tableName, values, incomingDeviceId)
                val insertedId = sqlite.insert(tableName, 0, values)
                trackAffectedEntity(sqlite, tableName, insertedId, values, affected)
                return insertedId > 0
            } else {
                val existingRowId = checkNotNull(existingId) { "sync_existing_row_missing" }
                // مقارنة HLC ثم deviceId
                val incomingWins =
                    if (incomingHlc != localHlc) {
                        incomingHlc > localHlc
                    } else {
                        incomingDeviceId >= localDeviceId
                    }

                if (incomingWins) {
                    sqlite.update(tableName, 0, values, "id = ?", arrayOf(existingRowId))
                    trackAffectedEntity(sqlite, tableName, existingRowId, values, affected)
                    return true
                }
                return false
            }
        }

        SyncPolicy.Conflict.OWNER_WINS -> {
            // خاص بجدول الورديات (shifts): المالك يفوز
            if (tableName == "shifts") {
                return applyShiftOwnerWins(sqlite, existingId, values, incomingDeviceId, localDeviceId)
            }
            return false
        }

        SyncPolicy.Conflict.STATUS_ONLY_CHANGES -> {
            // الفواتير وأوامر الشراء: الحقول المالية ثابتة، والحالة والإلغاء فقط تتغير
            if (existingId == null) {
                resolveUniqueConstraintsBeforeInsert(sqlite, tableName, values, incomingDeviceId)
                val insertedId = sqlite.insert(tableName, 0, values)
                trackAffectedEntity(sqlite, tableName, insertedId, values, affected)
                return insertedId > 0
            } else {
                val existingRowId = checkNotNull(existingId) { "sync_existing_row_missing" }
                // تحديث الحالة والإلغاء فقط، والإلغاء نهائي
                val isAlreadyCancelled = isRowCancelled(sqlite, tableName, existingRowId)
                if (!isAlreadyCancelled) {
                    val statusValues =
                        ContentValues().apply {
                            if (values.containsKey("status")) put("status", values.getAsString("status"))
                            if (values.containsKey("paymentStatus")) put("paymentStatus", values.getAsString("paymentStatus"))
                            if (values.containsKey("cancelledAt")) put("cancelledAt", values.getAsLong("cancelledAt"))
                            if (values.containsKey("cancelledBy")) put("cancelledBy", values.getAsLong("cancelledBy"))
                            if (values.containsKey("cancelReason")) put("cancelReason", values.getAsString("cancelReason"))
                            if (values.containsKey("updatedAt")) put("updatedAt", values.getAsLong("updatedAt"))
                            if (values.containsKey("deletedAt")) put("deletedAt", values.getAsLong("deletedAt"))
                        }
                    sqlite.update(tableName, 0, statusValues, "id = ?", arrayOf(existingRowId))
                    trackAffectedEntity(sqlite, tableName, existingRowId, values, affected)
                    return true
                }
                return false
            }
        }

        SyncPolicy.Conflict.IMMUTABLE_AFTER_CREATE -> {
            // الحركات المالية وبنود الفواتير: لا تُعدّل بعد الإنشاء
            if (existingId != null) {
                // موجودة بالفعل، لا تُعدَّل
                return false
            }

            // الإلغاء نفسه على جهازين قبل التزامن: حركة العكس تُطبّق مرة واحدة
            if (isDuplicateCancellation(sqlite, tableName, values)) return false

            resolveUniqueConstraintsBeforeInsert(sqlite, tableName, values, incomingDeviceId)
            val insertedId = sqlite.insert(tableName, 0, values)
            if (tableName == "cash_transactions" && values.getAsString("category") == CashCategory.SUPPLIER_PAYMENT) {
                values.getAsLong("refId")?.let { if (it > 0) affectedSuppliers.add(it) }
            }
            if (tableName == "stock_movements") {
                values.getAsLong("itemId")?.let { affectedStockItems.add(it) }
                values.getAsLong("batchId")?.let { if (it > 0) affectedBatches.add(it) }
            } else if (tableName == "stock_batches") {
                values.getAsLong("itemId")?.let { affectedStockItems.add(it) }
                if (insertedId > 0) affectedBatches.add(insertedId)
            }
            return insertedId > 0
        }

        SyncPolicy.Conflict.NONE -> {
            return false
        }
    }
}

/**
 * تطبيق قاعدة OWNER_WINS للورديات:
 * - الوردية المفتوحة القادمة من جهاز آخر تُخزّن بحالة REMOTE_OPEN.
 * - إذا كانت الوردية أُغلقت محلياً (مثلاً بإجراء المدير)، فإن لقطة OPEN قديمة لا تعيد فتحها.
 */
internal fun SyncMergeEngine.applyShiftOwnerWins(
    sqlite: SupportSQLiteDatabase,
    existingId: Long?,
    values: ContentValues,
    incomingDeviceId: String,
    localDeviceId: String,
): Boolean {
    val incomingStatus = values.getAsString("status") ?: ShiftStatus.OPEN

    // إذا كانت قادمة من جهاز آخر وهي مفتوحة -> تتحول إلى REMOTE_OPEN
    val normalizedStatus =
        if (incomingDeviceId != localDeviceId && incomingStatus == ShiftStatus.OPEN) {
            ShiftStatus.REMOTE_OPEN
        } else {
            incomingStatus
        }
    values.put("status", normalizedStatus)

    if (existingId == null) {
        val insertedId = sqlite.insert("shifts", 0, values)
        return insertedId > 0
    } else {
        // فحص هل الوردية مغلقة محلياً بالفعل
        val localStatusCursor = sqlite.query("SELECT status FROM shifts WHERE id = ? LIMIT 1", arrayOf(existingId))
        val currentLocalStatus = localStatusCursor.use { if (it.moveToFirst()) it.getString(0) else "" }

        if (currentLocalStatus == ShiftStatus.CLOSED && (normalizedStatus == ShiftStatus.OPEN || normalizedStatus == ShiftStatus.REMOTE_OPEN)) {
            // لقطة مفتوحة قديمة من المالك لا تعيد فتح وردية أُغلقت
            return false
        }

        // استبدال لقطة الوردية كاملة
        sqlite.update("shifts", 0, values, "id = ?", arrayOf(existingId))
        return true
    }
}

/**
 * حل تعارض القيود الفريدة قبل الإدراج (تجنب فشل المعاملة بالكامل).
 */
internal fun SyncMergeEngine.resolveUniqueConstraintsBeforeInsert(
    sqlite: SupportSQLiteDatabase,
    tableName: String,
    values: ContentValues,
    incomingDeviceId: String,
) {
    if (tableName == "users" && values.containsKey("username")) {
        val username = values.getAsString("username")
        if (isExists(sqlite, "users", "username", username)) {
            values.put("username", "$username~2")
        }
    } else if (tableName == "products" && values.containsKey("barcode")) {
        val barcode = values.getAsString("barcode")
        if (!barcode.isNullOrEmpty() && isExists(sqlite, "products", "barcode", barcode)) {
            values.putNull("barcode")
        }
    } else if (tableName == "stock_items" && values.containsKey("barcode")) {
        val barcode = values.getAsString("barcode")
        if (!barcode.isNullOrEmpty() && isExists(sqlite, "stock_items", "barcode", barcode)) {
            values.putNull("barcode")
        }
    } else if (tableName == "product_barcodes" && values.containsKey("barcode")) {
        // الباركود إلزامي هنا فلا يُمحى كما في المنتج؛ يُعدَّل بلاحقة حتى لا يُسقط الفهرس الفريد الدمج كله (يراه المستخدم ويحذفه)
        var barcode = values.getAsString("barcode")
        while (isExists(sqlite, "product_barcodes", "barcode", barcode)) barcode += "~2"
        values.put("barcode", barcode)
    } else if (tableName == "categories" && values.containsKey("name")) {
        val name = values.getAsString("name")
        if (isExists(sqlite, "categories", "name", name)) {
            values.put("name", "$name~2")
        }
    } else if (tableName == "orders" && values.containsKey("orderNumber")) {
        val num = values.getAsString("orderNumber")
        if (isExists(sqlite, "orders", "orderNumber", num)) {
            val suffix = incomingDeviceId.takeLast(4)
            values.put("orderNumber", "$num-$suffix")
        }
    } else if (tableName == "purchase_invoices" && values.containsKey("invoiceNumber")) {
        val num = values.getAsString("invoiceNumber")
        if (isExists(sqlite, "purchase_invoices", "invoiceNumber", num)) {
            val suffix = incomingDeviceId.takeLast(4)
            values.put("invoiceNumber", "$num-$suffix")
        }
    }
}

internal fun SyncMergeEngine.isExists(
    sqlite: SupportSQLiteDatabase,
    table: String,
    column: String,
    value: String,
): Boolean {
    val cursor = sqlite.query("SELECT 1 FROM $table WHERE $column = ? LIMIT 1", arrayOf(value))
    return cursor.use { it.moveToFirst() }
}

internal fun SyncMergeEngine.isRowCancelled(
    sqlite: SupportSQLiteDatabase,
    table: String,
    id: Long,
): Boolean {
    val statusColumn = if (table == "purchase_invoices") "paymentStatus" else "status"
    val cursor = sqlite.query("SELECT $statusColumn, cancelledAt FROM $table WHERE id = ? LIMIT 1", arrayOf(id))
    return cursor.use {
        if (it.moveToFirst()) {
            val status = it.getString(0)
            val cancelledAt = if (it.isNull(1)) null else it.getLong(1)
            status == "CANCELLED" || cancelledAt != null
        } else {
            false
        }
    }
}

internal fun SyncMergeEngine.applyDelete(
    sqlite: SupportSQLiteDatabase,
    tableName: String,
    rowUuid: String,
) {
    // اسم الجدول قادم من ملف خارجي: لا يُنفَّذ إلا على جدول متزامن معروف
    if (tableName !in SyncPolicy.tables) return
    if (hasColumn(sqlite, tableName, "deletedAt")) {
        val values =
            ContentValues().apply {
                put("deletedAt", System.currentTimeMillis())
                put("updatedAt", System.currentTimeMillis())
            }
        sqlite.update(tableName, 0, values, "uuid = ?", arrayOf(rowUuid))
    } else {
        sqlite.delete(tableName, "uuid = ?", arrayOf(rowUuid))
    }
}

/**
 * هل سجّل جهاز آخر (هذا الجهاز عادةً) حركة العكس نفسها لنفس المستند؟ المقارنة بجهاز مختلف تُبقي
 * الحركات المشروعة المتعددة لنفس الصنف داخل الإلغاء الواحد.
 */
private fun isDuplicateCancellation(
    sqlite: SupportSQLiteDatabase,
    tableName: String,
    values: ContentValues,
): Boolean {
    val refId = values.getAsLong("refId")?.takeIf { it > 0L }
    val deviceId = values.getAsString("deviceId")
    if (refId == null || deviceId == null) return false
    val query =
        when (tableName) {
            "stock_movements" -> stockCancellationQuery(values, refId, deviceId)
            "cash_transactions" -> cashCancellationQuery(values, refId, deviceId)
            else -> null
        }
    return query != null && sqlite.query(query).use { it.moveToFirst() }
}

private fun stockCancellationQuery(
    values: ContentValues,
    refId: Long,
    deviceId: String,
): SupportSQLiteQuery? {
    val type = values.getAsString("type")?.takeIf { it == "CANCEL" || it == "PURCHASE_CANCEL" }
    val itemId = values.getAsLong("itemId")
    return if (type == null || itemId == null) {
        null
    } else {
        SimpleSQLiteQuery(
            "SELECT 1 FROM stock_movements WHERE type = ? AND refId = ? AND itemId = ? AND deviceId != ? LIMIT 1",
            arrayOf<Any>(type, refId, itemId, deviceId),
        )
    }
}

private fun cashCancellationQuery(
    values: ContentValues,
    refId: Long,
    deviceId: String,
): SupportSQLiteQuery? {
    val category =
        values.getAsString("category")?.takeIf { it == CashCategory.SALE_CANCEL || it == CashCategory.PURCHASE_CANCEL }
    return category?.let {
        SimpleSQLiteQuery(
            "SELECT 1 FROM cash_transactions WHERE category = ? AND refId = ? AND deviceId != ? LIMIT 1",
            arrayOf<Any>(it, refId, deviceId),
        )
    }
}
