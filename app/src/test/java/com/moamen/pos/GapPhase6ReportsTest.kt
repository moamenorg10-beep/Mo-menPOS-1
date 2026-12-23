package com.moamen.pos

import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.repository.PosRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/** خطة سد الفجوات، المرحلة 6: مطابقة تقارير الكاشير وطريقة الدفع وتقرير Z مع إجمالي المبيعات. */
class GapPhase6ReportsTest : StockTestBase() {
    @Test
    fun cashierPaymentAndZTotalsReconcile() =
        runBlocking {
            val repo = PosRepository(dao)
            val shiftId = dao.insertShift(Shift(shiftNumber = "S-1", cashierName = "c", openingCash = 0L))
            val customerId =
                dao.insertCustomer(
                    com.moamen.pos.data.model
                        .Customer(name = "c"),
                )
            val product = newSimpleProduct("Tea", 100.0)
            val cart = listOf(CartItem(product = product, quantity = q(1.0)))
            repo.checkoutPaid(cart)
            repo.checkout(
                cartItems = cart,
                taxRate = 0.0,
                customerId = customerId,
                shiftId = shiftId,
                cashPaid = m(5.0),
                creditAmount = m(15.0),
            )

            val total = m(40.0)
            assertEquals(total, dao.getSalesByCashier(0L, Long.MAX_VALUE).sumOf { it.total })
            val payments = dao.loadPaymentTypeSales(0L, Long.MAX_VALUE)
            val paid = payments.lines.sumOf { it.amount } + payments.legacy.let { it.cash + it.card + it.qr }
            assertEquals(total - payments.legacy.credit, paid)
            assertEquals(total, dao.getSalesByProduct(0L, Long.MAX_VALUE).sumOf { it.amount })

            val details = dao.loadZReportDetails(dao.getShiftById(shiftId)!!)
            assertEquals(0L, details.discounts)
            assertEquals(0L, details.otherTax)
        }
}
