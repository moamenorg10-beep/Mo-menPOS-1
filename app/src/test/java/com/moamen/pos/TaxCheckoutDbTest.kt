package com.moamen.pos

import com.moamen.pos.data.model.AuditAction
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.TaxRate
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.domain.pricing.TaxCatalog
import com.moamen.pos.domain.pricing.TaxContext
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * المرحلة 1 (نموذج الضريبة): اختبار على قاعدة بيانات حقيقية في الذاكرة لـ
 * لقطة الضريبة على بنود الفاتورة، وإعفاء الفاتورة بسبب إلزامي في سجل التدقيق،
 * ومرتجع يسترد ضريبة البيع الأصلية حتى بعد تغيّر النسبة.
 * سعر المنتج الافتراضي في [newSimpleProduct] هو 20.00 (2000 قرش).
 */
class TaxCheckoutDbTest : StockTestBase() {
    private suspend fun ratesAndContext(exempt: Boolean = false): Triple<TaxRate, TaxRate, TaxContext> {
        dao.insertTaxRate(TaxRate(name = "14%", rateValue = 1400, isDefault = true))
        dao.insertTaxRate(TaxRate(name = "5%", rateValue = 500))
        val all = dao.getAllTaxRatesSync()
        val standard = all.first { it.rateValue == 1400L }
        val reduced = all.first { it.rateValue == 500L }
        val context =
            TaxContext(
                catalog = TaxCatalog(all.map { it.toSpec() }, standard.toSpec()),
                enabled = true,
                multiRate = true,
                exempt = exempt,
            )
        return Triple(standard, reduced, context)
    }

    private fun pay(
        repo: PosRepository,
        cart: List<CartItem>,
        context: TaxContext,
        total: Long,
        reason: String = "",
    ): Long =
        runBlocking {
            repo.checkout(
                cartItems = cart,
                taxRate = 0.0,
                paymentMethod = "CASH",
                cashPaid = total,
                taxContext = context,
                taxExemptReason = reason,
            )
        }

    @Test
    fun checkoutStoresTaxSnapshotOnEveryLine() =
        runBlocking {
            val repo = PosRepository(dao)
            val (_, reduced, context) = ratesAndContext()
            val a = newSimpleProduct("A", 10.0)
            val b = newSimpleProduct("B", 10.0).copy(taxRateId = reduced.id)
            val cart = listOf(CartItem(product = a, quantity = q(1.0)), CartItem(product = b, quantity = q(1.0)))

            val orderId = pay(repo, cart, context, total = 4380L)

            assertTrue(orderId > 0)
            val order = dao.getOrderById(orderId) ?: error("order missing")
            assertEquals(380L, order.taxAmount)
            assertEquals(4380L, order.totalAmount)
            val items = dao.getOrderItemsForOrderSync(orderId).sortedBy { it.id }
            assertEquals(order.taxAmount, items.sumOf { it.taxAmount })
            assertEquals(listOf(280L, 100L), items.map { it.taxAmount })
            assertEquals(listOf(1400L, 500L), items.map { it.taxValue })
            assertTrue(items.all { it.hasTaxSnapshot })
        }

    @Test
    fun exemptCheckoutNeedsReasonAndIsAudited() =
        runBlocking {
            val repo = PosRepository(dao)
            val (_, _, context) = ratesAndContext(exempt = true)
            val cart = listOf(CartItem(product = newSimpleProduct("A", 10.0), quantity = q(2.0)))

            assertEquals(-1L, pay(repo, cart, context, total = 4000L, reason = "  "))
            assertEquals(0, count("orders"))

            val orderId = pay(repo, cart, context, total = 4000L, reason = "عميل دبلوماسي")

            assertTrue(orderId > 0)
            val order = dao.getOrderById(orderId) ?: error("order missing")
            assertTrue(order.taxExempt)
            assertEquals(0L, order.taxAmount)
            val audit = dao.getAuditLogByAction(AuditAction.TAX_EXEMPT)
            assertEquals(1, audit.size)
            assertEquals(orderId, audit.single().entityId)
            assertEquals("عميل دبلوماسي", audit.single().details)
        }

    @Test
    fun returnsRefundOriginalTaxEvenAfterRateChange() =
        runBlocking {
            val repo = PosRepository(dao)
            val (standard, _, context) = ratesAndContext()
            val cart = listOf(CartItem(product = newSimpleProduct("A", 10.0), quantity = q(3.0)))
            val orderId = pay(repo, cart, context, total = 6840L)
            assertTrue(orderId > 0)

            // الضريبة تتغير بعد البيع: المرتجع يجب ألا يتأثر.
            dao.updateTaxRate(standard.copy(rateValue = 2000L, updatedAt = System.currentTimeMillis() + 1))

            val order = dao.getOrderById(orderId) ?: error("order missing")
            val line = dao.getOrderItemsForOrderSync(orderId).single()
            val first = repo.processReturn(order, listOf(line to q(1.0)), "r1", "CASH")
            assertTrue(first > 0)
            assertEquals(280L, returnedTax())
            val second = repo.processReturn(order, listOf(line to q(2.0)), "r2", "CASH")
            assertTrue(second > 0)
            assertEquals("مجموع ضريبة المرتجعات يساوي ضريبة البيع بالضبط", 840L, returnedTax())
            assertEquals(6840L, returnedTotal())
        }

    private fun returnedTax(): Long = scalar("SELECT COALESCE(SUM(refundTaxAmount),0) FROM return_items")

    private fun returnedTotal(): Long = scalar("SELECT COALESCE(SUM(totalRefundAmount),0) FROM return_transactions")

    private fun scalar(sql: String): Long =
        db.openHelper.readableDatabase.query(sql).use { c ->
            c.moveToFirst()
            c.getLong(0)
        }
}
