package com.moamen.pos

import com.moamen.pos.data.SalesBucketRow
import com.moamen.pos.data.StoreMovementRaw
import com.moamen.pos.data.TaxItemRow
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.Expense
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchaseReturnTransaction
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.data.model.User
import com.moamen.pos.ui.screens.reports.ReportCatalog
import com.moamen.pos.ui.screens.reports.ReportFormats
import com.moamen.pos.ui.screens.reports.ReportRequest
import com.moamen.pos.ui.screens.reports.ReportTable
import com.moamen.pos.ui.screens.reports.SalesStoreReports
import com.moamen.pos.ui.screens.reports.allocateItemTax
import com.moamen.pos.util.Money
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.GregorianCalendar
import java.util.TimeZone

/**
 * خطة صفحة الاستعلامات — المرحلة 2 (المتجر والمبيعات): اختبار كل تقرير على بيانات مزروعة،
 * ومطابقة إجمالياته لـ FinancialSummary الحالي (ReportDao.loadReport) بالقرش.
 * المنطقة الزمنية ثابتة (GMT+3) ليكون إسناد الحركة إلى الأيام حول منتصف الليل حتميًا.
 */
class Phase2ReportsTest : StockTestBase() {
    private val zone = TimeZone.getTimeZone("GMT+03:00")
    private val formats = ReportFormats(zone)

    private fun at(
        day: Int,
        hour: Int,
        minute: Int = 0,
        second: Int = 0,
    ): Long {
        val cal = GregorianCalendar(zone)
        cal.clear()
        cal.set(2026, java.util.Calendar.OCTOBER, day, hour, minute, second)
        return cal.timeInMillis
    }

    private val from get() = at(10, 0)
    private val to get() = at(11, 23, 59, 59) + 999

    private var orderSeq = 0

    private fun order(
        at: Long,
        total: Long,
        method: String = "نقدي",
        status: String = "COMPLETED",
        tax: Long = 0L,
        discount: Long = 0L,
        delivery: Long = 0L,
        cash: Long = 0L,
        card: Long = 0L,
        qr: Long = 0L,
        credit: Long = 0L,
        customerId: Long? = null,
        customerName: String = "عميل نقدي عام",
        cancelReason: String? = null,
        cancelledAt: Long? = null,
        cancelledBy: Long? = null,
    ) = Order(
        orderNumber = "T-${++orderSeq}",
        customerId = customerId,
        totalAmount = total,
        taxAmount = tax,
        paymentMethod = method,
        customerName = customerName,
        status = status,
        deliveryFee = delivery,
        discountAmount = discount,
        cashPaid = cash,
        cardPaid = card,
        qrPaid = qr,
        creditAmount = credit,
        createdAt = at,
        cancelReason = cancelReason,
        cancelledAt = cancelledAt,
        cancelledBy = cancelledBy,
    )

    private var productA = 0L
    private var productB = 0L

    private fun item(
        orderId: Long,
        productId: Long,
        name: String,
        price: Long,
        qty: Double,
        discount: Long = 0L,
    ) = OrderItem(
        orderId = orderId,
        productId = productId,
        productName = name,
        quantity = q(qty),
        unitPrice = price,
        unitCostQirsh = 0L,
        discountAmount = discount,
    )

    private suspend fun seed() {
        val a = newSimpleProduct("شاي", 100.0)
        val b = newSimpleProduct("قهوة", 100.0)
        productA = a.id
        productB = b.id
        val c1 = dao.insertCustomer(Customer(name = "أحمد"))
        val c2 = dao.insertCustomer(Customer(name = "سارة"))
        val admin = dao.insertUser(User(username = "boss", displayName = "المدير", passwordHash = "x"))

        // اليوم 10 (داخل الفترة)
        val o1 = dao.insertOrder(order(at(10, 10), 10_000, tax = 1_000, discount = 500, cash = 10_000, customerId = c1, customerName = "أحمد"))
        val o2 =
            dao.insertOrder(
                order(at(10, 10, 10), 10_000, method = "مختلط", tax = 500, cash = 3_000, card = 4_000, qr = 1_000, credit = 2_000, customerId = c2, customerName = "سارة"),
            )
        dao.insertOrder(order(at(10, 23, 50), 6_000, method = "بطاقة", delivery = 500)) // قبل منتصف الليل محليًا
        // اليوم 11
        val o4 = dao.insertOrder(order(at(11, 0, 10), 2_500, method = "QR", tax = 300, customerId = c1, customerName = "أحمد")) // بعد منتصف الليل
        val cancelled =
            dao.insertOrder(
                order(at(11, 12), 9_999, status = "CANCELLED", cancelReason = "خطأ في الطلب", cancelledAt = at(11, 12, 30), cancelledBy = admin),
            )
        // خارج الفترة
        val before = dao.insertOrder(order(at(9, 23, 59), 7_777, cash = 7_777, tax = 100))
        dao.insertOrder(order(at(12, 0, 0, 1), 8_888, cash = 8_888, tax = 200))

        dao.insertOrderItems(
            listOf(
                item(o1, a.id, "شاي", 5_000, 1.0, discount = 100),
                item(o1, b.id, "قهوة", 2_500, 2.0, discount = 200),
                item(o2, a.id, "شاي", 5_000, 1.0, discount = 50),
                item(o2, b.id, "قهوة", 2_500, 2.0),
                item(o4, a.id, "شاي", 2_500, 1.0),
                item(cancelled, a.id, "شاي", 1, 1.0, discount = 777),
                item(before, a.id, "شاي", 1, 1.0, discount = 888),
            ),
        )

        // مرتجعات المبيعات
        dao.insertReturnTransaction(ReturnTransaction(returnNumber = "R-1", orderId = o1, orderNumber = "T-1", totalRefundAmount = 3_000, createdAt = at(10, 14)))
        dao.insertReturnTransaction(ReturnTransaction(returnNumber = "R-2", orderId = o2, orderNumber = "T-2", totalRefundAmount = 1_000, createdAt = at(11, 9)))
        dao.insertReturnTransaction(ReturnTransaction(returnNumber = "R-3", orderId = o1, orderNumber = "T-1", totalRefundAmount = 500, createdAt = at(12, 9)))

        // مشتريات ومرتجعاتها
        val supplierId = dao.insertSupplier(Supplier(name = "مورد"))

        fun invoice(
            n: String,
            at: Long,
            total: Long,
            status: String,
        ) = PurchaseInvoice(
            invoiceNumber = n,
            supplierId = supplierId,
            supplierName = "مورد",
            totalAmount = total,
            paidAmount = total,
            paymentType = "CASH",
            paymentStatus = status,
            createdAt = at,
        )
        val p1 = dao.insertPurchaseInvoice(invoice("P-1", at(10, 11), 5_000, "PAID"))
        dao.insertPurchaseInvoice(invoice("P-2", at(10, 12), 1_200, "CANCELLED"))
        dao.insertPurchaseInvoice(invoice("P-3", at(9, 12), 4_000, "PAID"))
        dao.insertPurchaseReturn(
            PurchaseReturnTransaction(returnNumber = "PR-1", purchaseInvoiceId = p1, invoiceNumber = "P-1", supplierId = supplierId, supplierName = "مورد", totalAmount = 800, reason = "تالف", createdAt = at(11, 10)),
        )

        // مصروفات
        dao.insertExpense(Expense(title = "إيجار", amount = 2_000, category = "Rent", date = at(10, 9)))
        dao.insertExpense(Expense(title = "كهرباء", amount = 700, category = "Utilities", date = at(11, 9)))
        dao.insertExpense(Expense(title = "خارج الفترة", amount = 9_000, category = "Misc", date = at(9, 9)))
    }

    private fun request(
        id: String,
        f: Long = from,
        t: Long = to,
    ) = ReportRequest(ReportCatalog.byId(id)!!, f, t)

    private suspend fun table(
        id: String,
        f: Long = from,
        t: Long = to,
    ): ReportTable = SalesStoreReports.build(request(id, f, t), reportRepository, formats)

    private fun amount(text: String): Long = Money.fromPounds(text)

    // ------------------------------------------------------------------ المتجر

    @Test
    fun storeMovementSplitsDaysByLocalMidnightAndMatchesSummary() =
        runBlocking {
            seed()
            val t = table("store_movement")
            assertTrue(t.isWellFormed)
            assertEquals(2, t.rows.size)
            assertEquals(listOf("2026/10/10", "260.00", "30.00", "50.00", "20.00", "160.00"), t.rows[0].cells)
            assertEquals(listOf("2026/10/11", "25.00", "10.00", "-8.00", "7.00", "16.00"), t.rows[1].cells)

            val summary = dao.loadReport(from, to).summary
            val totals = t.totals!!.cells
            assertEquals(summary.grossSales, amount(totals[1]))
            assertEquals(summary.totalRefunds, amount(totals[2]))
            assertEquals(summary.purchasesTotal - summary.purchaseReturnsTotal, amount(totals[3]))
            assertEquals(summary.expensesTotal, amount(totals[4]))
            assertEquals(
                summary.grossSales - summary.totalRefunds - (summary.purchasesTotal - summary.purchaseReturnsTotal) - summary.expensesTotal,
                amount(totals[5]),
            )
        }

    @Test
    fun storeMovementChartHasSeriesAndFollowsThePeriod() =
        runBlocking {
            seed()
            val full = table("store_movement_chart")
            assertNotNull(full.chart)
            val chart = full.chart!!
            assertTrue(chart.isWellFormed)
            assertEquals(listOf("10/10", "10/11"), chart.labels)
            assertEquals(listOf("المبيعات", "المشتريات", "المصروفات", "الصافي"), chart.series.map { it.name })
            assertEquals(listOf(26_000L, 2_500L), chart.series[0].values)
            assertEquals(listOf(5_000L, -800L), chart.series[1].values)
            assertEquals(listOf(16_000L, 1_600L), chart.series[3].values)
            assertTrue(chart.series[3].asLine && chart.series.take(3).none { it.asLine })

            // تغيير الفترة يغيّر الرسم: اليوم 11 فقط
            val day11 = table("store_movement_chart", at(11, 0), to).chart!!
            assertEquals(listOf("10/11"), day11.labels)
            assertEquals(listOf(1_600L), day11.series[3].values)

            // فترة بلا حركة: لا رسم
            val empty = table("store_movement_chart", at(20, 0), at(21, 0))
            assertNull(empty.chart)
            assertTrue(empty.hasNoContent)
        }

    @Test
    fun chartGroupsByMonthWhenPeriodExceeds31Days() {
        val dayMillis = 86_400_000L
        val start = at(1, 12)
        val buckets = (0 until 40).map { SalesBucketRow(start + it * dayMillis, 1, 1_000, 0, 0, 1_000, 0, 0, 0) }
        val raw = StoreMovementRaw(buckets, emptyList(), emptyList(), emptyList(), emptyList())
        val t = SalesStoreReports.storeMovementChart(ReportCatalog.byId("store_movement_chart")!!, raw, formats)
        val chart = t.chart!!
        assertEquals(listOf("2026/10", "2026/11"), chart.labels)
        assertEquals(40_000L, chart.series[0].values.sum())
        assertTrue(t.notes.any { it.contains("بالأشهر") })
    }

    // ------------------------------------------------------------------ المبيعات

    @Test
    fun salesReportMatchesSummaryAndPaymentSplit() =
        runBlocking {
            seed()
            val t = table("sales_report")
            assertTrue(t.isWellFormed)
            assertEquals(2, t.rows.size)
            val summary = dao.loadReport(from, to).summary
            val totals = t.totals!!.cells
            assertEquals(summary.ordersCount.toString(), totals[1])
            assertEquals(summary.grossSales, amount(totals[2]))
            assertEquals(summary.cashSales, amount(totals[3]))
            assertEquals(summary.cardSales, amount(totals[4]))
            assertEquals(summary.qrSales, amount(totals[5]))
            assertEquals(summary.creditSales, amount(totals[6]))
            // اليوم 10: ثلاث فواتير، واليوم 11: واحدة (الملغاة مستبعدة)
            assertEquals(listOf("2026/10/10", "3"), t.rows[0].cells.take(2))
            assertEquals(listOf("2026/10/11", "1"), t.rows[1].cells.take(2))
            val lines = t.summary.associate { it.label to it.value }
            assertEquals(Money.format(summary.tax), lines["ضريبة القيمة المضافة"])
            assertEquals(Money.format(summary.deliveryFees), lines["رسوم التوصيل"])
            assertEquals(Money.format(summary.revenueWithoutTax), lines["صافي المبيعات (بدون الضريبة)"])
        }

    @Test
    fun discountsReportMatchesSummaryAndSkipsCancelled() =
        runBlocking {
            seed()
            val t = table("sales_discounts")
            assertTrue(t.isWellFormed)
            assertEquals(2, t.rows.size)
            val summary = dao.loadReport(from, to).summary
            assertEquals(summary.discounts, amount(t.totals!!.cells[5]))
            assertEquals(850L, summary.discounts)
            // o2 (خصم بند 50) ثم o1 (خصم فاتورة 500 + بنود 300): من الأحدث
            assertEquals(listOf("0.00", "0.50", "0.50"), t.rows[0].cells.takeLast(3))
            assertEquals(listOf("5.00", "3.00", "8.00"), t.rows[1].cells.takeLast(3))
        }

    @Test
    fun creditInvoicesReportMatchesCreditSales() =
        runBlocking {
            seed()
            val t = table("sales_credit_invoices")
            assertTrue(t.isWellFormed)
            assertEquals(1, t.rows.size)
            val summary = dao.loadReport(from, to).summary
            assertEquals(summary.creditSales, amount(t.totals!!.cells[4]))
            assertEquals("سارة", t.rows[0].cells[2])
            assertEquals("100.00", t.rows[0].cells[3])
            assertEquals("20.00", t.rows[0].cells[4])
        }

    @Test
    fun cancelledReportShowsReasonAndWhoCancelled() =
        runBlocking {
            seed()
            val t = table("sales_cancelled")
            assertTrue(t.isWellFormed)
            assertEquals(1, t.rows.size)
            val summary = dao.loadReport(from, to).summary
            assertEquals(summary.cancelledSalesValue, amount(t.totals!!.cells[3]))
            val cells = t.rows[0].cells
            assertTrue(cells[4].startsWith("خطأ في الطلب"))
            assertTrue(cells[4].contains("2026/10/11 12:30"))
            assertEquals("المدير", cells[5])
        }

    // ------------------------------------------------------------------ الضرائب

    @Test
    fun taxByCustomerMatchesSummaryTax() =
        runBlocking {
            seed()
            val t = table("tax_by_customer")
            assertTrue(t.isWellFormed)
            val summary = dao.loadReport(from, to).summary
            assertEquals(summary.tax, amount(t.totals!!.cells[3]))
            // أحمد: فاتورتان بضريبة 1300، سارة: 500؛ عميل بلا ضريبة لا يظهر
            assertEquals(listOf("أحمد", "2", "125.00", "13.00"), t.rows[0].cells)
            assertEquals(listOf("سارة", "1", "100.00", "5.00"), t.rows[1].cells)
            assertEquals(2, t.rows.size)
        }

    @Test
    fun taxByItemAllocatesExactlyToTheQirsh() =
        runBlocking {
            seed()
            val t = table("tax_by_item")
            assertTrue(t.isWellFormed)
            val summary = dao.loadReport(from, to).summary
            assertEquals(1_800L, summary.tax)
            assertEquals(summary.tax, amount(t.totals!!.cells[3]))
            // شاي: 505 + 248 + 300 = 1053، قهوة: 495 + 252 = 747
            assertEquals(listOf("شاي", "3", "123.50", "10.53"), t.rows[0].cells)
            assertEquals(listOf("قهوة", "4", "98.00", "7.47"), t.rows[1].cells)
            assertEquals("221.50", t.totals!!.cells[2])
            assertTrue(t.notes.any { it.contains("ما قبل نظام النسب") })
        }

    @Test
    fun allocateItemTaxIsExactAndHandlesZeroValueOrders() {
        fun row(
            order: Long,
            tax: Long,
            product: Long,
            price: Long,
            discount: Long = 0L,
        ) = TaxItemRow(order, tax, product, "p$product", q(1.0), price, discount)
        // ثلاثة بنود متساوية وضريبة 100: لا فرق تقريب
        val equalThirds = SalesStoreReports.allocateItemTax(listOf(row(1, 100, 1, 1_000), row(1, 100, 2, 1_000), row(1, 100, 3, 1_000)))
        assertEquals(100L, equalThirds.sumOf { it.tax })
        // فاتورة قيم بنودها صفر: توزيع بالتساوي والمجموع محفوظ
        val zeroValue = SalesStoreReports.allocateItemTax(listOf(row(2, 11, 4, 500, discount = 500), row(2, 11, 5, 500, discount = 500)))
        assertEquals(11L, zeroValue.sumOf { it.tax })
        assertEquals(setOf(5L, 6L), zeroValue.map { it.tax }.toSet())
    }

    @Test
    fun taxByItemShowsUnallocatedTaxWhenInvoiceHasNoItems() =
        runBlocking {
            dao.insertOrder(order(at(10, 10), 1_000, tax = 150, cash = 1_000))
            val t = table("tax_by_item")
            assertEquals(1, t.rows.size)
            assertEquals("ضريبة غير مرتبطة ببنود", t.rows[0].cells[0])
            assertEquals("1.50", t.totals!!.cells[3])
        }

    // ------------------------------------------------------------------ عام

    @Test
    fun everyBuiltReportIsWellFormedWithDataAndWhenEmpty() =
        runBlocking {
            seed()
            SalesStoreReports.BUILT_IDS.forEach { id ->
                val withData = table(id)
                assertTrue("$id with data", withData.isWellFormed)
                assertFalse("$id should have content", withData.hasNoContent)
                val empty = table(id, at(20, 0), at(21, 0))
                assertTrue("$id when empty", empty.isWellFormed)
                assertTrue("$id empty rows", empty.rows.isEmpty())
                assertNull("$id empty totals", empty.totals)
            }
        }

    @Test
    fun periodBoundariesAreInclusive() =
        runBlocking {
            dao.insertOrder(order(at(10, 0), 1_000, cash = 1_000))
            dao.insertOrder(order(at(11, 23, 59, 59) + 999, 2_000, cash = 2_000))
            dao.insertOrder(order(at(10, 0) - 1, 4_000, cash = 4_000))
            dao.insertOrder(order(at(11, 23, 59, 59) + 1_000, 8_000, cash = 8_000))
            val t = table("sales_report")
            assertEquals("30.00", t.totals!!.cells[2])
        }

    @Test
    fun builtIdsAreCatalogRowsAndLegacyRowsStayLegacy() {
        SalesStoreReports.BUILT_IDS.forEach { id ->
            val def = ReportCatalog.byId(id)!!
            assertEquals(2, def.phase)
            assertNull(def.legacyView)
        }
        // الصفوف الثلاثة المنقولة تبقى على عرضها التفاعلي القديم
        listOf("sales_profit", "sales_invoices", "sales_returns").forEach { id ->
            assertNotNull(ReportCatalog.byId(id)!!.legacyView)
            assertFalse(SalesStoreReports.isBuilt(ReportCatalog.byId(id)!!))
        }
        // كل صفوف المرحلة 2 مغطاة: 8 جداول + 3 عروض قديمة = 11
        assertEquals(11, ReportCatalog.all.count { it.phase == 2 })
        assertEquals(8, SalesStoreReports.BUILT_IDS.size)
    }
}
