package com.moamen.pos

import com.moamen.pos.data.ShiftCashCalculator
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.BackupHelper
import com.moamen.pos.util.Money
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class CriticalFixesTest : StockTestBase() {
    @Test
    fun vatPercentIsConvertedToFraction() {
        assertEquals(0.14, AppSettings(enableVatTax = true, vatRatePercent = 14.0).taxRate, 1e-9)
        assertEquals(0.0, AppSettings(enableVatTax = false, vatRatePercent = 14.0).taxRate, 1e-9)
    }

    @Test
    fun checkoutSucceedsWithDefaultVatSettings() =
        runBlocking {
            val repo = PosRepository(dao)
            val product = newSimpleProduct("Tea", 10.0) // price = 20.0
            val orderId =
                repo.checkoutPaid(
                    cartItems = listOf(CartItem(product = product, quantity = q(2.0))),
                    taxRate = AppSettings().taxRate,
                    paymentMethod = "CASH",
                )
            assertTrue("checkout must not be rejected with the default 14% VAT", orderId > 0)
            val order = dao.getOrderById(orderId) ?: throw AssertionError("Order with id $orderId should not be null")
            val subtotal = Money.fromPounds(40.0)
            val expectedTax = Money.calculateTax(subtotal, 14.0)
            assertEquals(expectedTax, order.taxAmount)
            assertEquals(subtotal + expectedTax, order.totalAmount)
        }

    @Test
    fun checkoutRejectsPaymentThatDoesNotMatchTotal() =
        runBlocking {
            val repo = PosRepository(dao)
            val product = newSimpleProduct("Tea", 10.0) // price = 20.0
            val cart = listOf(CartItem(product = product, quantity = q(1.0)))
            val stockItemId = product.stockItemId ?: 0L

            // بدون أي دفع
            assertEquals(-1L, repo.checkout(cartItems = cart, taxRate = 0.0, paymentMethod = "CASH"))
            // ناقص قرش واحد
            assertEquals(-1L, repo.checkout(cartItems = cart, taxRate = 0.0, paymentMethod = "CASH", cashPaid = m(20.0) - 1L))
            // زائد قرش واحد
            assertEquals(-1L, repo.checkout(cartItems = cart, taxRate = 0.0, paymentMethod = "CASH", cashPaid = m(20.0) + 1L))
            assertEquals(0, count("orders"))
            assertEquals(q(10.0), dao.getStockItemById(stockItemId)?.stockQuantity ?: 0L)

            // دفع مجزّأ مجموعه يساوي الإجمالي تمامًا
            val orderId =
                repo.checkout(
                    cartItems = cart,
                    taxRate = 0.0,
                    paymentMethod = "CASH",
                    cashPaid = m(5.0),
                    cardPaid = m(10.0),
                    qrPaid = m(5.0),
                )
            assertTrue(orderId > 0L)
            assertEquals(1, count("orders"))
            assertEquals(q(9.0), dao.getStockItemById(stockItemId)?.stockQuantity ?: 0L)
        }

    @Test
    fun refundedOrdersStillCountAsShiftSales() {
        assertTrue(ShiftCashCalculator.countsAsShiftSale("COMPLETED"))
        assertTrue(ShiftCashCalculator.countsAsShiftSale("PARTIALLY_REFUNDED"))
        assertTrue(ShiftCashCalculator.countsAsShiftSale("REFUNDED"))
        assertFalse(ShiftCashCalculator.countsAsShiftSale("CANCELLED"))
    }

    @Test
    fun expectedCashAfterPartialRefundIsSaleMinusRefund() {
        val expected =
            ShiftCashCalculator.calculateExpectedCash(
                openingCash = m(100.0),
                cashSales = m(200.0),
                cashReturns = m(50.0),
                expenses = m(0.0),
                cashTransactions = emptyList(),
            )
        assertEquals(m(250.0), expected)
    }

    @Test
    fun strictRestoreRejectsBackupMissingSections() {
        try {
            BackupHelper.parseFullBackupJson("""{"version": 1}""", requireAllSections = true)
            fail("Expected IllegalArgumentException for a backup without its data sections")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message?.contains("orders") == true)
        }
    }

    @Test
    fun strictRestoreAcceptsFullExport() =
        runBlocking {
            val json = BackupHelper.createFullBackupJson(PosRepository(dao).exportFullBackupData())
            val parsed = BackupHelper.parseFullBackupJson(json, requireAllSections = true)
            assertEquals(BackupHelper.FORMAT_VERSION, parsed.version)
        }
}
