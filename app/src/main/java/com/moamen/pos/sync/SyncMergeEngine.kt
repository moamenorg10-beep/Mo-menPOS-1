package com.moamen.pos.sync

import android.content.ContentValues
import androidx.sqlite.db.SupportSQLiteDatabase
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.SyncPolicy
import com.moamen.pos.data.model.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * نتيجة تطبيق دفعة واردة.
 */
sealed class ApplyBatchResult {
    data class Success(
        val appliedCount: Int,
        val pendingCount: Int,
    ) : ApplyBatchResult()

    data class AlreadyApplied(
        val batchNo: Long,
    ) : ApplyBatchResult()

    data class BatchGap(
        val expectedBatchNo: Long,
        val receivedBatchNo: Long,
    ) : ApplyBatchResult()

    data class Error(
        val message: String,
        val cause: Throwable? = null,
    ) : ApplyBatchResult()
}

/**
 * محرك الدمج والمزامنة (المرحلة 4 من خطة المزامنة).
 *
 * مسؤول عن:
 * 1. تجميع دفعات الإرسال في sync_outbox وتفريغ sync_queue دون فقدان أي حركات.
 * 2. تطبيق الدفعات الواردة بقواعد التعارض المعتمدة (HLC، OWNER_WINS، STATUS_ONLY_CHANGES، IMMUTABLE).
 * 3. إدارة sync_pending للأبناء الذين وصلوا قبل آبائهم.
 * 4. إعادة حساب الأرصدة المشتقة (المخزون، الدفعات، العملاء، الموردين).
 * 5. حماية التقارب وتكافؤ التطبيق (Idempotency).
 */
class SyncMergeEngine(
    private val db: AppDatabase,
) {
    /**
     * ترتيب التبعية للأمان عند تطبيق الصفوف (الآباء قبل الأبناء).
     */
    private val TABLE_DEPENDENCY_ORDER: List<String> =
        listOf(
            // المستوى 0: جداول مرجعية بلا مفاتيح أجنبية لغيرها
            "categories",
            "suppliers",
            "stock_items",
            "users",
            "shifts",
            "product_attributes",
            // المستوى 1: تتبع المستوى 0
            "product_attribute_values",
            "products",
            "stock_batches",
            // المستوى 2: تتبع المنتجات والسمات
            "product_variants",
            "product_addons",
            "recipes",
            "unit_conversions",
            "customers",
            // المستوى 3: تتبع المتغيرات والعملاء
            "variant_attribute_values",
            "variant_recipes",
            "customer_phones",
            "customer_addresses",
            // المستوى 4: مستندات رئيسية
            "purchase_invoices",
            "orders",
            // المستوى 5: بنود المستندات وحركات الإرجاع
            "purchase_items",
            "order_items",
            "return_transactions",
            "purchase_return_transactions",
            "expenses",
            "customer_payments",
            // المستوى 6: بنود الإرجاع ومكونات الطلب
            "order_item_ingredients",
            "return_items",
            "purchase_return_items",
            // المستوى 7: حركات المخزون والصندوق (تتبع كل ما سبق)
            "stock_movements",
            "cash_transactions",
        )

    /**
     * تجميع ما في sync_queue في دفعة جديدة وحفظها في sync_outbox (المرحلة 4).
     */
    fun packageOutboxBatch(
        sqlite: SupportSQLiteDatabase,
        deviceId: String,
        overrideStoreId: String? = null,
    ): SyncOutbox? {
        val storeId = overrideStoreId?.takeIf { it.isNotEmpty() } ?: getStoreId(sqlite)
        if (storeId.isEmpty()) return null

        val queueCursor =
            sqlite.query(
                "SELECT id, tableName, rowUuid, operation FROM sync_queue ORDER BY id ASC LIMIT 500",
            )

        data class QueueEntry(
            val id: Long,
            val tableName: String,
            val rowUuid: String,
            val operation: String,
        )
        val entries = mutableListOf<QueueEntry>()
        var maxQueueId = 0L

        queueCursor.use {
            while (it.moveToNext()) {
                val id = it.getLong(0)
                val table = it.getString(1)
                val uuid = it.getString(2)
                val op = it.getString(3)
                entries.add(QueueEntry(id, table, uuid, op))
                if (id > maxQueueId) maxQueueId = id
            }
        }

        if (entries.isEmpty()) return null

        // دمج التغييرات لكل (tableName, rowUuid) لأخذ أحدث عملية
        val deduplicated = LinkedHashMap<Pair<String, String>, QueueEntry>()
        for (entry in entries) {
            deduplicated[Pair(entry.tableName, entry.rowUuid)] = entry
        }

        val itemsArray = JSONArray()
        for (entry in deduplicated.values) {
            val itemObj = JSONObject()
            itemObj.put("tableName", entry.tableName)
            itemObj.put("rowUuid", entry.rowUuid)
            itemObj.put("operation", entry.operation)

            if (entry.operation == "DELETE") {
                itemObj.put("deleted", true)
            } else {
                val rowJson = SyncPayloadConverter.rowToJson(sqlite, entry.tableName, entry.rowUuid)
                if (rowJson != null) {
                    itemObj.put("payload", rowJson)
                } else {
                    // الصف حُذف فعلياً من القاعدة بعد تسجيله
                    itemObj.put("deleted", true)
                }
            }
            itemsArray.put(itemObj)
        }

        val nextBatchNo = getNextBatchNo(sqlite)
        val fileName = SyncCoordinator.batchFileName(deviceId, nextBatchNo)

        val batchJson =
            JSONObject().apply {
                put("storeId", storeId)
                put("deviceId", deviceId)
                put("batchNo", nextBatchNo)
                put("createdAt", System.currentTimeMillis())
                put("rowCount", itemsArray.length())
                put("items", itemsArray)
            }

        val rawBytes = batchJson.toString().toByteArray(StandardCharsets.UTF_8)
        val compressedBytes = compressGzip(rawBytes)
        val sha256Hex = computeSha256(compressedBytes)

        val outbox =
            SyncOutbox(
                batchNo = nextBatchNo,
                fileName = fileName,
                payload = compressedBytes,
                sha256 = sha256Hex,
                rowCount = itemsArray.length(),
                status = "PENDING",
                createdAt = System.currentTimeMillis(),
            )

        // حفظ الدفعة في sync_outbox وحذف ما تم تجميعه من sync_queue في معاملة واحدة
        sqlite.beginTransaction()
        try {
            val outboxValues =
                ContentValues().apply {
                    put("batchNo", outbox.batchNo)
                    put("fileName", outbox.fileName)
                    put("payload", outbox.payload)
                    put("sha256", outbox.sha256)
                    put("rowCount", outbox.rowCount)
                    put("status", outbox.status)
                    put("createdAt", outbox.createdAt)
                }
            sqlite.insert("sync_outbox", 0, outboxValues)
            sqlite.execSQL("UPDATE device_info SET lastBatchNo = ? WHERE id = 1", arrayOf(nextBatchNo))
            sqlite.execSQL("DELETE FROM sync_queue WHERE id <= ?", arrayOf(maxQueueId))
            sqlite.setTransactionSuccessful()
        } finally {
            sqlite.endTransaction()
        }

        return outbox
    }

    /**
     * تطبيق دفعة واردة على قاعدة البيانات المحلية بقواعد الدمج المعتمدة.
     */
    fun applyIncomingBatch(
        sqlite: SupportSQLiteDatabase,
        batchJson: JSONObject,
        overrideLocalDeviceId: String? = null,
        overrideStoreId: String? = null,
    ): ApplyBatchResult {
        val incomingStoreId = batchJson.optString("storeId", "")
        val localStoreId = overrideStoreId?.takeIf { it.isNotEmpty() } ?: getStoreId(sqlite)
        if (incomingStoreId.isNotEmpty() && localStoreId.isNotEmpty() && incomingStoreId != localStoreId) {
            return ApplyBatchResult.Error("Store ID mismatch: incoming=$incomingStoreId, local=$localStoreId")
        }

        val incomingDeviceId = batchJson.optString("deviceId", "")
        val localDeviceId = overrideLocalDeviceId?.takeIf { it.isNotEmpty() } ?: getLocalDeviceId(sqlite)
        if (incomingDeviceId == localDeviceId && localDeviceId.isNotEmpty()) {
            // دفعة هذا الجهاز نفسه، يتم تجاهلها
            return ApplyBatchResult.Success(0, 0)
        }

        val batchNo = batchJson.optLong("batchNo", 0L)
        val lastApplied = getLastBatchApplied(sqlite, incomingDeviceId)

        if (batchNo <= lastApplied && lastApplied > 0) {
            return ApplyBatchResult.AlreadyApplied(batchNo)
        }
        if (lastApplied > 0 && batchNo > lastApplied + 1) {
            return ApplyBatchResult.BatchGap(expectedBatchNo = lastApplied + 1, receivedBatchNo = batchNo)
        }

        val itemsArray = batchJson.optJSONArray("items") ?: JSONArray()
        var appliedCount = 0
        var maxIncomingHlc = 0L

        val affectedStockItemIds = mutableSetOf<Long>()
        val affectedBatchIds = mutableSetOf<Long>()
        val affectedCustomerIds = mutableSetOf<Long>()
        val affectedSupplierIds = mutableSetOf<Long>()

        // تصنيف العناصر حسب ترتيب التبعية
        val itemsList = mutableListOf<JSONObject>()
        for (i in 0 until itemsArray.length()) {
            itemsList.add(itemsArray.getJSONObject(i))
        }

        val sortedItems =
            itemsList.sortedBy { item ->
                val table = item.optString("tableName", "")
                val index = TABLE_DEPENDENCY_ORDER.indexOf(table)
                if (index >= 0) index else 999
            }

        // إيقاف التقاط المشغّلات المحلية أثناء تطبيق الدفعة
        setApplyingRemote(sqlite, 1)

        try {
            sqlite.beginTransaction()
            try {
                for (item in sortedItems) {
                    val tableName = item.optString("tableName", "")
                    val rowUuid = item.optString("rowUuid", "")
                    val isDeleted = item.optBoolean("deleted", false)

                    if (isDeleted) {
                        applyDelete(sqlite, tableName, rowUuid)
                        appliedCount++
                        continue
                    }

                    val payload = item.optJSONObject("payload") ?: continue
                    val incomingHlc = payload.optLong("hlc", 0L)
                    if (incomingHlc > maxIncomingHlc) {
                        maxIncomingHlc = incomingHlc
                    }

                    val deserialized = SyncPayloadConverter.jsonToRowValues(sqlite, tableName, payload)
                    when (deserialized) {
                        is DeserializedRowResult.MissingParent -> {
                            // وضع الصف في sync_pending
                            insertSyncPending(sqlite, tableName, rowUuid, payload.toString(), deserialized.parentUuid)
                        }

                        is DeserializedRowResult.Success -> {
                            val applied =
                                applyRowByConflictPolicy(
                                    sqlite = sqlite,
                                    tableName = tableName,
                                    rowUuid = rowUuid,
                                    values = deserialized.values,
                                    incomingHlc = deserialized.hlc,
                                    incomingDeviceId = incomingDeviceId,
                                    localDeviceId = localDeviceId,
                                    affectedStockItems = affectedStockItemIds,
                                    affectedBatches = affectedBatchIds,
                                    affectedCustomers = affectedCustomerIds,
                                    affectedSuppliers = affectedSupplierIds,
                                )
                            if (applied) appliedCount++
                        }

                        is DeserializedRowResult.Error -> {
                            // خطأ في فك ترميز الصف
                        }
                    }
                }

                // محاولة فك تعلق صفوف sync_pending
                val resolvedPending =
                    retrySyncPending(
                        sqlite = sqlite,
                        incomingDeviceId = incomingDeviceId,
                        localDeviceId = localDeviceId,
                        affectedStockItems = affectedStockItemIds,
                        affectedBatches = affectedBatchIds,
                        affectedCustomers = affectedCustomerIds,
                        affectedSuppliers = affectedSupplierIds,
                    )
                appliedCount += resolvedPending

                // إعادة حساب الأرصدة المشتقة
                recalculateDerivedBalances(
                    sqlite = sqlite,
                    stockItemIds = affectedStockItemIds,
                    batchIds = affectedBatchIds,
                    customerIds = affectedCustomerIds,
                    supplierIds = affectedSupplierIds,
                )

                // تحديث مؤشر الجهاز المرسل
                updateSyncPeer(sqlite, incomingDeviceId, batchNo)

                // دفع ختم HLC المحلي إن كان الختم الوارد أكبر
                if (maxIncomingHlc > 0) {
                    sqlite.execSQL(
                        "UPDATE device_info SET hlcLast = MAX(COALESCE(hlcLast, 0), ?) WHERE id = 1",
                        arrayOf(maxIncomingHlc),
                    )
                }

                sqlite.setTransactionSuccessful()
            } finally {
                sqlite.endTransaction()
            }
        } finally {
            setApplyingRemote(sqlite, 0)
        }

        val remainingPending = getPendingCount(sqlite)
        return ApplyBatchResult.Success(appliedCount = appliedCount, pendingCount = remainingPending)
    }

    /**
     * تطبيق صف فردي وفق سياسة حل التعارض.
     */
    private fun applyRowByConflictPolicy(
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
                    trackAffectedEntity(tableName, insertedId, values, affectedStockItems, affectedCustomers, affectedSuppliers)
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
                        trackAffectedEntity(tableName, existingRowId, values, affectedStockItems, affectedCustomers, affectedSuppliers)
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
                    trackAffectedEntity(tableName, insertedId, values, affectedStockItems, affectedCustomers, affectedSuppliers)
                    return insertedId > 0
                } else {
                    val existingRowId = checkNotNull(existingId) { "sync_existing_row_missing" }
                    // تحديث الحالة والإلغاء فقط، والإلغاء نهائي
                    val isAlreadyCancelled = isRowCancelled(sqlite, tableName, existingRowId)
                    if (!isAlreadyCancelled) {
                        val statusValues =
                            ContentValues().apply {
                                if (values.containsKey("status")) put("status", values.getAsString("status"))
                                if (values.containsKey("cancelledAt")) put("cancelledAt", values.getAsLong("cancelledAt"))
                                if (values.containsKey("cancelledBy")) put("cancelledBy", values.getAsLong("cancelledBy"))
                                if (values.containsKey("cancelReason")) put("cancelReason", values.getAsString("cancelReason"))
                                if (values.containsKey("updatedAt")) put("updatedAt", values.getAsLong("updatedAt"))
                                if (values.containsKey("deletedAt")) put("deletedAt", values.getAsLong("deletedAt"))
                            }
                        sqlite.update(tableName, 0, statusValues, "id = ?", arrayOf(existingRowId))
                        trackAffectedEntity(tableName, existingRowId, values, affectedStockItems, affectedCustomers, affectedSuppliers)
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

                // فحص المفتاح الطبيعي لتفادي حركات العكس المكررة عند إلغاء الفاتورة من جهازين معاً
                if (tableName == "stock_movements") {
                    val type = values.getAsString("type")
                    val refUuid = values.getAsString("refUuid")
                    val itemId = values.getAsLong("itemId")
                    if (type != null && refUuid != null && itemId != null && type.contains("RETURN")) {
                        val duplicateCursor =
                            sqlite.query(
                                "SELECT id FROM stock_movements WHERE type = ? AND refUuid = ? AND itemId = ? LIMIT 1",
                                arrayOf<Any>(type, refUuid, itemId),
                            )
                        val isDuplicate = duplicateCursor.use { it.moveToFirst() }
                        if (isDuplicate) return false
                    }
                }

                resolveUniqueConstraintsBeforeInsert(sqlite, tableName, values, incomingDeviceId)
                val insertedId = sqlite.insert(tableName, 0, values)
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
    private fun applyShiftOwnerWins(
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
     * إجراء المدير: إغلاق وردية جهاز ضائع/غائب (REMOTE_OPEN فقط).
     */
    fun closeRemoteShiftByManager(
        sqlite: SupportSQLiteDatabase,
        shiftUuid: String,
        closingNotes: String = "أُغلقت بواسطة المدير",
    ): Boolean {
        val cursor =
            sqlite.query(
                "SELECT id, status FROM shifts WHERE uuid = ? LIMIT 1",
                arrayOf(shiftUuid),
            )
        val shiftId =
            cursor.use {
                if (!it.moveToFirst()) return false
                val status = it.getString(1)
                if (status != ShiftStatus.REMOTE_OPEN) return false
                it.getLong(0)
            }

        val values =
            ContentValues().apply {
                put("status", ShiftStatus.CLOSED)
                put("endTime", System.currentTimeMillis())
                put("closingNotes", closingNotes)
                put("updatedAt", System.currentTimeMillis())
            }
        return sqlite.update("shifts", 0, values, "id = ?", arrayOf(shiftId)) > 0
    }

    /**
     * حل تعارض القيود الفريدة قبل الإدراج (تجنب فشل المعاملة بالكامل).
     */
    private fun resolveUniqueConstraintsBeforeInsert(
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

    private fun isExists(
        sqlite: SupportSQLiteDatabase,
        table: String,
        column: String,
        value: String,
    ): Boolean {
        val cursor = sqlite.query("SELECT 1 FROM $table WHERE $column = ? LIMIT 1", arrayOf(value))
        return cursor.use { it.moveToFirst() }
    }

    private fun isRowCancelled(
        sqlite: SupportSQLiteDatabase,
        table: String,
        id: Long,
    ): Boolean {
        val cursor = sqlite.query("SELECT status, cancelledAt FROM $table WHERE id = ? LIMIT 1", arrayOf(id))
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

    private fun applyDelete(
        sqlite: SupportSQLiteDatabase,
        tableName: String,
        rowUuid: String,
    ) {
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

    private fun retrySyncPending(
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
    private fun recalculateDerivedBalances(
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

    private fun trackAffectedEntity(
        tableName: String,
        id: Long,
        values: ContentValues,
        stockItems: MutableSet<Long>,
        customers: MutableSet<Long>,
        suppliers: MutableSet<Long>,
    ) {
        when (tableName) {
            "stock_items" -> stockItems.add(id)
            "customers" -> customers.add(id)
            "suppliers" -> suppliers.add(id)
            "orders" -> values.getAsLong("customerId")?.let { customers.add(it) }
            "customer_payments" -> values.getAsLong("customerId")?.let { customers.add(it) }
            "purchase_invoices" -> values.getAsLong("supplierId")?.let { suppliers.add(it) }
            "purchase_return_transactions" -> values.getAsLong("supplierId")?.let { suppliers.add(it) }
        }
    }

    private fun insertSyncPending(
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

    private fun getPendingCount(sqlite: SupportSQLiteDatabase): Int {
        val cursor = sqlite.query("SELECT COUNT(*) FROM sync_pending")
        return cursor.use { if (it.moveToFirst()) it.getInt(0) else 0 }
    }

    /**
     * يضبط مؤشر جهاز آخر بعد تطبيق لقطة (المرحلة 7): الدفعات حتى هذا الرقم مضمّنة في اللقطة.
     * لا يتراجع المؤشر عن قيمة أحدث.
     */
    fun setPeerIndicator(
        sqlite: SupportSQLiteDatabase,
        deviceId: String,
        batchNo: Long,
    ) {
        if (getLastBatchApplied(sqlite, deviceId) > batchNo) return
        updateSyncPeer(sqlite, deviceId, batchNo)
    }

    private fun updateSyncPeer(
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

    private fun getLastBatchApplied(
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

    private fun getNextBatchNo(sqlite: SupportSQLiteDatabase): Long {
        val cursor = sqlite.query("SELECT COALESCE(lastBatchNo, 0) + 1 FROM device_info WHERE id = 1 LIMIT 1")
        return cursor.use { if (it.moveToFirst()) it.getLong(0) else 1L }
    }

    private fun getStoreId(sqlite: SupportSQLiteDatabase): String {
        val cursor = sqlite.query("SELECT storeId FROM device_info WHERE id = 1 LIMIT 1")
        return cursor.use { if (it.moveToFirst()) it.getString(0) ?: "" else "" }
    }

    private fun getLocalDeviceId(sqlite: SupportSQLiteDatabase): String {
        val cursor = sqlite.query("SELECT deviceId FROM device_info WHERE id = 1 LIMIT 1")
        return cursor.use { if (it.moveToFirst()) it.getString(0) ?: "" else "" }
    }

    private fun setApplyingRemote(
        sqlite: SupportSQLiteDatabase,
        flag: Int,
    ) {
        sqlite.execSQL("UPDATE device_info SET applyingRemote = ? WHERE id = 1", arrayOf(flag))
    }

    private fun hasColumn(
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

    private fun compressGzip(data: ByteArray): ByteArray {
        val byteStream = ByteArrayOutputStream()
        GZIPOutputStream(byteStream).use { it.write(data) }
        return byteStream.toByteArray()
    }

    fun decompressGzip(compressed: ByteArray): ByteArray = GZIPInputStream(compressed.inputStream()).use { it.readBytes() }

    private fun computeSha256(data: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(data)
        return hash.joinToString("") { "%02x".format(it) }
    }
}
