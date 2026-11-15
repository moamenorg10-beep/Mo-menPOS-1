package com.moamen.pos

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.util.BackupHelper
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * المرحلة 7-د: تأثير التسوية على الدرج وحساب العميل ودفتر المطابقة، من خلال المرتجع الفعلي.
 * سعر الوحدة 20.00 (ثابت في `newSimpleProduct`). الفاتورة 40 = 20 كاش + 20 آجل ما لم يُذكر غير ذلك.
 */
class ReturnSettlementDaoTest : StockTestBase() {
    private suspend fun openShift(): Long = dao.insertShift(Shift(shiftNumber = "S-${System.nanoTime()}", cashierName = "كاشير", openingCash = 0L))

    private suspend fun balance(id: Long): Long = dao.getCustomerById(id)!!.creditBalance

    private suspend fun cashOutTotal(): Long = dao.getAllCashTransactionsSync().filter { it.type == "OUT" }.sumOf { it.amount }

    private suspend fun returnsOf(orderId: Long) = dao.getReturnTransactionsForOrderSync(orderId)

    /** فاتورة 40 = 20 كاش + 20 آجل لعميل جديد، ومعها وردية مفتوحة. */
    private suspend fun splitInvoice(
        repo: PosRepository,
        units: Double = 2.0,
        cash: Double = 20.0,
        credit: Double = 20.0,
    ): Triple<Long, Long, Long> {
        val shiftId = openShift()
        val customerId = dao.insertCustomer(Customer(name = "عميل"))
        val product = newSimpleProduct("Tea", 100.0)
        val orderId =
            repo.checkout(
                cartItems = listOf(CartItem(product = product, quantity = q(units))),
                taxRate = 0.0,
                customerId = customerId,
                shiftId = shiftId,
                cashPaid = m(cash),
                creditAmount = m(credit),
            )
        return Triple(orderId, customerId, shiftId)
    }

    @Test
    fun plainCashReturnWithoutCreditIsUnchanged() =
        runBlocking {
            val repo = PosRepository(dao)
            val shiftId = openShift()
            val product = newSimpleProduct("Tea", 100.0)
            val orderId =
                repo.checkout(
                    cartItems = listOf(CartItem(product = product, quantity = q(1.0))),
                    taxRate = 0.0,
                    shiftId = shiftId,
                    cashPaid = m(20.0),
                )
            val item = dao.getOrderItemsForOrderSync(orderId).single()

            assertTrue(repo.processReturn(dao.getOrderById(orderId)!!, listOf(item to q(1.0)), "اختبار", "نقدي", shiftId = shiftId) > 0L)

            assertEquals(m(20.0), returnsOf(orderId).single().settledAmount)
            assertEquals(m(20.0), cashOutTotal())
        }

    @Test
    fun cashReturnPaysOnlyTheCashPortion() =
        runBlocking {
            val repo = PosRepository(dao)
            val (orderId, customerId, shiftId) = splitInvoice(repo)
            val item = dao.getOrderItemsForOrderSync(orderId).single()

            assertTrue(repo.processReturn(dao.getOrderById(orderId)!!, listOf(item to q(2.0)), "اختبار", "نقدي", shiftId = shiftId) > 0L)

            val ret = returnsOf(orderId).single()
            assertEquals("الإيراد يُلغى كاملاً", m(40.0), ret.totalRefundAmount)
            assertEquals("الدرج يرد ما دفعه العميل فعلاً فقط", m(20.0), ret.settledAmount)
            assertEquals(m(20.0), cashOutTotal())
            assertEquals("الدين الملغي 20 انمحى", 0L, balance(customerId))
            assertTrue(dao.reconcileCustomerBalances().all { it.isConsistent })
        }

    @Test
    fun creditReturnCreditsOnlyTheCashPortionToTheAccount() =
        runBlocking {
            val repo = PosRepository(dao)
            val (orderId, customerId, shiftId) = splitInvoice(repo)
            val item = dao.getOrderItemsForOrderSync(orderId).single()

            assertTrue(
                repo.processReturn(dao.getOrderById(orderId)!!, listOf(item to q(2.0)), "اختبار", "رصيد عميل", shiftId = shiftId) > 0L,
            )

            assertEquals(m(20.0), returnsOf(orderId).single().settledAmount)
            assertEquals("له 20 (الدين 20 انمحى + 20 على الحساب)", -m(20.0), balance(customerId))
            assertTrue("لا حركة درج لاسترداد الحساب", dao.getAllCashTransactionsSync().none { it.type == "OUT" })
            assertTrue(dao.reconcileCustomerBalances().all { it.isConsistent })
        }

    @Test
    fun creditOnlyInvoiceRefundsNothingButCancelsItsDebt() =
        runBlocking {
            val repo = PosRepository(dao)
            val shiftId = openShift()
            val customerId = dao.insertCustomer(Customer(name = "عميل آجل"))
            val product = newSimpleProduct("Tea", 100.0)
            val orderId =
                repo.checkout(
                    cartItems = listOf(CartItem(product = product, quantity = q(2.0))),
                    taxRate = 0.0,
                    customerId = customerId,
                    shiftId = shiftId,
                    creditAmount = m(40.0),
                )
            val item = dao.getOrderItemsForOrderSync(orderId).single()

            assertTrue(repo.processReturn(dao.getOrderById(orderId)!!, listOf(item to q(1.0)), "اختبار", "نقدي", shiftId = shiftId) > 0L)

            assertEquals("لم يدفع شيئاً: لا نقد يُرد", 0L, returnsOf(orderId).single().settledAmount)
            assertTrue("لا حركة درج صفرية", dao.getAllCashTransactionsSync().none { it.type == "OUT" })
            assertEquals("40 - 20 (الجزء المرتجع من الدين)", m(20.0), balance(customerId))
            assertTrue(dao.reconcileCustomerBalances().all { it.isConsistent })
        }

    @Test
    fun partialReturnsSumToExactlyTheCashPortion() =
        runBlocking {
            // 3 وحدات = 60، نقد 50 وآجل 10: الآجل يُلغى على ثلاث دفعات بتقريب تراكمي
            val repo = PosRepository(dao)
            val (orderId, customerId, shiftId) = splitInvoice(repo, units = 3.0, cash = 50.0, credit = 10.0)

            repeat(3) {
                val order = dao.getOrderById(orderId)!!
                val item = dao.getOrderItemsForOrderSync(orderId).single()
                assertTrue(repo.processReturn(order, listOf(item to q(1.0)), "اختبار", "نقدي", shiftId = shiftId) > 0L)
            }

            assertEquals(m(50.0), returnsOf(orderId).sumOf { it.settledAmount })
            assertEquals(m(50.0), cashOutTotal())
            assertEquals(0L, balance(customerId))
            assertTrue(dao.reconcileCustomerBalances().all { it.isConsistent })
        }

    @Test
    fun prepaidDebtReturnedInCashLeavesTheRestAsCustomerCredit() =
        runBlocking {
            // دفع العميل الدين كله (20) ثم رجّع الفاتورة نقداً: النقد 20 (ما دفعه على الفاتورة)،
            // والـ 20 الثانية (سداد الدين) تصير رصيداً له، كما تفعل الإلغاءات (انظر cancelAfterPartialPayment)
            val repo = PosRepository(dao)
            val (orderId, customerId, shiftId) = splitInvoice(repo)
            assertTrue(repo.payCustomerDebt(customerId, m(20.0), "نقدي") > 0L)
            assertEquals(0L, balance(customerId))
            val item = dao.getOrderItemsForOrderSync(orderId).single()

            assertTrue(repo.processReturn(dao.getOrderById(orderId)!!, listOf(item to q(2.0)), "اختبار", "نقدي", shiftId = shiftId) > 0L)

            assertEquals(m(20.0), returnsOf(orderId).single().settledAmount)
            assertEquals(m(20.0), cashOutTotal())
            assertEquals(-m(20.0), balance(customerId))
            assertTrue(dao.reconcileCustomerBalances().all { it.isConsistent })
        }

    @Test
    fun backupRoundTripKeepsTheSettledAmount() =
        runBlocking {
            val repo = PosRepository(dao)
            val (orderId, _, shiftId) = splitInvoice(repo)
            val item = dao.getOrderItemsForOrderSync(orderId).single()
            assertTrue(repo.processReturn(dao.getOrderById(orderId)!!, listOf(item to q(2.0)), "اختبار", "نقدي", shiftId = shiftId) > 0L)

            val json = BackupHelper.createFullBackupJson(repo.exportFullBackupData())
            val target =
                Room
                    .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
                    .allowMainThreadQueries()
                    .build()
            try {
                PosRepository(target.posDao())
                    .restoreFullDatabase(BackupHelper.parseFullBackupJson(json, requireAllSections = true))
                val restored = target.posDao().getReturnTransactionsForOrderSync(orderId).single()
                assertEquals(m(40.0), restored.totalRefundAmount)
                assertEquals(m(20.0), restored.settledAmount)
            } finally {
                target.close()
            }
        }

    @Test
    fun cardRefundLeavesTheDrawerAloneButStillCancelsTheDebt() =
        runBlocking {
            val repo = PosRepository(dao)
            val (orderId, customerId, shiftId) = splitInvoice(repo)
            val item = dao.getOrderItemsForOrderSync(orderId).single()

            assertTrue(
                repo.processReturn(dao.getOrderById(orderId)!!, listOf(item to q(2.0)), "اختبار", "بطاقة بنكية", shiftId = shiftId) > 0L,
            )

            assertEquals(m(20.0), returnsOf(orderId).single().settledAmount)
            assertTrue(dao.getAllCashTransactionsSync().none { it.type == "OUT" })
            assertEquals(0L, balance(customerId))
            assertTrue(dao.reconcileCustomerBalances().all { it.isConsistent })
        }
}
