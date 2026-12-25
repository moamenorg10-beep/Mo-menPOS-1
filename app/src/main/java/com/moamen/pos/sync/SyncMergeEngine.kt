package com.moamen.pos.sync

import android.content.ContentValues
import androidx.sqlite.db.SupportSQLiteDatabase
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.SyncPolicy
import com.moamen.pos.data.model.*
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.util.zip.GZIPInputStream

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
    internal val db: AppDatabase,
) {
    /**
     * ترتيب التبعية للأمان عند تطبيق الصفوف (الآباء قبل الأبناء).
     */
    internal val tableDependencyOrder: List<String> =
        listOf(
            // المستوى 0: جداول مرجعية بلا مفاتيح أجنبية لغيرها
            "categories",
            "suppliers",
            "stock_items",
            "users",
            "shifts",
            "product_attributes",
            "tax_rates",
            // جداول خطة Aronium التي يشير إليها غيرها بمفتاح أجنبي (العملاء والبنود) فتسبقه
            "price_lists",
            "customer_groups",
            "promotions",
            "payment_types",
            "loyalty_tiers",
            "table_claims",
            // المستوى 1: تتبع المستوى 0
            "product_attribute_values",
            "products",
            "stock_batches",
            // المستوى 2: تتبع المنتجات والسمات
            "product_variants",
            "product_addons",
            "recipes",
            "unit_conversions",
            "product_barcodes",
            "customers",
            // المستوى 3: تتبع المتغيرات والعملاء
            "variant_attribute_values",
            "variant_recipes",
            "customer_phones",
            "customer_addresses",
            // تتبع المنتجات والتصنيفات والعملاء والعروض وقوائم الأسعار
            "promotion_items",
            "price_list_items",
            "customer_discounts",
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
            "order_payments",
            // المستوى 6: بنود الإرجاع ومكونات الطلب
            "order_item_ingredients",
            "return_items",
            "purchase_return_items",
            "customer_payment_allocations",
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
                val index = tableDependencyOrder.indexOf(table)
                if (index >= 0) index else 999
            }

        // إيقاف التقاط المشغّلات المحلية أثناء تطبيق الدفعة
        setApplyingRemote(sqlite, 1)

        try {
            sqlite.beginTransaction()
            try {
                val openings = captureOpeningBalances(sqlite)
                for (item in sortedItems) {
                    val tableName = item.optString("tableName", "")
                    // اسم الجدول من ملف خارجي: لا يُستعمل في أي استعلام إلا إن كان متزامناً معروفاً
                    if (tableName !in SyncPolicy.tables) continue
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
                restoreOpeningBalances(sqlite, openings, affectedCustomerIds, affectedSupplierIds)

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

    fun decompressGzip(compressed: ByteArray): ByteArray = GZIPInputStream(compressed.inputStream()).use { it.readBytes() }
}
