package com.moamen.pos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * المرحلة 4 من خطة قاعدة البيانات: الفهارس.
 *
 * معيار القبول: الاستعلامات الثقيلة (التقارير، بحث الباركود، قائمة الطلبات) تظهر فيها عبارة `USING INDEX`.
 *
 * الاختبار الأول يثبّت أن الفهارس موجودة فعلاً في القاعدة التي ينشئها Room (أسماء الفهارس يولّدها Room،
 * فنقارن **الأعمدة** لا الأسماء). والثاني يشغّل `EXPLAIN QUERY PLAN` على نصوص الاستعلامات الفعلية
 * (نفس نصوص الـ DAO) ويرفض أي مسح كامل للجدول.
 */
class Phase4IndexesTest : StockTestBase() {
    /** أعمدة كل فهرس على الجدول، بترتيبها داخل الفهرس. */
    private fun indexColumns(table: String): Set<List<String>> {
        val sqlite = db.openHelper.readableDatabase
        val names =
            sqlite.query("PRAGMA index_list($table)").use { c ->
                val nameIdx = c.getColumnIndexOrThrow("name")
                buildList { while (c.moveToNext()) add(c.getString(nameIdx)) }
            }
        return names
            .map { indexName ->
                sqlite.query("PRAGMA index_info($indexName)").use { c ->
                    val colIdx = c.getColumnIndexOrThrow("name")
                    buildList { while (c.moveToNext()) add(c.getString(colIdx)) }
                }
            }.toSet()
    }

    private fun plan(sql: String): List<String> =
        db.openHelper.readableDatabase.query("EXPLAIN QUERY PLAN $sql").use { c ->
            val detailIdx = c.getColumnIndexOrThrow("detail")
            buildList { while (c.moveToNext()) add(c.getString(detailIdx)) }
        }

    private fun assertUsesIndex(
        label: String,
        sql: String,
    ) {
        val details = plan(sql)
        val text = details.joinToString(" | ")
        assertTrue(
            "$label: المتوقع USING INDEX لكن الخطة: $text",
            details.any { "USING INDEX" in it || "USING COVERING INDEX" in it },
        )
    }

    // ---------------------------------------------------------------- وجود الفهارس

    @Test
    fun phase4Indices_existOnEveryTable() {
        val expected =
            mapOf(
                "orders" to listOf(listOf("createdAt"), listOf("status", "createdAt")),
                "purchase_invoices" to listOf(listOf("createdAt"), listOf("paymentStatus")),
                "return_transactions" to listOf(listOf("createdAt")),
                "expenses" to listOf(listOf("date"), listOf("category")),
                "cash_transactions" to listOf(listOf("timestamp"), listOf("category", "refId")),
                "customer_payments" to listOf(listOf("createdAt")),
                "shifts" to listOf(listOf("status"), listOf("startTime")),
                "customers" to listOf(listOf("phone")),
                // من المرحلتين 2 و3 (حارس تراجع: لا يجوز أن تضيع)
                "products" to listOf(listOf("categoryId"), listOf("barcode")),
            )
        for ((table, indices) in expected) {
            val actual = indexColumns(table)
            for (cols in indices) {
                assertTrue("الجدول $table يفتقد فهرساً على $cols (الموجود: $actual)", cols in actual)
            }
        }
    }

    @Test
    fun phase4Indices_doNotChangeUniqueConstraintsOfEarlierPhases() {
        // (deviceId, seq) وأرقام العرض الفريدة من المرحلة 3 ما زالت قائمة
        assertTrue(listOf("deviceId", "seq") in indexColumns("orders"))
        assertTrue(listOf("orderNumber") in indexColumns("orders"))
        assertTrue(listOf("shiftNumber") in indexColumns("shifts"))
        assertTrue(listOf("invoiceNumber") in indexColumns("purchase_invoices"))
        assertTrue(listOf("returnNumber") in indexColumns("return_transactions"))
    }

    // ---------------------------------------------------------------- استعمال الفهارس

    @Test
    fun listQueries_useIndexInsteadOfFullScanAndSort() {
        assertUsesIndex("OrderDao.getAllOrders", "SELECT * FROM orders ORDER BY createdAt DESC")
        assertUsesIndex("OrderDao.getOrdersFrom", "SELECT * FROM orders WHERE createdAt >= 1000 ORDER BY createdAt DESC")
        assertUsesIndex("PurchaseDao.getAllPurchaseInvoices", "SELECT * FROM purchase_invoices ORDER BY createdAt DESC")
        assertUsesIndex("ReturnsDao.getAllReturns", "SELECT * FROM return_transactions ORDER BY createdAt DESC")
        assertUsesIndex("ExpenseCashDao.getAllExpenses", "SELECT * FROM expenses ORDER BY date DESC")
        assertUsesIndex("ExpenseCashDao.getAllCashTransactions", "SELECT * FROM cash_transactions ORDER BY timestamp DESC")
        assertUsesIndex("CustomerDao.getAllPayments", "SELECT * FROM customer_payments ORDER BY createdAt DESC, id DESC")
        assertUsesIndex("ShiftDao.getAllShifts", "SELECT * FROM shifts ORDER BY startTime DESC")
    }

    @Test
    fun lookupQueries_useIndex() {
        assertUsesIndex("ShiftDao.getActiveShift", "SELECT * FROM shifts WHERE status = 'OPEN' ORDER BY startTime DESC LIMIT 1")
        assertUsesIndex("CustomerContactsDao.findCustomerByPrimaryPhone", "SELECT * FROM customers WHERE phone = '0100' LIMIT 1")
        assertUsesIndex(
            "CatalogDao.getProductByBarcode",
            "SELECT * FROM products WHERE barcode = '6221' AND isActive = 1 AND deletedAt IS NULL LIMIT 1",
        )
        assertUsesIndex(
            "CatalogDao.getProductsByCategory",
            "SELECT * FROM products WHERE categoryId = 1 AND isActive = 1 AND deletedAt IS NULL ORDER BY name ASC",
        )
    }

    @Test
    fun reportShapedQueries_useIndex() {
        // نماذج استعلامات المرحلة 7 (نطاق تاريخ + حالة). تُكتب هنا الآن كي لا يُنسى أن الفهرس موجود لها.
        assertUsesIndex(
            "مبيعات بنطاق تاريخ",
            "SELECT SUM(totalAmount) FROM orders WHERE createdAt BETWEEN 0 AND 9999999999999 " +
                "AND status IN ('COMPLETED','PARTIALLY_REFUNDED','REFUNDED')",
        )
        assertUsesIndex("مشتريات بنطاق تاريخ", "SELECT COUNT(*) FROM purchase_invoices WHERE createdAt BETWEEN 0 AND 9999999999999")
        assertUsesIndex("مصروفات بنطاق تاريخ", "SELECT COUNT(*) FROM expenses WHERE date BETWEEN 0 AND 9999999999999")
        assertUsesIndex("حركة كاش لمرجعها", "SELECT * FROM cash_transactions WHERE category = 'SALE' AND refId = 5")
    }

    @Test
    fun planHelper_detectsFullScan() {
        // يتحقق أن المساعد نفسه يفرّق بين المسح الكامل والفهرس (لئلا ينجح الاختبار دائماً بالخطأ)
        val details = plan("SELECT * FROM orders WHERE totalAmount = 5")
        assertTrue(details.none { "USING INDEX" in it || "USING COVERING INDEX" in it })
        assertEquals(true, details.any { it.startsWith("SCAN") })
    }
}
