package com.moamen.pos

import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.SyncPolicy
import com.moamen.pos.data.model.SyncChange
import com.moamen.pos.data.model.SyncState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * المرحلة 5-د: جاهزية المزامنة. يفحص المخطط الفعلي الذي ينشئه Room (لا الكود): كل جدول مصنَّف في
 * [SyncPolicy]، وكل جدول متزامن فيه `uuid` فريد و`deletedAt`، والأعمدة والمفاتيح الأجنبية والفهارس
 * التي طلبتها المرحلة 5 موجودة. أي جدول يُضاف لاحقاً بلا تصنيف يُفشل `everyTable_isClassifiedInSyncPolicy`.
 */
class Phase5AuditAndSyncReadinessTest : StockTestBase() {
    private val sqlite get() = db.openHelper.readableDatabase

    private fun userTables(): List<String> =
        sqlite
            .query(
                "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' AND name NOT LIKE 'room_%' AND name <> 'android_metadata'",
            ).use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }

    private fun columns(table: String): Map<String, Boolean> =
        sqlite.query("PRAGMA table_info($table)").use { c ->
            val name = c.getColumnIndexOrThrow("name")
            val notNull = c.getColumnIndexOrThrow("notnull")
            buildMap { while (c.moveToNext()) put(c.getString(name), c.getInt(notNull) == 1) }
        }

    private fun uniqueIndexColumns(table: String): Set<List<String>> {
        val names =
            sqlite.query("PRAGMA index_list($table)").use { c ->
                val n = c.getColumnIndexOrThrow("name")
                val u = c.getColumnIndexOrThrow("unique")
                buildList { while (c.moveToNext()) if (c.getInt(u) == 1) add(c.getString(n)) }
            }
        return names
            .map { idx ->
                sqlite.query("PRAGMA index_info($idx)").use { c ->
                    val n = c.getColumnIndexOrThrow("name")
                    buildList { while (c.moveToNext()) add(c.getString(n)) }
                }
            }.toSet()
    }

    private fun indexColumns(table: String): Set<List<String>> {
        val names =
            sqlite.query("PRAGMA index_list($table)").use { c ->
                val n = c.getColumnIndexOrThrow("name")
                buildList { while (c.moveToNext()) add(c.getString(n)) }
            }
        return names
            .map { idx ->
                sqlite.query("PRAGMA index_info($idx)").use { c ->
                    val n = c.getColumnIndexOrThrow("name")
                    buildList { while (c.moveToNext()) add(c.getString(n)) }
                }
            }.toSet()
    }

    /** (العمود، الجدول الأب، onDelete) لكل FK. */
    private fun foreignKeys(table: String): Set<Triple<String, String, String>> =
        sqlite.query("PRAGMA foreign_key_list($table)").use { c ->
            val from = c.getColumnIndexOrThrow("from")
            val parent = c.getColumnIndexOrThrow("table")
            val onDelete = c.getColumnIndexOrThrow("on_delete")
            buildSet { while (c.moveToNext()) add(Triple(c.getString(from), c.getString(parent), c.getString(onDelete))) }
        }

    @Test
    fun everyTable_isClassifiedInSyncPolicy() {
        val actual = userTables().toSet()
        val classified = SyncPolicy.tables.keys
        assertEquals("جداول بلا تصنيف في SyncPolicy: ${actual - classified}", emptySet<String>(), actual - classified)
        assertEquals("تصنيفات لجداول غير موجودة: ${classified - actual}", emptySet<String>(), classified - actual)
    }

    @Test
    fun everySyncedTable_hasUniqueUuidAndDeletedAt() {
        for (table in SyncPolicy.syncedTables) {
            val cols = columns(table)
            assertTrue("$table بلا uuid", "uuid" in cols)
            assertTrue("$table.uuid يجب أن يكون NOT NULL", cols["uuid"] == true)
            assertTrue("$table بلا deletedAt", "deletedAt" in cols)
            assertTrue("$table بلا فهرس فريد على uuid", listOf("uuid") in uniqueIndexColumns(table))
        }
    }

    @Test
    fun syncedList_matchesThePlan() {
        val planned =
            setOf(
                "orders",
                "purchase_invoices",
                "return_transactions",
                "shifts",
                "expenses",
                "cash_transactions",
                "customer_payments",
                "products",
                "categories",
                "customers",
                "suppliers",
                "stock_items",
                "users",
                "product_variants",
                "order_items",
                "purchase_items",
                "return_items",
                "stock_movements",
                "stock_batches",
                "purchase_return_transactions",
                "purchase_return_items",
                "product_attributes",
                "product_attribute_values",
                "variant_attribute_values",
                "variant_recipes",
                "product_addons",
                "recipes",
                "order_item_ingredients",
                "unit_conversions",
                "product_barcodes",
                "customer_phones",
                "customer_addresses",
                "tax_rates",
                "promotions",
                "promotion_items",
                "customer_discounts",
                "price_lists",
                "price_list_items",
                "payment_types",
                "order_payments",
                "customer_payment_allocations",
                "customer_groups",
                "loyalty_tiers",
                "table_claims",
            )
        assertEquals(planned, SyncPolicy.syncedTables.toSet())
        // المحلي فقط بقرار الخطة
        assertEquals(SyncPolicy.Scope.LOCAL_ONLY, SyncPolicy.tables.getValue("held_invoices").scope)
    }

    @Test
    fun operationalTables_carryDeviceAndBranch() {
        for (table in listOf(
            "orders",
            "purchase_invoices",
            "return_transactions",
            "shifts",
            "expenses",
            "cash_transactions",
            "stock_movements",
            "customer_payments",
            "purchase_return_transactions",
        )) {
            val cols = columns(table)
            assertTrue("$table بلا deviceId", "deviceId" in cols)
            assertTrue("$table بلا branchId", "branchId" in cols)
        }
    }

    @Test
    fun updatedAtTables_haveTheColumn() {
        val expected =
            setOf(
                "orders",
                "purchase_invoices",
                "products",
                "customers",
                "suppliers",
                "stock_items",
                "categories",
                "users",
                "product_variants",
                "shifts",
                "product_attributes",
                "product_attribute_values",
                "variant_attribute_values",
                "variant_recipes",
                "product_addons",
                "recipes",
                "unit_conversions",
                "product_barcodes",
                "customer_phones",
                "customer_addresses",
                "tax_rates",
                "promotions",
                "promotion_items",
                "customer_discounts",
                "price_lists",
                "price_list_items",
                "payment_types",
                "customer_groups",
                "loyalty_tiers",
                "table_claims",
            )
        assertEquals(expected, SyncPolicy.updatedAtTables.toSet())
        for (table in SyncPolicy.updatedAtTables) assertTrue("$table بلا updatedAt", "updatedAt" in columns(table))
    }

    @Test
    fun phase5a_columnsForeignKeysAndIndexes() {
        for (table in listOf("orders", "purchase_invoices")) {
            val cols = columns(table)
            assertTrue(listOf("cancelledAt", "cancelledBy", "cancelReason").all { it in cols })
            assertTrue("$table.cancelledAt قابل لـ NULL", cols["cancelledAt"] == false)
            assertTrue(Triple("cancelledBy", "users", "SET NULL") in foreignKeys(table))
            assertTrue(listOf("cancelledBy") in indexColumns(table))
        }
        assertTrue(Triple("shiftId", "shifts", "SET NULL") in foreignKeys("cash_transactions"))
        assertTrue(Triple("userId", "users", "SET NULL") in foreignKeys("cash_transactions"))
        assertTrue(listOf("shiftId") in indexColumns("cash_transactions"))
        assertTrue(listOf("userId") in indexColumns("cash_transactions"))

        val expenseFks = foreignKeys("expenses")
        assertTrue(Triple("shiftId", "shifts", "SET NULL") in expenseFks)
        assertTrue(Triple("userId", "users", "SET NULL") in expenseFks)
        assertTrue(Triple("supplierId", "suppliers", "RESTRICT") in expenseFks)
        for (col in listOf("shiftId", "userId", "supplierId")) assertTrue(listOf(col) in indexColumns("expenses"))
    }

    @Test
    fun phase5b_purchaseReturnTables_haveForeignKeysIndexesAndUniqueNumber() {
        val fks = foreignKeys("purchase_return_transactions")
        assertTrue(Triple("purchaseInvoiceId", "purchase_invoices", "RESTRICT") in fks)
        assertTrue(Triple("supplierId", "suppliers", "RESTRICT") in fks)
        assertTrue(Triple("shiftId", "shifts", "SET NULL") in fks)
        assertTrue(Triple("userId", "users", "SET NULL") in fks)
        assertTrue(listOf("returnNumber") in uniqueIndexColumns("purchase_return_transactions"))
        assertTrue(listOf("deviceId", "seq") in uniqueIndexColumns("purchase_return_transactions"))

        val itemFks = foreignKeys("purchase_return_items")
        assertTrue(Triple("purchaseReturnId", "purchase_return_transactions", "CASCADE") in itemFks)
        assertTrue(Triple("purchaseItemId", "purchase_items", "RESTRICT") in itemFks)
        assertTrue(Triple("stockItemId", "stock_items", "RESTRICT") in itemFks)
    }

    @Test
    fun auditLog_hasNoForeignKeys_soItSurvivesAnyDeletion() {
        assertTrue(foreignKeys("audit_log").isEmpty())
    }

    @Test
    fun triggers_areInstalledAndIdempotent() {
        val w = db.openHelper.writableDatabase
        AppDatabase.installTriggers(w)
        AppDatabase.installTriggers(w)
        val names =
            sqlite
                .query("SELECT name FROM sqlite_master WHERE type = 'trigger'")
                .use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }
                .toSet()
        for (t in SyncPolicy.updatedAtTables) assertTrue("trg_${t}_touch_updatedAt", "trg_${t}_touch_updatedAt" in names)
        for (t in SyncPolicy.syncedTables) assertTrue("trg_${t}_uuid_immutable", "trg_${t}_uuid_immutable" in names)
        assertTrue("trg_shifts_single_open_insert" in names)
    }

    @Test
    fun syncStructure_isReadableAndWritable_withoutAnyLogic() =
        runBlocking {
            dao.upsertSyncState(SyncState(tableName = "orders", lastSyncedAt = 10L))
            dao.upsertSyncState(SyncState(tableName = "orders", lastSyncedAt = 20L))
            assertEquals(20L, dao.getSyncState("orders")?.lastSyncedAt)

            val id = dao.enqueueSyncChange(SyncChange(tableName = "orders", rowUuid = "u1", operation = "INSERT"))
            assertEquals(1, dao.countPendingSyncChanges())
            assertEquals("u1", dao.getPendingSyncChanges(10).single().rowUuid)
            dao.removeSyncChanges(listOf(id))
            assertEquals(0, dao.countPendingSyncChanges())
        }

    @Test
    fun derivedColumns_areNotMarkedForSync_asStoredValues() {
        // الأرصدة تُحسب من الحركات: القائمة موثَّقة ومحدَّدة
        assertTrue("stock_items.stockQuantity" in SyncPolicy.derivedColumns)
        assertTrue("customers.creditBalance" in SyncPolicy.derivedColumns)
        assertTrue("suppliers.balance" in SyncPolicy.derivedColumns)
    }
}
