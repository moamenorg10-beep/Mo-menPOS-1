package com.moamen.pos

import com.moamen.pos.data.OrderPaymentSplit
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.paymentSplit
import com.moamen.pos.data.repository.PosRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** اختبارات حقيقية للدفع المجزّأ والبيع الآجل (C1). سعر المنتج 20.00 والضريبة 0 في كل الاختبارات. */
class SplitPaymentCreditSalesTest : StockTestBase() {
    private suspend fun openShift(): Long = dao.insertShift(Shift(shiftNumber = "S-${System.nanoTime()}", cashierName = "كاشير", openingCash = 0L))

    private suspend fun newCustomer(points: Int = 0): Long = dao.insertCustomer(Customer(name = "عميل آجل", points = points))

    private fun order(
        total: Long,
        cash: Long = 0L,
        card: Long = 0L,
        qr: Long = 0L,
        credit: Long = 0L,
        method: String = "CASH",
    ) = Order(
        orderNumber = "T-${System.nanoTime()}",
        totalAmount = total,
        paymentMethod = method,
        cashPaid = cash,
        cardPaid = card,
        qrPaid = qr,
        creditAmount = credit,
    )

    // ---------- الحساب الصافي (بلا قاعدة بيانات) ----------

    @Test
    fun splitUsesStoredPartsAndFallsBackToLegacyMethodOnlyWhenAllPartsAreZero() {
        val mixed = order(total = m(100.0), cash = m(50.0), credit = m(50.0), method = "CASH").paymentSplit()
        assertEquals(m(50.0), mixed.cash)
        assertEquals(m(50.0), mixed.credit)
        assertEquals(m(100.0), mixed.total)

        assertEquals(OrderPaymentSplit(m(30.0), 0L, 0L, 0L), order(total = m(30.0), method = "نقدي").paymentSplit())
        assertEquals(OrderPaymentSplit(0L, m(30.0), 0L, 0L), order(total = m(30.0), method = "فيزا").paymentSplit())
        assertEquals(OrderPaymentSplit(0L, 0L, m(30.0), 0L), order(total = m(30.0), method = "QR").paymentSplit())
    }

    @Test
    fun derivedMethodIsSingleMethodOrMixed() {
        assertEquals("نقدي", OrderPaymentSplit.deriveMethod(100L, 0L, 0L, 0L, "QR"))
        assertEquals("بطاقة", OrderPaymentSplit.deriveMethod(0L, 100L, 0L, 0L, "نقدي"))
        assertEquals("آجل", OrderPaymentSplit.deriveMethod(0L, 0L, 0L, 100L, "نقدي"))
        assertEquals("مختلط", OrderPaymentSplit.deriveMethod(50L, 0L, 0L, 50L, "نقدي"))
    }

    @Test
    fun proportionDoesNotOverflowOnLargeAmounts() {
        val big = 9_000_000_000_000L
        assertEquals(big / 2, OrderPaymentSplit.proportion(big, 1L, 2L))
        assertEquals(0L, OrderPaymentSplit.proportion(big, 0L, 2L))
        assertEquals(0L, OrderPaymentSplit.proportion(big, 1L, 0L))
    }

    // ---------- PosRepository.checkout ----------

    @Test
    fun checkoutRejectsCreditWithoutRegisteredCustomer() =
        runBlocking {
            val repo = PosRepository(dao)
            val product = newSimpleProduct("Tea", 10.0)
            val cart = listOf(CartItem(product = product, quantity = q(1.0)))
            assertEquals(-1L, repo.checkout(cartItems = cart, taxRate = 0.0, creditAmount = m(20.0)))
            assertEquals(-1L, repo.checkout(cartItems = cart, taxRate = 0.0, creditAmount = m(20.0), customerId = 9999L))
            assertEquals(0, count("orders"))
        }

    @Test
    fun checkoutUpdatesCreditBalanceAtomicallyAndDerivesMethod() =
        runBlocking {
            val repo = PosRepository(dao)
            val shiftId = openShift()
            val customerId = newCustomer()
            val product = newSimpleProduct("Tea", 10.0)
            val orderId =
                repo.checkout(
                    cartItems = listOf(CartItem(product = product, quantity = q(1.0))),
                    taxRate = 0.0,
                    paymentMethod = "CASH",
                    customerId = customerId,
                    shiftId = shiftId,
                    cashPaid = m(5.0),
                    creditAmount = m(15.0),
                )
            assertTrue(orderId > 0L)
            assertEquals(m(15.0), dao.getCustomerById(customerId)?.creditBalance)
            val saved = dao.getOrderById(orderId)!!
            assertEquals("مختلط", saved.paymentMethod)
            assertEquals(m(5.0), saved.cashPaid)
            assertEquals(m(15.0), saved.creditAmount)
            // الخزينة تسجل الجزء النقدي فقط
            val sale = dao.getAllCashTransactionsSync().single { it.category == "SALE" }
            assertEquals(m(5.0), sale.amount)
        }

    @Test
    fun failedCheckoutLeavesCreditBalanceUntouched() =
        runBlocking {
            val repo = PosRepository(dao)
            val customerId = newCustomer()
            val product = newSimpleProduct("Tea", 10.0)
            // 11 قطعة والمخزون 10 ⇒ فشل الخصم ⇒ rollback كامل
            val result =
                repo.checkout(
                    cartItems = listOf(CartItem(product = product, quantity = q(11.0))),
                    taxRate = 0.0,
                    customerId = customerId,
                    creditAmount = m(220.0),
                )
            assertEquals(-1L, result)
            assertEquals(0L, dao.getCustomerById(customerId)?.creditBalance)
            assertEquals(0, count("orders"))
        }

    @Test
    fun disabledLoyaltyRejectsRedemptionAndEarnsNoPoints() =
        runBlocking {
            val repo = PosRepository(dao)
            val customerId = newCustomer(points = 100)
            val product = newSimpleProduct("Tea", 10.0)
            val orderId =
                repo.checkout(
                    cartItems = listOf(CartItem(product = product, quantity = q(1.0))),
                    taxRate = 0.0,
                    customerId = customerId,
                    cashPaid = m(20.0),
                    enableLoyaltyPoints = false,
                )
            assertTrue(orderId > 0L)
            assertEquals(0, dao.getOrderById(orderId)!!.pointsEarned)
            assertEquals(100, dao.getCustomerById(customerId)?.points)
        }

    // ---------- الإلغاء والمرتجع ----------

    @Test
    fun cancelReversesFullCreditAndRefundsOnlyCashPortion() =
        runBlocking {
            val repo = PosRepository(dao)
            val shiftId = openShift()
            val customerId = newCustomer()
            val product = newSimpleProduct("Tea", 10.0)
            val orderId =
                repo.checkout(
                    cartItems = listOf(CartItem(product = product, quantity = q(1.0))),
                    taxRate = 0.0,
                    customerId = customerId,
                    shiftId = shiftId,
                    cashPaid = m(5.0),
                    creditAmount = m(15.0),
                )
            assertEquals(m(15.0), dao.getCustomerById(customerId)?.creditBalance)

            assertTrue(dao.executeCancelOrderTransaction(orderId))
            assertEquals(0L, dao.getCustomerById(customerId)?.creditBalance)
            val out = dao.getAllCashTransactionsSync().single { it.type == "OUT" }
            assertEquals(m(5.0), out.amount)
        }

    @Test
    fun partialReturnReversesCreditProportionally() =
        runBlocking {
            val repo = PosRepository(dao)
            val shiftId = openShift()
            val customerId = newCustomer()
            val product = newSimpleProduct("Tea", 10.0)
            // فاتورة 40 = 20 كاش + 20 آجل
            val orderId =
                repo.checkout(
                    cartItems = listOf(CartItem(product = product, quantity = q(2.0))),
                    taxRate = 0.0,
                    customerId = customerId,
                    shiftId = shiftId,
                    cashPaid = m(20.0),
                    creditAmount = m(20.0),
                )
            assertEquals(m(20.0), dao.getCustomerById(customerId)?.creditBalance)

            val order = dao.getOrderById(orderId)!!
            val item = dao.getOrderItemsForOrderSync(orderId).single()
            val returnId = repo.processReturn(order, listOf(item to q(1.0)), "اختبار", "نقدي", shiftId = shiftId)
            assertTrue(returnId > 0L)
            // مرتجع نصف الفاتورة ⇒ يُعكس نصف الدين
            assertEquals(m(10.0), dao.getCustomerById(customerId)?.creditBalance)
            // والنقد الذي يخرج من الدرج هو نصف النقد المدفوع فقط (10)، لا قيمة المرتجع كاملة (20)
            assertEquals(m(10.0), dao.getAllCashTransactionsSync().single { it.type == "OUT" }.amount)
        }

    // ---------- سداد الدين ----------

    @Test
    fun customerPaymentReducesBalanceAndRecordsCashIn() =
        runBlocking {
            val repo = PosRepository(dao)
            val shiftId = openShift()
            val customerId = newCustomer()
            val product = newSimpleProduct("Tea", 10.0)
            repo.checkout(
                cartItems = listOf(CartItem(product = product, quantity = q(1.0))),
                taxRate = 0.0,
                customerId = customerId,
                shiftId = shiftId,
                creditAmount = m(20.0),
            )

            assertTrue(repo.payCustomerDebt(customerId, m(8.0), "نقدي") > 0L)
            assertEquals(m(12.0), dao.getCustomerById(customerId)?.creditBalance)
            val cashIn = dao.getAllCashTransactionsSync().single { it.category == "CUSTOMER_PAYMENT" }
            assertEquals("IN", cashIn.type)
            assertEquals(m(8.0), cashIn.amount)
            assertEquals(1, dao.getAllCustomerPaymentsSync().size)

            // سداد بالبطاقة لا يدخل الدرج
            assertTrue(repo.payCustomerDebt(customerId, m(2.0), "بطاقة") > 0L)
            assertEquals(1, dao.getAllCashTransactionsSync().count { it.category == "CUSTOMER_PAYMENT" })
        }

    @Test
    fun customerPaymentRejectsInvalidAmountsAndMissingShift() =
        runBlocking {
            val repo = PosRepository(dao)
            val customerId = dao.insertCustomer(Customer(name = "مدين", creditBalance = m(10.0)))

            // لا وردية مفتوحة
            assertEquals(-1L, repo.payCustomerDebt(customerId, m(5.0), "نقدي"))
            openShift()
            assertEquals(-1L, repo.payCustomerDebt(customerId, 0L, "نقدي"))
            assertEquals(-1L, repo.payCustomerDebt(customerId, -m(1.0), "نقدي"))
            assertEquals(-1L, repo.payCustomerDebt(customerId, m(10.0) + 1L, "نقدي"))
            assertEquals(-1L, repo.payCustomerDebt(9999L, m(1.0), "نقدي"))
            assertEquals(m(10.0), dao.getCustomerById(customerId)?.creditBalance)
            assertEquals(0, dao.getAllCustomerPaymentsSync().size)

            // السداد الكامل مسموح
            assertTrue(repo.payCustomerDebt(customerId, m(10.0), "نقدي") > 0L)
            assertEquals(0L, dao.getCustomerById(customerId)?.creditBalance)
        }
}
