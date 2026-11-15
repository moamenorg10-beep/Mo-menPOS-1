package com.moamen.pos

import com.moamen.pos.data.FinancialReportCalculator
import com.moamen.pos.data.FinancialSummary
import com.moamen.pos.data.RefundCalculator
import com.moamen.pos.data.model.Expense
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchaseReturnTransaction
import com.moamen.pos.data.model.ReturnItem
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.data.paymentSplit
import com.moamen.pos.data.repository.PosRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * المرحلة 7-أ: تقارير الفترة بتجميعات SQL تطابق الحساب القديم في الذاكرة (المرجع: FinancialReportCalculator +
 * RefundCalculator + paymentSplit) للقرش، على بيانات تغطي كل أنواع الدفع والحالات وحدود الفترة.
 */
class Phase7ReportsTest : StockTestBase() {
    private val t0 = 1_000_000L
    private val from = t0
    private val to = t0 + 10_000L

    private var orderSeq = 0

    private fun order(
        at: Long,
        total: Long,
        method: String = "نقدي",
        type: String = "DINE_IN",
        status: String = "COMPLETED",
        tax: Long = 0L,
        discount: Long = 0L,
        delivery: Long = 0L,
        cost: Long = 0L,
        cash: Long = 0L,
        card: Long = 0L,
        qr: Long = 0L,
        credit: Long = 0L,
    ) = Order(
        orderNumber = "T-${++orderSeq}",
        totalAmount = total,
        paymentMethod = method,
        orderType = type,
        status = status,
        taxAmount = tax,
        discountAmount = discount,
        deliveryFee = delivery,
        totalFoodCost = cost,
        cashPaid = cash,
        cardPaid = card,
        qrPaid = qr,
        creditAmount = credit,
        createdAt = at,
    )

    /** بيانات الفترة [from, to] وخارجها. تُرجع الصف الأول للمنتج ليُستخدم في البنود والمرتجعات. */
    private suspend fun seed() {
        val product = newSimpleProduct("شاي", 100.0)
        val o1 = dao.insertOrder(order(t0 + 10, 10_000, tax = 1_000, discount = 500, cost = 4_000, cash = 10_000))
        val o2 =
            dao.insertOrder(
                order(t0 + 20, 10_000, type = "TAKEAWAY", tax = 500, cost = 3_000, cash = 3_000, card = 4_000, qr = 1_000, credit = 2_000),
            )
        dao.insertOrder(order(t0 + 30, 6_000, method = "بطاقة", type = "DELIVERY", delivery = 500, cost = 2_000))
        dao.insertOrder(order(t0 + 40, 2_500, method = "QR", cost = 1_000))
        dao.insertOrder(order(t0 + 50, 1_500, method = "نقدي", cost = 500))
        dao.insertOrder(order(from, 100, method = "CASH")) // حد البداية (شامل)
        dao.insertOrder(order(to, 200, method = "card")) // حد النهاية (شامل) وحروف صغيرة
        val cancelled = dao.insertOrder(order(t0 + 60, 9_999, status = "CANCELLED"))
        val before = dao.insertOrder(order(from - 1, 7_777, cash = 7_777))
        dao.insertOrder(order(to + 1, 8_888, cash = 8_888))

        fun item(
            orderId: Long,
            cost: Long,
            discount: Long,
        ) = OrderItem(
            orderId = orderId,
            productId = product.id,
            productName = "شاي",
            quantity = q(1.0),
            unitPrice = 2_000,
            unitCostQirsh = cost,
            discountAmount = discount,
        )
        dao.insertOrderItems(listOf(item(o1, 300, 100), item(o1, 999, 200), item(o2, 400, 50)))
        dao.insertOrderItems(listOf(item(cancelled, 1, 777), item(before, 1, 888)))

        // مرتجعات: r1 أُعيد للمخزون، r2 لا، r3 خارج الفترة
        val r1 =
            dao.insertReturnTransaction(
                ReturnTransaction(returnNumber = "R-1", orderId = o1, orderNumber = "T-1", totalRefundAmount = 3_000, restockedToInventory = true, createdAt = t0 + 100),
            )
        dao.insertReturnItems(listOf(ReturnItem(returnTransactionId = r1, productId = product.id, productName = "شاي", quantityReturned = q(2.0), unitPrice = 2_000, refundSubtotal = 3_000)))
        val r2 =
            dao.insertReturnTransaction(
                ReturnTransaction(returnNumber = "R-2", orderId = o2, orderNumber = "T-2", totalRefundAmount = 1_000, restockedToInventory = false, createdAt = t0 + 110),
            )
        dao.insertReturnItems(listOf(ReturnItem(returnTransactionId = r2, productId = product.id, productName = "شاي", quantityReturned = q(1.0), unitPrice = 2_000, refundSubtotal = 1_000)))
        val r3 =
            dao.insertReturnTransaction(
                ReturnTransaction(returnNumber = "R-3", orderId = o1, orderNumber = "T-1", totalRefundAmount = 500, restockedToInventory = true, createdAt = to + 5),
            )
        dao.insertReturnItems(listOf(ReturnItem(returnTransactionId = r3, productId = product.id, productName = "شاي", quantityReturned = q(5.0), unitPrice = 2_000, refundSubtotal = 500)))

        dao.insertExpense(Expense(title = "إيجار", amount = 2_000, category = "Rent", date = t0 + 200))
        dao.insertExpense(Expense(title = "خارج الفترة", amount = 9_000, category = "Misc", date = from - 5))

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
        val p1 = dao.insertPurchaseInvoice(invoice("P-1", t0 + 300, 5_000, "PAID"))
        dao.insertPurchaseInvoice(invoice("P-2", t0 + 310, 1_200, "CANCELLED"))
        dao.insertPurchaseInvoice(invoice("P-3", from - 10, 4_000, "PAID"))
        dao.insertPurchaseReturn(
            PurchaseReturnTransaction(returnNumber = "PR-1", purchaseInvoiceId = p1, invoiceNumber = "P-1", supplierId = supplierId, supplierName = "مورد", totalAmount = 800, reason = "تالف", createdAt = t0 + 400),
        )
        dao.insertPurchaseReturn(
            PurchaseReturnTransaction(returnNumber = "PR-2", purchaseInvoiceId = p1, invoiceNumber = "P-1", supplierId = supplierId, supplierName = "مورد", totalAmount = 300, reason = "خارج", createdAt = to + 50),
        )
    }

    /** المرجع: الحساب القديم في الذاكرة بالضبط كما كانت ReportsScreen تفعله. */
    private suspend fun oracle(): FinancialSummary {
        val allOrders = dao.getAllOrdersSync()
        val items = dao.getAllOrderItemsSync()
        val inRange = allOrders.filter { it.createdAt in from..to }
        val report = inRange.filter { it.status != "CANCELLED" }
        val returns = dao.getAllReturnTransactionsSync().filter { it.createdAt in from..to }
        val ordersById = allOrders.associateBy { it.id }
        val splits = report.map { it.paymentSplit() }
        val purchases = dao.getAllPurchaseInvoicesSync().filter { it.createdAt in from..to }
        val purchaseReturns = dao.getAllPurchaseReturnsSync().filter { it.createdAt in from..to }
        val cancelledSales = inRange.filter { it.status == "CANCELLED" }
        return FinancialSummary(
            ordersCount = report.size,
            grossSales = report.sumOf { it.totalAmount },
            tax = report.sumOf { it.taxAmount },
            discounts = FinancialReportCalculator.calculateTotalDiscounts(report, items),
            deliveryFees = report.sumOf { it.deliveryFee },
            foodCost = report.sumOf { it.totalFoodCost },
            cashSales = splits.sumOf { it.cash },
            cardSales = splits.sumOf { it.card },
            qrSales = splits.sumOf { it.qr },
            creditSales = splits.sumOf { it.credit },
            dineInCount = report.count { it.orderType == "DINE_IN" },
            takeawayCount = report.count { it.orderType == "TAKEAWAY" },
            deliveryCount = report.count { it.orderType == "DELIVERY" },
            expensesTotal = dao.getAllExpensesSync().filter { it.date in from..to }.sumOf { it.amount },
            purchasesTotal = purchases.filter { it.paymentStatus != "CANCELLED" }.sumOf { it.totalAmount },
            purchasesCount = purchases.count { it.paymentStatus != "CANCELLED" },
            cancelledPurchasesValue = purchases.filter { it.paymentStatus == "CANCELLED" }.sumOf { it.totalAmount },
            cancelledPurchasesCount = purchases.count { it.paymentStatus == "CANCELLED" },
            purchaseReturnsTotal = purchaseReturns.sumOf { it.totalAmount },
            purchaseReturnsCount = purchaseReturns.size,
            cancelledSalesValue = cancelledSales.sumOf { it.totalAmount },
            cancelledSalesCount = cancelledSales.size,
            salesReturnsCount = returns.size,
            totalRefunds = returns.sumOf { it.totalRefundAmount },
            refundedRevenueWithoutTax =
                returns.sumOf { r ->
                    val order = ordersById[r.orderId]
                    if (order == null) {
                        r.totalRefundAmount
                    } else {
                        RefundCalculator.calculateRefundAmountExcludingTax(order, r.totalRefundAmount)
                    }
                },
            restockedCost = FinancialReportCalculator.calculateRestockedCost(returns, items, dao.getAllReturnItemsSync()),
        )
    }

    @Test
    fun sqlSummaryMatchesInMemoryCalculationToTheQirsh() =
        runBlocking {
            seed()
            val expected = oracle()
            val actual = dao.loadReport(from, to).summary

            assertEquals(expected, actual)
            // أرقام يدوية للتأكد أن المرجع نفسه ليس صفراً
            assertEquals(7, actual.ordersCount)
            assertEquals(10_000L + 10_000L + 6_000L + 2_500L + 1_500L + 100L + 200L, actual.grossSales)
            assertEquals(500L + 100L + 200L + 50L, actual.discounts)
            assertEquals(1, actual.cancelledSalesCount)
            assertEquals(9_999L, actual.cancelledSalesValue)
            assertEquals(1, actual.purchaseReturnsCount)
            assertEquals(800L, actual.purchaseReturnsTotal)
            assertEquals(2, actual.salesReturnsCount)
            assertTrue("تكلفة ما أُعيد للمخزون موجبة", actual.restockedCost > 0L)
        }

    @Test
    fun paymentDistribution_usesStoredSplit_orFallsBackToMethodName() =
        runBlocking {
            seed()
            val s = dao.loadReport(from, to).summary
            // o1 cash 10000 | o2 3000/4000/1000/2000 | بطاقة 6000 | QR 2500 | نقدي 1500 | CASH 100 | card 200
            assertEquals(10_000L + 3_000L + 1_500L + 100L, s.cashSales)
            assertEquals(4_000L + 6_000L + 200L, s.cardSales)
            assertEquals(1_000L + 2_500L, s.qrSales)
            assertEquals(2_000L, s.creditSales)
            assertEquals(s.grossSales, s.cashSales + s.cardSales + s.qrSales + s.creditSales)
        }

    @Test
    fun listsContainOnlyTheRange_newestFirst_andIncludeCancelledOrders() =
        runBlocking {
            seed()
            val r = dao.loadReport(from, to)
            assertEquals(8, r.orders.size) // 7 غير ملغاة + 1 ملغاة
            assertEquals(r.orders.map { it.createdAt }, r.orders.map { it.createdAt }.sortedDescending())
            assertTrue(r.orders.all { it.createdAt in from..to })
            assertEquals(1, r.expenses.size)
            assertEquals(2, r.purchases.size)
            assertEquals(2, r.returns.size)
            assertEquals(listOf("PR-1"), r.purchaseReturns.map { it.returnNumber })
            assertEquals(800L, r.purchaseReturns.single().amount)
            assertEquals("مورد", r.purchaseReturns.single().supplierName)
        }

    @Test
    fun emptyRangeAndEmptyDatabase_giveZeros() =
        runBlocking {
            assertEquals(FinancialSummary(), dao.loadReport(from, to).summary)
            seed()
            assertEquals(FinancialSummary(), dao.loadReport(t0 + 1_000_000L, t0 + 2_000_000L).summary)
            assertEquals(0.0, FinancialSummary().grossMargin, 0.0)
        }

    @Test
    fun softDeletedRowsAreExcludedFromReports() =
        runBlocking {
            seed()
            val before = dao.loadReport(from, to).summary
            db.openHelper.writableDatabase.execSQL("UPDATE expenses SET deletedAt = 1 WHERE title = 'إيجار'")
            db.openHelper.writableDatabase.execSQL("UPDATE orders SET deletedAt = 1 WHERE orderNumber = 'T-1'")
            val after = dao.loadReport(from, to).summary
            assertEquals(0L, after.expensesTotal)
            assertEquals(before.ordersCount - 1, after.ordersCount)
            assertEquals(before.grossSales - 10_000L, after.grossSales)
        }

    @Test
    fun repositoryObserveReport_emitsTheSameReport() =
        runBlocking {
            seed()
            val viaFlow = PosRepository(dao).observeReport(from, to).first()
            assertEquals(dao.loadReport(from, to).summary, viaFlow.summary)
            assertEquals(dao.loadReport(from, to).orders, viaFlow.orders)
        }

    @Test
    fun largeDataset_aggregatesWithoutLoadingRows() =
        runBlocking {
            val n = 3_000
            db.runInTransaction {
                val sqlite = db.openHelper.writableDatabase
                for (i in 1..n) {
                    sqlite.execSQL(
                        "INSERT INTO orders (orderNumber, totalAmount, taxAmount, totalFoodCost, status, paymentMethod, customerName, " +
                            "customerPhone, customerAddress, orderType, deliveryFee, discountAmount, discountType, discountValue, createdAt, " +
                            "pointsEarned, pointsRedeemed, cashPaid, cardPaid, qrPaid, creditAmount, updatedAt, uuid) " +
                            "VALUES ('BULK-$i', 1000, 100, 400, 'COMPLETED', 'نقدي', 'x', '', '', 'DINE_IN', 0, 0, 'NONE', 0.0, ${t0 + i}, " +
                            "0, 0, 1000, 0, 0, 0, 1, 'bulk-uuid-$i')",
                    )
                }
            }
            val s = dao.getSalesTotals(from, t0 + n.toLong())
            assertEquals(n, s.ordersCount)
            assertEquals(n * 1_000L, s.grossSales)
            assertEquals(n * 100L, s.tax)
            assertEquals(n * 1_000L, s.cashSales)
        }
}
