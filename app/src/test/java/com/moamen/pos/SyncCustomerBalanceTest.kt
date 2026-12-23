package com.moamen.pos

import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.sync.SyncMergeEngine
import com.moamen.pos.sync.recalculateDerivedBalances
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/** إعادة حساب رصيد العميل بعد المزامنة يجب أن تطابق الرصيد المحلي بعد المرتجعات. */
class SyncCustomerBalanceTest : StockTestBase() {
    @Test
    fun cashReturnOfCreditInvoiceKeepsCancelledDebtCancelled() = assertRecalculationKeepsBalance("نقدي", expected = m(10.0))

    @Test
    fun returnToCustomerAccountIsCounted() = assertRecalculationKeepsBalance("رصيد عميل", expected = m(0.0))

    /** فاتورة 40 = 20 كاش + 20 آجل، ثم يرتجع نصفها. */
    private fun assertRecalculationKeepsBalance(
        method: String,
        expected: Long,
    ) = runBlocking {
        val repo = PosRepository(dao)
        val shiftId = dao.insertShift(Shift(shiftNumber = "S-1", cashierName = "c", openingCash = m(100.0)))
        val customerId = dao.insertCustomer(Customer(name = "عميل"))
        val product = newSimpleProduct("Tea", 100.0)
        val orderId =
            repo.checkout(
                cartItems = listOf(CartItem(product = product, quantity = q(2.0))),
                taxRate = 0.0,
                customerId = customerId,
                shiftId = shiftId,
                cashPaid = m(20.0),
                creditAmount = m(20.0),
            )
        val item = dao.getOrderItemsForOrderSync(orderId).single()
        repo.processReturn(dao.getOrderById(orderId)!!, listOf(item to q(1.0)), "اختبار", method, shiftId = shiftId)
        assertEquals(expected, dao.getCustomerById(customerId)!!.creditBalance)

        SyncMergeEngine(db).recalculateDerivedBalances(
            db.openHelper.writableDatabase,
            emptySet(),
            emptySet(),
            setOf(customerId),
            emptySet(),
        )

        assertEquals(expected, dao.getCustomerById(customerId)!!.creditBalance)
    }
}
