package com.moamen.pos.sync

import android.content.ContentValues
import android.database.Cursor
import androidx.sqlite.db.SupportSQLiteDatabase
import com.moamen.pos.data.SyncPolicy
import com.moamen.pos.data.model.CashCategory
import org.json.JSONObject

/**
 * نتيجة فك ترميز صف وارد من السجل.
 */
sealed class DeserializedRowResult {
    data class Success(
        val tableName: String,
        val uuid: String,
        val values: ContentValues,
        val hlc: Long = 0L,
    ) : DeserializedRowResult()

    data class MissingParent(
        val tableName: String,
        val rowUuid: String,
        val parentTable: String,
        val parentUuid: String,
    ) : DeserializedRowResult()

    data class Error(
        val tableName: String,
        val rowUuid: String,
        val message: String,
    ) : DeserializedRowResult()
}

/**
 * توصيف المفتاح الأجنبي لتحويله بين الرقم المحلي و UUID.
 */
data class ForeignKeyDef(
    val column: String,
    val targetTable: String,
    val jsonKey: String,
    val nullable: Boolean = false,
)

/**
 * محوّل صف ↔ JSON (المرحلة 3 من خطة المزامنة).
 *
 * مسؤول عن:
 * 1. استبدال المفاتيح الأجنبية الرقمية المحلية بـ UUID الأب عند التصدير.
 * 2. استبدال UUID الأب بالرقم المحلي عند الاستيراد، واكتشاف الأب الناقص (MissingParent) لوضعه في sync_pending.
 * 3. استبعاد الأعمدة المشتقة (SyncPolicy.derivedColumns).
 * 4. تحويل batchId ↔ batchUuid في stock_movements.
 * 5. تحويل refId ↔ refUuid في stock_movements و cash_transactions.
 */
object SyncPayloadConverter {
    /**
     * خريطة المفاتيح الأجنبية لكل جدول متزامن.
     */
    val FOREIGN_KEYS: Map<String, List<ForeignKeyDef>> =
        mapOf(
            "products" to
                listOf(
                    ForeignKeyDef("categoryId", "categories", "categoryUuid", nullable = true),
                    ForeignKeyDef("stockItemId", "stock_items", "stockItemUuid", nullable = true),
                ),
            "product_attribute_values" to
                listOf(
                    ForeignKeyDef("attributeId", "product_attributes", "attributeUuid", nullable = false),
                ),
            "product_variants" to
                listOf(
                    ForeignKeyDef("productId", "products", "productUuid", nullable = false),
                    ForeignKeyDef("stockItemId", "stock_items", "stockItemUuid", nullable = true),
                    ForeignKeyDef("linkedStockItemId", "stock_items", "linkedStockItemUuid", nullable = true),
                ),
            "variant_attribute_values" to
                listOf(
                    ForeignKeyDef("variantId", "product_variants", "variantUuid", nullable = false),
                    ForeignKeyDef("valueId", "product_attribute_values", "valueUuid", nullable = false),
                ),
            "variant_recipes" to
                listOf(
                    ForeignKeyDef("variantId", "product_variants", "variantUuid", nullable = false),
                    ForeignKeyDef("stockItemId", "stock_items", "stockItemUuid", nullable = false),
                ),
            "product_addons" to
                listOf(
                    ForeignKeyDef("linkedStockItemId", "stock_items", "linkedStockItemUuid", nullable = true),
                ),
            "recipes" to
                listOf(
                    ForeignKeyDef("productId", "products", "productUuid", nullable = false),
                    ForeignKeyDef("stockItemId", "stock_items", "stockItemUuid", nullable = false),
                ),
            "unit_conversions" to
                listOf(
                    ForeignKeyDef("stockItemId", "stock_items", "stockItemUuid", nullable = false),
                ),
            "customer_phones" to
                listOf(
                    ForeignKeyDef("customerId", "customers", "customerUuid", nullable = false),
                ),
            "customer_addresses" to
                listOf(
                    ForeignKeyDef("customerId", "customers", "customerUuid", nullable = false),
                ),
            "stock_batches" to
                listOf(
                    ForeignKeyDef("itemId", "stock_items", "stockItemUuid", nullable = false),
                ),
            "stock_movements" to
                listOf(
                    ForeignKeyDef("itemId", "stock_items", "stockItemUuid", nullable = false),
                    ForeignKeyDef("userId", "users", "userUuid", nullable = true),
                ),
            "orders" to
                listOf(
                    ForeignKeyDef("customerId", "customers", "customerUuid", nullable = true),
                    ForeignKeyDef("shiftId", "shifts", "shiftUuid", nullable = false),
                    ForeignKeyDef("userId", "users", "userUuid", nullable = false),
                    ForeignKeyDef("cancelledBy", "users", "cancelledByUuid", nullable = true),
                ),
            "order_items" to
                listOf(
                    ForeignKeyDef("orderId", "orders", "orderUuid", nullable = false),
                    ForeignKeyDef("productId", "products", "productUuid", nullable = false),
                    ForeignKeyDef("variantId", "product_variants", "variantUuid", nullable = true),
                ),
            "order_item_ingredients" to
                listOf(
                    ForeignKeyDef("orderItemId", "order_items", "orderItemUuid", nullable = false),
                    ForeignKeyDef("stockItemId", "stock_items", "stockItemUuid", nullable = false),
                ),
            "purchase_invoices" to
                listOf(
                    ForeignKeyDef("supplierId", "suppliers", "supplierUuid", nullable = false),
                    ForeignKeyDef("cancelledBy", "users", "cancelledByUuid", nullable = true),
                ),
            "purchase_items" to
                listOf(
                    ForeignKeyDef("purchaseInvoiceId", "purchase_invoices", "purchaseInvoiceUuid", nullable = false),
                    ForeignKeyDef("stockItemId", "stock_items", "stockItemUuid", nullable = false),
                ),
            "return_transactions" to
                listOf(
                    ForeignKeyDef("orderId", "orders", "orderUuid", nullable = false),
                    ForeignKeyDef("shiftId", "shifts", "shiftUuid", nullable = false),
                    ForeignKeyDef("userId", "users", "userUuid", nullable = false),
                ),
            "return_items" to
                listOf(
                    ForeignKeyDef("returnTransactionId", "return_transactions", "returnTransactionUuid", nullable = false),
                    ForeignKeyDef("productId", "products", "productUuid", nullable = false),
                    ForeignKeyDef("orderItemId", "order_items", "orderItemUuid", nullable = true),
                    ForeignKeyDef("variantId", "product_variants", "variantUuid", nullable = true),
                ),
            "purchase_return_transactions" to
                listOf(
                    ForeignKeyDef("purchaseInvoiceId", "purchase_invoices", "purchaseInvoiceUuid", nullable = false),
                    ForeignKeyDef("supplierId", "suppliers", "supplierUuid", nullable = false),
                    ForeignKeyDef("shiftId", "shifts", "shiftUuid", nullable = true),
                    ForeignKeyDef("userId", "users", "userUuid", nullable = false),
                ),
            "purchase_return_items" to
                listOf(
                    ForeignKeyDef("purchaseReturnId", "purchase_return_transactions", "purchaseReturnUuid", nullable = false),
                    ForeignKeyDef("purchaseItemId", "purchase_items", "purchaseItemUuid", nullable = true),
                    ForeignKeyDef("stockItemId", "stock_items", "stockItemUuid", nullable = false),
                ),
            "expenses" to
                listOf(
                    ForeignKeyDef("shiftId", "shifts", "shiftUuid", nullable = true),
                    ForeignKeyDef("userId", "users", "userUuid", nullable = false),
                    ForeignKeyDef("supplierId", "suppliers", "supplierUuid", nullable = true),
                ),
            "cash_transactions" to
                listOf(
                    ForeignKeyDef("shiftId", "shifts", "shiftUuid", nullable = true),
                    ForeignKeyDef("userId", "users", "userUuid", nullable = true),
                ),
            "customer_payments" to
                listOf(
                    ForeignKeyDef("customerId", "customers", "customerUuid", nullable = false),
                    ForeignKeyDef("shiftId", "shifts", "shiftUuid", nullable = true),
                ),
        )

    /**
     * تحويل صف من قاعدة البيانات إلى كائن JSON جاهز للإرسال.
     */
    fun rowToJson(
        db: SupportSQLiteDatabase,
        tableName: String,
        rowUuid: String,
    ): JSONObject? {
        val cursor = db.query("SELECT * FROM $tableName WHERE uuid = ? LIMIT 1", arrayOf(rowUuid))
        return cursor.use {
            if (!it.moveToFirst()) return null
            rowToJson(db, tableName, it)
        }
    }

    /**
     * تحويل مؤشر صف حالي إلى JSON مع استبدال المفاتيح الأجنبية بـ UUID.
     */
    fun rowToJson(
        db: SupportSQLiteDatabase,
        tableName: String,
        cursor: Cursor,
    ): JSONObject {
        val json = JSONObject()
        val fkDefs = FOREIGN_KEYS[tableName] ?: emptyList()
        val fkColumnMap = fkDefs.associateBy { it.column }

        for (i in 0 until cursor.columnCount) {
            val colName = cursor.getColumnName(i)
            // تخطي المفتاح الأساسي المحلي id
            if (colName == "id") continue

            // تخطي الأعمدة المشتقة
            if ("$tableName.$colName" in SyncPolicy.derivedColumns) continue

            // معالجة المفاتيح الأجنبية
            val fk = fkColumnMap[colName]
            if (fk != null) {
                if (cursor.isNull(i)) {
                    json.put(fk.jsonKey, JSONObject.NULL)
                } else {
                    val localId = cursor.getLong(i)
                    val parentUuid = queryUuidById(db, fk.targetTable, localId)
                    if (parentUuid != null) {
                        json.put(fk.jsonKey, parentUuid)
                    } else {
                        json.put(fk.jsonKey, JSONObject.NULL)
                    }
                }
                continue
            }

            // حالات خاصة:
            // 1. stock_movements.batchId -> batchUuid
            if (tableName == "stock_movements" && colName == "batchId") {
                if (cursor.isNull(i)) {
                    json.put("batchUuid", JSONObject.NULL)
                } else {
                    val batchId = cursor.getLong(i)
                    val batchUuid = if (batchId > 0) queryUuidById(db, "stock_batches", batchId) else null
                    if (batchUuid != null) {
                        json.put("batchUuid", batchUuid)
                    } else {
                        json.put("batchUuid", JSONObject.NULL)
                    }
                }
                continue
            }

            // تخطي refId في stock_movements و cash_transactions لأن refUuid موجود ومكتمل
            if ((tableName == "stock_movements" || tableName == "cash_transactions") && colName == "refId") {
                continue
            }

            // قراءة القيمة العادية حسب نوعها
            when (cursor.getType(i)) {
                Cursor.FIELD_TYPE_NULL -> {
                    json.put(colName, JSONObject.NULL)
                }

                Cursor.FIELD_TYPE_INTEGER -> {
                    json.put(colName, cursor.getLong(i))
                }

                Cursor.FIELD_TYPE_FLOAT -> {
                    json.put(colName, cursor.getDouble(i))
                }

                Cursor.FIELD_TYPE_STRING -> {
                    json.put(colName, cursor.getString(i))
                }

                Cursor.FIELD_TYPE_BLOB -> {
                    // ليس لدينا حقول BLOB في الجداول المتزامنة
                    json.put(colName, JSONObject.NULL)
                }
            }
        }

        return json
    }

    /**
     * فك ترميز JSON إلى ContentValues جاهزة للإدراج أو التحديث في قاعدة البيانات المستقبلة.
     */
    fun jsonToRowValues(
        db: SupportSQLiteDatabase,
        tableName: String,
        json: JSONObject,
    ): DeserializedRowResult {
        val rowUuid = json.optString("uuid", "")
        if (rowUuid.isEmpty()) {
            return DeserializedRowResult.Error(tableName, "", "Missing uuid in payload")
        }

        val values = ContentValues()
        val fkDefs = FOREIGN_KEYS[tableName] ?: emptyList()
        val jsonKeyToFk = fkDefs.associateBy { it.jsonKey }
        var hlc = 0L

        // جلب أسماء الأعمدة في الجدول المحلي للتأكد من مطابقتها
        val tableColumns = getTableColumns(db, tableName)

        // فك ترميز المفاتيح الأجنبية أولاً
        for (fk in fkDefs) {
            if (json.has(fk.jsonKey)) {
                val parentUuid = if (json.isNull(fk.jsonKey)) null else json.getString(fk.jsonKey)
                if (parentUuid.isNullOrEmpty()) {
                    if (fk.nullable) {
                        values.putNull(fk.column)
                    } else {
                        return DeserializedRowResult.Error(
                            tableName,
                            rowUuid,
                            "Non-nullable parent ${fk.targetTable} has null uuid in $tableName",
                        )
                    }
                } else {
                    val localParentId = queryIdByUuid(db, fk.targetTable, parentUuid)
                    if (localParentId != null) {
                        values.put(fk.column, localParentId)
                    } else {
                        // الأب غير موجود محلياً بعد -> توضع في sync_pending
                        return DeserializedRowResult.MissingParent(
                            tableName = tableName,
                            rowUuid = rowUuid,
                            parentTable = fk.targetTable,
                            parentUuid = parentUuid,
                        )
                    }
                }
            } else if (!fk.nullable && !tableColumns.contains(fk.column)) {
                // ليس من أعمدة الجدول (مثل مفتاح مركب)
            }
        }

        // معالجة batchUuid في stock_movements
        if (tableName == "stock_movements") {
            if (json.has("batchUuid") && !json.isNull("batchUuid")) {
                val batchUuid = json.getString("batchUuid")
                val localBatchId = queryIdByUuid(db, "stock_batches", batchUuid)
                if (localBatchId != null) {
                    values.put("batchId", localBatchId)
                } else {
                    // الدفعة لم تصل بعد
                    return DeserializedRowResult.MissingParent(
                        tableName = tableName,
                        rowUuid = rowUuid,
                        parentTable = "stock_batches",
                        parentUuid = batchUuid,
                    )
                }
            } else {
                values.putNull("batchId")
            }
        }

        // قراءة باقي الحقول
        val keys = json.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (key == "id") continue
            if (jsonKeyToFk.containsKey(key)) continue
            if (key == "batchUuid") continue
            if ("$tableName.$key" in SyncPolicy.derivedColumns) continue

            if (key == "hlc") {
                hlc = json.optLong("hlc", 0L)
            }

            if (!tableColumns.contains(key)) continue

            if (json.isNull(key)) {
                values.putNull(key)
            } else {
                val value = json.get(key)
                when (value) {
                    is Number -> {
                        if (value is Double || value is Float) {
                            values.put(key, value.toDouble())
                        } else {
                            values.put(key, value.toLong())
                        }
                    }

                    is Boolean -> {
                        values.put(key, if (value) 1 else 0)
                    }

                    is String -> {
                        values.put(key, value)
                    }

                    else -> {
                        values.put(key, value.toString())
                    }
                }
            }
        }

        // ضمان قيم افتراضية للأعمدة المشتقة وغير الفارغة عند الإدراج
        when (tableName) {
            "customers" -> {
                if (!values.containsKey("creditBalance")) values.put("creditBalance", 0L)
                if (!values.containsKey("points")) values.put("points", 0)
                if (!values.containsKey("totalOrders")) values.put("totalOrders", 0)
                if (!values.containsKey("notes")) values.put("notes", "")
            }

            "suppliers" -> {
                if (!values.containsKey("balance")) values.put("balance", 0L)
            }

            "stock_items" -> {
                if (!values.containsKey("stockQuantity")) values.put("stockQuantity", 0L)
                // category: عمود NOT NULL؛ null صريح في حمولة يصير «بدون تصنيف».
                // غيابه (حمولة قديمة) لا يُملأ: الإدراج يأخذ DEFAULT '' والتحديث يُبقي القيمة المحلية.
                if (values.containsKey("category") && values.get("category") == null) values.put("category", "")
            }

            "stock_batches" -> {
                if (!values.containsKey("qtyRemaining")) values.put("qtyRemaining", 0L)
            }

            "stock_movements" -> {
                if (!values.containsKey("note")) values.put("note", "")
                if (!values.containsKey("balanceAfter")) values.put("balanceAfter", 0L)
            }

            "products" -> {
                if (!values.containsKey("wholesalePrice")) values.put("wholesalePrice", 0L)
                if (!values.containsKey("description")) values.put("description", "")
                if (!values.containsKey("imageUri")) values.put("imageUri", "")
            }

            "categories" -> {
                if (!values.containsKey("sortOrder")) values.put("sortOrder", 0)
                if (!values.containsKey("hlc")) values.put("hlc", 0L)
            }

            "shifts" -> {
                if (!values.containsKey("expectedCash")) values.put("expectedCash", 0L)
                if (!values.containsKey("cashDifference")) values.put("cashDifference", 0L)
                if (!values.containsKey("openingCash")) values.put("openingCash", 0L)
                if (!values.containsKey("totalSales")) values.put("totalSales", 0L)
                if (!values.containsKey("totalCashSales")) values.put("totalCashSales", 0L)
                if (!values.containsKey("totalCardSales")) values.put("totalCardSales", 0L)
                if (!values.containsKey("totalQrSales")) values.put("totalQrSales", 0L)
                if (!values.containsKey("totalReturns")) values.put("totalReturns", 0L)
                if (!values.containsKey("totalExpenses")) values.put("totalExpenses", 0L)
                if (!values.containsKey("totalTax")) values.put("totalTax", 0L)
                if (!values.containsKey("totalDiscounts")) values.put("totalDiscounts", 0L)
                if (!values.containsKey("orderCount")) values.put("orderCount", 0)
                if (!values.containsKey("notes")) values.put("notes", "")
                if (!values.containsKey("closingNotes")) values.put("closingNotes", "")
            }
        }
        if (tableName in SyncPolicy.updatedAtTables && !values.containsKey("updatedAt")) {
            values.put("updatedAt", System.currentTimeMillis())
        }
        if (tableColumns.contains("hlc") && !values.containsKey("hlc")) {
            values.put("hlc", hlc)
        }

        // حل refId بناءً على refUuid والنوع
        if (tableName == "stock_movements") {
            val refUuid = json.optString("refUuid", "")
            val refType = json.optString("refType", "")
            val targetTable =
                when (refType) {
                    "ORDER", "SALE" -> "orders"
                    "PURCHASE", "PURCHASE_INVOICE" -> "purchase_invoices"
                    "RETURN" -> "return_transactions"
                    "PURCHASE_RETURN" -> "purchase_return_transactions"
                    else -> null
                }
            val resolvedRefId =
                if (targetTable != null && refUuid.isNotEmpty()) {
                    queryIdByUuid(db, targetTable, refUuid) ?: 0L
                } else {
                    0L
                }
            values.put("refId", resolvedRefId)
            values.put("refUuid", if (refUuid.isEmpty()) null else refUuid)
        } else if (tableName == "cash_transactions") {
            val refUuid = json.optString("refUuid", "")
            val category = json.optString("category", CashCategory.MANUAL)
            val targetTable =
                when (category) {
                    CashCategory.SALE -> "orders"
                    CashCategory.RETURN -> "return_transactions"
                    CashCategory.PURCHASE_CANCEL -> "purchase_invoices"
                    CashCategory.PURCHASE_RETURN -> "purchase_return_transactions"
                    CashCategory.CUSTOMER_PAYMENT -> "customer_payments"
                    "EXPENSE" -> "expenses"
                    else -> null
                }
            val resolvedRefId =
                if (targetTable != null && refUuid.isNotEmpty()) {
                    queryIdByUuid(db, targetTable, refUuid) ?: 0L
                } else {
                    0L
                }
            values.put("refId", resolvedRefId)
            values.put("refUuid", if (refUuid.isEmpty()) null else refUuid)
        }

        return DeserializedRowResult.Success(
            tableName = tableName,
            uuid = rowUuid,
            values = values,
            hlc = hlc,
        )
    }

    /**
     * استعلام سريع لمعرفة id من uuid.
     */
    fun queryIdByUuid(
        db: SupportSQLiteDatabase,
        table: String,
        uuid: String,
    ): Long? {
        val cursor = db.query("SELECT id FROM $table WHERE uuid = ? LIMIT 1", arrayOf(uuid))
        return cursor.use {
            if (it.moveToFirst() && !it.isNull(0)) it.getLong(0) else null
        }
    }

    /**
     * استعلام سريع لمعرفة uuid من id.
     */
    fun queryUuidById(
        db: SupportSQLiteDatabase,
        table: String,
        id: Long,
    ): String? {
        val cursor = db.query("SELECT uuid FROM $table WHERE id = ? LIMIT 1", arrayOf(id))
        return cursor.use {
            if (it.moveToFirst() && !it.isNull(0)) it.getString(0) else null
        }
    }

    private fun getTableColumns(
        db: SupportSQLiteDatabase,
        table: String,
    ): Set<String> {
        val columns = mutableSetOf<String>()
        val cursor = db.query("PRAGMA table_info($table)")
        cursor.use {
            while (it.moveToNext()) {
                val nameIndex = it.getColumnIndex("name")
                if (nameIndex >= 0) {
                    columns.add(it.getString(nameIndex))
                }
            }
        }
        return columns
    }
}
