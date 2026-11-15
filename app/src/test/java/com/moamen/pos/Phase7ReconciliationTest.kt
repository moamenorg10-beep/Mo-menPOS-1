package com.moamen.pos

import com.moamen.pos.data.model.AuditAction
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchaseItem
import com.moamen.pos.data.model.PurchasePaymentStatus
import com.moamen.pos.data.model.PurchasePaymentType
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.data.repository.PosRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * المرحلة 7-ج: رصيد العميل المخزَّن يطابق دفتر الحركات بعد كل تدفق حقيقي (بيع آجل، سداد، مرتجع، إلغاء، استرداد على الحساب).
 * الرصيد موقَّع: موجب = عليه، سالب = له. سعر المنتج 20.00 والضريبة 0.
 */
class Phase7ReconciliationTest : StockTestBase() {
    private suspend fun openShift(): Long = dao.insertShift(Shift(shiftNumber = "S-${System.nanoTime()}", cashierName = "كاشير", openingCash = 0L))

    private suspend fun balance(id: Long): Long = dao.getCustomerById(id)!!.creditBalance

    @Test
    fun balancesMatchTheLedger_afterSaleReturnCancelPaymentAndCreditRefund() =
        runBlocking {
            val repo = PosRepository(dao)
            val shiftId = openShift()
            val customerId = dao.insertCustomer(Customer(name = "عميل آجل"))
            dao.insertCustomer(Customer(name = "بلا حركة"))
            val product = newSimpleProduct("Tea", 100.0)

            // 1) فاتورة 40 = 20 كاش + 20 آجل، سداد 8، مرتجع نصفها نقداً (يُعكس نصف الآجل = 10)
            val o1 =
                repo.checkout(
                    cartItems = listOf(CartItem(product = product, quantity = q(2.0))),
                    taxRate = 0.0,
                    customerId = customerId,
                    shiftId = shiftId,
                    cashPaid = m(20.0),
                    creditAmount = m(20.0),
                )
            assertTrue(repo.payCustomerDebt(customerId, m(8.0), "نقدي") > 0L)
            val order1 = dao.getOrderById(o1)!!
            val item1 = dao.getOrderItemsForOrderSync(o1).single()
            assertTrue(repo.processReturn(order1, listOf(item1 to q(1.0)), "اختبار", "نقدي", shiftId = shiftId) > 0L)
            assertEquals(m(2.0), balance(customerId)) // 20 - 8 - 10
            // العميل دفع 10 كاش على نصف الفاتورة فقط، فالدرج يرد 10 (لا 20): الـ 10 الأخرى دين ملغى لم يُدفع
            assertEquals(m(10.0), dao.getAllCashTransactionsSync().single { it.type == "OUT" }.amount)

            // 2) فاتورة آجل 20 ثم إلغاؤها: لا أثر
            val o2 =
                repo.checkout(
                    cartItems = listOf(CartItem(product = product, quantity = q(1.0))),
                    taxRate = 0.0,
                    customerId = customerId,
                    shiftId = shiftId,
                    creditAmount = m(20.0),
                )
            assertTrue(dao.executeCancelOrderTransaction(o2))
            assertEquals(m(2.0), balance(customerId))

            // 3) فاتورة آجل 40 (لم يدفع العميل شيئاً) ومرتجع نصفها على حساب العميل.
            // الدين الملغي 20 فقط، ولا شيء يُردّ للعميل لأنه لم يدفع: الرصيد 2 + 40 - 20 = 22 (لا 2)
            val o3 =
                repo.checkout(
                    cartItems = listOf(CartItem(product = product, quantity = q(2.0))),
                    taxRate = 0.0,
                    customerId = customerId,
                    shiftId = shiftId,
                    creditAmount = m(40.0),
                )
            val order3 = dao.getOrderById(o3)!!
            val item3 = dao.getOrderItemsForOrderSync(o3).single()
            assertTrue(repo.processReturn(order3, listOf(item3 to q(1.0)), "اختبار", "رصيد عميل", shiftId = shiftId) > 0L)
            assertEquals(m(22.0), balance(customerId))
            assertEquals(0L, dao.getReturnTransactionsForOrderSync(o3).single().settledAmount)

            val checks = dao.reconcileCustomerBalances()
            assertEquals(2, checks.size)
            assertTrue("كل الأرصدة مطابقة: $checks", checks.all { it.isConsistent })
            assertEquals(balance(customerId), checks.single { it.customerId == customerId }.stored)
        }

    @Test
    fun creditRefundGoesToTheCustomersFavour_notAgainstHim() =
        runBlocking {
            val repo = PosRepository(dao)
            val shiftId = openShift()
            val customerId = dao.insertCustomer(Customer(name = "عميل نقدي مسجَّل"))
            val product = newSimpleProduct("Tea", 100.0)
            val orderId =
                repo.checkout(
                    cartItems = listOf(CartItem(product = product, quantity = q(1.0))),
                    taxRate = 0.0,
                    customerId = customerId,
                    shiftId = shiftId,
                    cashPaid = m(20.0),
                )
            val order = dao.getOrderById(orderId)!!
            val item = dao.getOrderItemsForOrderSync(orderId).single()

            assertTrue(repo.processReturn(order, listOf(item to q(1.0)), "اختبار", "رصيد عميل", shiftId = shiftId) > 0L)

            assertEquals("له 20.00 (سالب)", -m(20.0), balance(customerId))
            assertTrue(dao.reconcileCustomerBalances().all { it.isConsistent })
        }

    @Test
    fun cancelAfterPartialPayment_doesNotClampTheBalanceAtZero() =
        runBlocking {
            val repo = PosRepository(dao)
            val shiftId = openShift()
            val customerId = dao.insertCustomer(Customer(name = "عميل"))
            val product = newSimpleProduct("Tea", 100.0)
            val orderId =
                repo.checkout(
                    cartItems = listOf(CartItem(product = product, quantity = q(1.0))),
                    taxRate = 0.0,
                    customerId = customerId,
                    shiftId = shiftId,
                    creditAmount = m(20.0),
                )
            assertTrue(repo.payCustomerDebt(customerId, m(15.0), "نقدي") > 0L)
            assertEquals(m(5.0), balance(customerId))

            assertTrue(dao.executeCancelOrderTransaction(orderId))

            assertEquals("دفع 15 ثم أُلغيت فاتورته: له 15", -m(15.0), balance(customerId))
            assertTrue(dao.reconcileCustomerBalances().all { it.isConsistent })
        }

    @Test
    fun reconciliationExposesATamperedBalance() =
        runBlocking {
            val customerId = dao.insertCustomer(Customer(name = "عميل"))
            assertTrue(dao.reconcileCustomerBalances().single().isConsistent)

            dao.updateCustomerCreditBalance(customerId, 500L)

            val check = dao.reconcileCustomerBalances().single()
            assertEquals(500L, check.difference)
            assertEquals(false, check.isConsistent)
        }

    @Test
    fun supplierPaymentIsAudited() =
        runBlocking {
            val supplierId = dao.insertSupplier(Supplier(name = "مورد", balance = m(50.0)))

            assertTrue(dao.paySupplierDebt(supplierId, m(20.0), "دفعة"))

            val entry = dao.getAllAuditLogSync().single { it.action == AuditAction.SUPPLIER_PAYMENT }
            assertEquals(supplierId, entry.entityId)
            assertEquals("${m(50.0)}", entry.beforeValue)
            assertEquals("${m(30.0)}", entry.afterValue)
        }

    @Test
    fun reconcileSupplierBalances_matchesMovements() =
        runBlocking {
            val supplierId = dao.insertSupplier(Supplier(name = "مورد أقمشة", balance = 0L))
            val p = newSimpleProduct("قماش قطني", 10.0, 20.0)

            // 1. فاتورة شراء بـ 500 مدفوع منها 200 (آجل 300)
            val invoiceId =
                dao.executePurchaseTransaction(
                    invoice =
                        PurchaseInvoice(
                            invoiceNumber = "PUR-${System.nanoTime()}",
                            supplierId = supplierId,
                            supplierName = "مورد أقمشة",
                            totalAmount = m(500.0),
                            paidAmount = m(200.0),
                            paymentType = PurchasePaymentType.CASH,
                            paymentStatus = PurchasePaymentStatus.PARTIAL,
                        ),
                    items =
                        listOf(
                            PurchaseItem(
                                purchaseInvoiceId = 0L,
                                stockItemId = p.stockItemId!!,
                                itemName = "قماش قطني",
                                unit = "متر",
                                quantity = q(50.0),
                                unitCostMilli = m(10.0) * 1000L,
                                totalCost = m(500.0),
                            ),
                        ),
                )
            assertTrue(invoiceId > 0L)
            var checks = dao.reconcileSupplierBalances()
            var check = checks.single { it.supplierId == supplierId }
            assertEquals(m(300.0), check.stored)
            assertEquals(m(300.0), check.expected)
            assertTrue(check.isConsistent)

            // 2. سداد دفعة بقيمة 100
            assertTrue(dao.paySupplierDebt(supplierId, m(100.0), "سداد جزئي"))
            checks = dao.reconcileSupplierBalances()
            check = checks.single { it.supplierId == supplierId }
            assertEquals(m(200.0), check.stored)
            assertEquals(m(200.0), check.expected)
            assertTrue(check.isConsistent)

            // 3. أي عبث مباشر بالرصيد يُكتشف فوراً
            val currentSupplier = dao.getSupplierById(supplierId)!!
            dao.updateSupplier(currentSupplier.copy(balance = m(250.0)))
            checks = dao.reconcileSupplierBalances()
            check = checks.single { it.supplierId == supplierId }
            assertEquals(m(50.0), check.difference)
            assertEquals(false, check.isConsistent)
        }
}
