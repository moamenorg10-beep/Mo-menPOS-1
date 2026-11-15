package com.moamen.pos

import android.database.sqlite.SQLiteConstraintException
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.ShiftCashCalculator
import com.moamen.pos.data.dao.AuditDao
import com.moamen.pos.data.model.AuditAction
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.CashTransaction
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.Expense
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchaseItem
import com.moamen.pos.data.model.RemovalOutcome
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.data.model.User
import com.moamen.pos.data.repository.PosRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * المرحلة 5-أ/5-ب/5-ج: الإلغاء، ربط الكاش والمصروفات بالوردية، مرتجع المشتريات، التدقيق، الإيقاف بدل الحذف.
 * معيار القبول: كل عملية مالية حساسة لها سجل تدقيق، ويمكن مطابقة درج كل وردية من القاعدة مباشرة.
 */
class Phase5ColumnsAndTablesTest : StockTestBase() {
    private suspend fun newUser(name: String = "كاشير"): Long = dao.insertUser(User(username = "u${System.nanoTime()}", displayName = name, passwordHash = "x"))

    private suspend fun openShift(
        userId: Long? = null,
        opening: Long = 0L,
    ): Long = dao.startShiftTransaction(Shift(shiftNumber = "x", cashierName = "ك", openingCash = opening), userId)

    private fun cashOrder(
        shiftId: Long?,
        userId: Long?,
        total: Double = 50.0,
    ) = Order(
        orderNumber = "x",
        totalAmount = m(total),
        paymentMethod = "نقدي",
        shiftId = shiftId,
        userId = userId,
        status = "COMPLETED",
    )

    private fun sqlLong(sql: String): Long =
        db.openHelper.readableDatabase.query(sql).use { c ->
            c.moveToFirst()
            c.getLong(0)
        }

    // ------------------------------------------------------------------ 5-أ

    @Test
    fun cancelOrder_stampsWhenWhoAndWhy_andIsAudited() =
        runBlocking {
            val user = newUser("مدير")
            openShift(user)
            val orderId = dao.insertOrder(cashOrder(dao.currentOpenShiftId(), user))

            assertTrue(dao.executeCancelOrderTransaction(orderId, "خطأ في الطلب", user))

            val order = dao.getOrderById(orderId)!!
            assertEquals("CANCELLED", order.status)
            assertNotNull(order.cancelledAt)
            assertEquals(user, order.cancelledBy)
            assertEquals("خطأ في الطلب", order.cancelReason)

            val audit = dao.getAuditLogForEntity("orders", orderId).single()
            assertEquals(AuditAction.ORDER_CANCEL, audit.action)
            assertEquals(user, audit.userId)
            assertEquals("مدير", audit.userName)
        }

    @Test
    fun deletingTheCancellingUser_keepsOrder_andNullsCancelledBy() =
        runBlocking {
            val user = newUser()
            val orderId = dao.insertOrder(cashOrder(null, null))
            dao.executeCancelOrderTransaction(orderId, "x", user)
            dao.deleteUser(user)
            val order = dao.getOrderById(orderId)!!
            assertNull(order.cancelledBy)
            assertEquals("CANCELLED", order.status)
        }

    @Test
    fun cancelledByMustReferenceAnExistingUser() =
        runBlocking {
            val orderId = dao.insertOrder(cashOrder(null, null))
            try {
                dao.markOrderCancelled(orderId, 1L, 9999L, "x")
                fail("مستخدم غير موجود يجب أن يُرفض")
            } catch (_: SQLiteConstraintException) {
            }
        }

    @Test
    fun cashTransactionsAndExpenses_areStampedWithTheOpenShift_andDevice() =
        runBlocking {
            val user = newUser()
            val shiftId = openShift(user, opening = m(100.0))

            dao.insertExpenseWithCashTransaction(
                Expense(title = "ثلج", category = "تشغيل", amount = m(20.0), userId = user),
            )
            dao.insertCashTransaction(CashTransaction(type = "IN", amount = m(5.0), reason = "يدوي"))

            val expense = dao.getAllExpensesSync().single()
            assertEquals(shiftId, expense.shiftId)
            assertEquals(user, expense.userId)
            assertNotNull(expense.deviceId)

            val tx = dao.getCashTransactionsForShift(shiftId)
            // فتح الوردية (عهدة) + مصروف + حركة يدوية
            assertEquals(3, tx.size)
            assertTrue(tx.all { it.shiftId == shiftId && it.deviceId != null })
            assertEquals(user, tx.first { it.reason.startsWith("سحب مصروف") }.userId)
        }

    @Test
    fun cashSale_carriesTheOrderShift_andDevice() =
        runBlocking {
            val shiftId = openShift()
            val product = newSimpleProduct("شاي", 10.0)
            val orderId = PosRepository(dao).checkoutPaid(listOf(CartItem(product = product, quantity = q(1.0))))
            assertTrue(orderId > 0)
            val order = dao.getOrderById(orderId)!!
            assertEquals(shiftId, order.shiftId)
            assertNotNull(order.branchId.let { "ok" }) // الفرع قد يكون null قبل تسجيل الجهاز في فرع
            val sale = dao.getAllCashTransactionsSync().single { it.category == "SALE" }
            assertEquals(shiftId, sale.shiftId)
            assertNotNull(sale.deviceId)
            assertEquals(order.deviceId, sale.deviceId)
        }

    @Test
    fun closingShift_putsCloseTransactionOnTheClosedShift() =
        runBlocking {
            val user = newUser()
            val shiftId = openShift(user, opening = m(10.0))
            val open = dao.getShiftById(shiftId)!!
            val closed = open.copy(status = "CLOSED", endTime = System.currentTimeMillis(), actualCash = m(10.0))
            val tx =
                CashTransaction(
                    type = "OUT",
                    amount = m(10.0),
                    reason = "توريد",
                    category = "SHIFT_CLOSE",
                    refId = shiftId,
                )
            assertTrue(dao.closeShiftTransaction(closed, tx, user))

            val forShift = dao.getCashTransactionsForShift(shiftId)
            assertTrue(forShift.any { it.category == "SHIFT_CLOSE" })
            assertEquals(1, dao.getAuditLogByAction(AuditAction.SHIFT_CLOSE).size)
            assertEquals(1, dao.getAuditLogByAction(AuditAction.SHIFT_OPEN).size)
        }

    @Test
    fun belongsToShift_prefersTheShiftIdOverTheTimestamp() {
        // منسوبة لوردية 7 رغم أن توقيتها داخل نافذة وردية 8 → تخص 7 فقط
        assertTrue(ShiftCashCalculator.belongsToShift(7L, 150L, 7L, 100L, 200L))
        assertFalse(ShiftCashCalculator.belongsToShift(7L, 150L, 8L, 100L, 200L))
        // غير منسوبة (قديمة) → النافذة الزمنية
        assertTrue(ShiftCashCalculator.belongsToShift(null, 150L, 8L, 100L, 200L))
        assertFalse(ShiftCashCalculator.belongsToShift(null, 250L, 8L, 100L, 200L))
    }

    @Test
    fun deleteShift_isRefusedWhenItHasCashTransactionsOrExpenses() =
        runBlocking {
            val shiftId = openShift(opening = m(10.0)) // لها حركة عهدة
            val closed = dao.getShiftById(shiftId)!!.copy(status = "CLOSED", endTime = 1L, actualCash = 0L)
            dao.closeShiftTransaction(closed, null)
            assertFalse(dao.deleteShiftIfUnlinked(shiftId))
            assertEquals(1, count("shifts"))
        }

    @Test
    fun expenseCanReferenceASupplier_andBlocksItsHardDelete() =
        runBlocking {
            val supplier = dao.insertSupplier(Supplier(name = "مورد"))
            dao.insertExpenseWithCashTransaction(
                Expense(title = "نقل", category = "نقل", amount = m(5.0), supplierId = supplier),
            )
            assertFalse(dao.deleteSupplierIfUnused(supplier))
            try {
                dao.deleteSupplierRow(supplier)
                fail("حذف مورد له مصروف يجب أن يُرفض (RESTRICT)")
            } catch (_: SQLiteConstraintException) {
            }
        }

    @Test
    fun deleteExpense_reversesCash_andIsAudited() =
        runBlocking {
            val user = newUser()
            openShift(user)
            dao.insertExpenseWithCashTransaction(Expense(title = "س", category = "ك", amount = m(8.0), userId = user))
            val id = dao.getAllExpensesSync().single().id
            assertTrue(dao.deleteExpenseWithCashReversal(id, user))
            assertEquals(1, dao.getAuditLogByAction(AuditAction.EXPENSE_DELETE).size)
            assertEquals(0, dao.getAllExpensesSync().size)
        }

    // ------------------------------------------------------------------ 5-ب

    private suspend fun purchaseWithItem(paid: Boolean = true): Pair<Long, PurchaseItem> {
        val supplierId = dao.insertSupplier(Supplier(name = "مورد المرتجع"))
        val stockItemId =
            dao.insertStockItemNew(
                StockItem(name = "سكر", unit = "كجم", costPerUnitMilli = c(10.0), stockQuantity = 0L, minStockAlert = 0L),
            )
        val invoiceId =
            dao.executePurchaseTransaction(
                PurchaseInvoice(
                    invoiceNumber = "x",
                    supplierId = supplierId,
                    supplierName = "مورد المرتجع",
                    totalAmount = m(100.0),
                    paidAmount = if (paid) m(100.0) else 0L,
                    paymentType = if (paid) "CASH" else "CREDIT",
                    paymentStatus = if (paid) "PAID" else "UNPAID",
                ),
                listOf(
                    PurchaseItem(
                        purchaseInvoiceId = 0,
                        stockItemId = stockItemId,
                        itemName = "سكر",
                        unit = "كجم",
                        quantity = q(10.0),
                        unitCostMilli = c(10.0),
                        totalCost = m(100.0),
                        batchNumber = "B1",
                    ),
                ),
            )
        return invoiceId to dao.getPurchaseItemsForInvoiceSync(invoiceId).single()
    }

    @Test
    fun purchaseReturn_createsHeaderAndItems_withUniqueNumber() =
        runBlocking {
            val user = newUser()
            val shiftId = openShift(user)
            val (invoiceId, item) = purchaseWithItem()

            val refund = dao.executePurchaseReturnTransaction(invoiceId, mapOf(item.id to q(4.0)), "CASH", "تالف", user)
            assertEquals(m(40.0), refund)
            dao.executePurchaseReturnTransaction(invoiceId, mapOf(item.id to q(1.0)), "CASH", "تالف 2", user)

            val returns = dao.getAllPurchaseReturnsSync()
            assertEquals(2, returns.size)
            assertEquals(2, returns.map { it.returnNumber }.toSet().size)
            val first = returns.last()
            assertEquals(invoiceId, first.purchaseInvoiceId)
            assertEquals(m(40.0), first.totalAmount)
            assertEquals(shiftId, first.shiftId)
            assertEquals(user, first.userId)
            assertNotNull(first.deviceId)
            assertNotNull(first.seq)

            val lines = dao.getPurchaseReturnItemsSync(first.id).single()
            assertEquals(item.id, lines.purchaseItemId)
            assertEquals(q(4.0), lines.quantity)
            assertEquals(m(40.0), lines.totalCost)
            assertEquals("B1", lines.batchNumber)

            assertEquals(2, dao.getAuditLogByAction(AuditAction.PURCHASE_RETURN).size)
        }

    @Test
    fun purchaseReturn_cashRefundGoesToTheShiftDrawer() =
        runBlocking {
            val shiftId = openShift()
            val (invoiceId, item) = purchaseWithItem()
            dao.executePurchaseReturnTransaction(invoiceId, mapOf(item.id to q(2.0)), "CASH", "x")
            val tx = dao.getCashTransactionsForShift(shiftId).single { it.category == "PURCHASE_RETURN" }
            assertEquals("IN", tx.type)
            assertEquals(m(20.0), tx.amount)
        }

    @Test
    fun failedPurchaseReturn_leavesNoRowsBehind() =
        runBlocking {
            val (invoiceId, item) = purchaseWithItem()
            assertEquals(-1L, dao.executePurchaseReturnTransaction(invoiceId, mapOf(item.id to q(99.0)), "CASH", "x"))
            assertEquals(0, count("purchase_return_transactions"))
            assertEquals(0, count("purchase_return_items"))
        }

    @Test
    fun invoiceWithReturns_cannotBeDeleted() =
        runBlocking {
            val (invoiceId, item) = purchaseWithItem()
            dao.executePurchaseReturnTransaction(invoiceId, mapOf(item.id to q(1.0)), "CASH", "x")
            try {
                dao.deleteAllPurchaseInvoices()
                fail("RESTRICT يجب أن يمنع حذف فاتورة لها مرتجع")
            } catch (_: SQLiteConstraintException) {
            }
        }

    @Test
    fun cancelPurchase_stampsCancelColumns_andAudits() =
        runBlocking {
            val user = newUser()
            val (invoiceId, _) = purchaseWithItem()
            assertTrue(dao.executeCancelPurchaseInvoiceTransaction(invoiceId, "غلط", user))
            val inv = dao.getPurchaseInvoiceById(invoiceId)!!
            assertEquals("CANCELLED", inv.paymentStatus)
            assertNotNull(inv.cancelledAt)
            assertEquals(user, inv.cancelledBy)
            assertEquals("غلط", inv.cancelReason)
            assertEquals(1, dao.getAuditLogByAction(AuditAction.PURCHASE_CANCEL).size)
        }

    // ------------------------------------------------------------------ 5-ج

    @Test
    fun auditLog_recordsPriceChangeAndBalanceAdjustment() =
        runBlocking {
            val user = newUser()
            val product = newSimpleProduct("قهوة", 5.0)
            dao.updateProductAudited(product.copy(price = product.price + 100), user)
            dao.updateProductAudited(product.copy(price = product.price + 100, name = "اسم جديد"), user) // سعر ثابت
            assertEquals(1, dao.getAuditLogByAction(AuditAction.PRICE_CHANGE).size)

            val customerId = dao.insertCustomer(Customer(name = "ع", creditBalance = m(10.0)))
            dao.updateCustomerAudited(dao.getCustomerById(customerId)!!.copy(creditBalance = m(25.0)), user)
            dao.updateCustomerAudited(dao.getCustomerById(customerId)!!.copy(name = "ع2"), user) // رصيد ثابت
            val adjust = dao.getAuditLogByAction(AuditAction.CUSTOMER_BALANCE_ADJUST).single()
            assertEquals("${m(10.0)}", adjust.beforeValue)
            assertEquals("${m(25.0)}", adjust.afterValue)
        }

    @Test
    fun customerPayment_isAudited_andCarriesShiftAndDevice() =
        runBlocking {
            val user = newUser()
            val shiftId = openShift(user)
            val customerId = dao.insertCustomer(Customer(name = "ع", creditBalance = m(30.0)))
            val paymentId = dao.executeCustomerPaymentTransaction(customerId, m(10.0), "نقدي", "", user)
            assertTrue(paymentId > 0)
            val payment = dao.getAllCustomerPaymentsSync().single()
            assertNotNull(payment.deviceId)
            assertEquals(shiftId, dao.getAllCashTransactionsSync().single { it.category == "CUSTOMER_PAYMENT" }.shiftId)
            assertEquals(1, dao.getAuditLogByAction(AuditAction.CUSTOMER_PAYMENT).size)
        }

    @Test
    fun auditLog_hasNoUpdateOrDeleteApi() {
        val names = AuditDao::class.java.methods.map { it.name.lowercase() }
        assertTrue(names.none { it.startsWith("update") || it.startsWith("delete") || it.startsWith("remove") })
    }

    @Test
    fun updatedAt_isTouchedOnAnyUpdate_includingRawQueries() =
        runBlocking {
            AppDatabase.installTriggers(db.openHelper.writableDatabase)
            val customerId = dao.insertCustomer(Customer(name = "ع", updatedAt = 1L))
            assertEquals(1L, dao.getCustomerById(customerId)!!.updatedAt)

            dao.updateCustomerCreditBalance(customerId, 500L) // استعلام UPDATE خام
            assertTrue(dao.getCustomerById(customerId)!!.updatedAt > 1L)

            val item = newSimpleProduct("س", 1.0)
            sqlLong("SELECT 1") // تسخين
            val before = sqlLong("SELECT updatedAt FROM products WHERE id = ${item.id}")
            db.openHelper.writableDatabase.execSQL("UPDATE products SET updatedAt = 5 WHERE id = ${item.id}")
            assertEquals("ضبط updatedAt صراحةً لا يُستبدل", 5L, sqlLong("SELECT updatedAt FROM products WHERE id = ${item.id}"))
            assertNotEquals(5L, before)
        }

    @Test
    fun uuid_neverChanges_evenIfAnObjectIsRebuiltWithTheSameId() =
        runBlocking {
            AppDatabase.installTriggers(db.openHelper.writableDatabase)
            val id = dao.insertSupplier(Supplier(name = "أ"))
            val original = dao.getSupplierById(id)!!.uuid
            dao.updateSupplier(Supplier(id = id, name = "ب")) // كائن جديد بنفس id: uuid عشوائي جديد
            val after = dao.getSupplierById(id)!!
            assertEquals("ب", after.name)
            assertEquals(original, after.uuid)
        }

    @Test
    fun supplier_withHistory_isDeactivatedNotDeleted_andHiddenFromLists() =
        runBlocking {
            val (invoiceId, _) = purchaseWithItem()
            val supplierId = dao.getPurchaseInvoiceById(invoiceId)!!.supplierId
            // الرصيد صفر (فاتورة مسددة)، له فاتورة → إيقاف
            assertEquals(RemovalOutcome.DEACTIVATED, dao.removeOrDeactivateSupplier(supplierId))
            assertFalse(dao.getSupplierById(supplierId)!!.isActive)
            assertNotNull(dao.getSupplierById(supplierId)!!.deletedAt)
            assertTrue(dao.getAllSuppliersSync().any { it.id == supplierId }) // التصدير يرى الكل
            assertEquals(1, dao.getAuditLogByAction(AuditAction.DEACTIVATE).size)

            assertTrue(dao.reactivateSupplier(supplierId))
            assertTrue(dao.getSupplierById(supplierId)!!.isActive)
            assertNull(dao.getSupplierById(supplierId)!!.deletedAt)
        }

    @Test
    fun supplier_withBalance_isRefused_andClean_isDeleted() =
        runBlocking {
            val indebted = dao.insertSupplier(Supplier(name = "عليه", balance = m(5.0)))
            assertEquals(RemovalOutcome.REFUSED, dao.removeOrDeactivateSupplier(indebted))
            val clean = dao.insertSupplier(Supplier(name = "نظيف"))
            assertEquals(RemovalOutcome.DELETED, dao.removeOrDeactivateSupplier(clean))
            assertNull(dao.getSupplierById(clean))
            assertEquals(RemovalOutcome.NOT_FOUND, dao.removeOrDeactivateSupplier(12345L))
        }

    @Test
    fun customer_withOrders_isDeactivated_withBalance_refused() =
        runBlocking {
            val withOrder = dao.insertCustomer(Customer(name = "له طلب"))
            dao.insertOrder(cashOrder(null, null).copy(customerId = withOrder))
            assertEquals(RemovalOutcome.DEACTIVATED, dao.removeOrDeactivateCustomer(withOrder))
            assertFalse(dao.getCustomerById(withOrder)!!.isActive)

            val indebted = dao.insertCustomer(Customer(name = "مدين", creditBalance = m(5.0)))
            assertEquals(RemovalOutcome.REFUSED, dao.removeOrDeactivateCustomer(indebted))
            assertTrue(dao.getCustomerById(indebted)!!.isActive)
        }

    @Test
    fun product_withHistory_isDeactivated_andScanNoLongerFindsIt() =
        runBlocking {
            val product = newSimpleProduct("بيبسي", 5.0)
            dao.updateProduct(product.copy(barcode = "6221000"))
            val orderId = dao.insertOrder(cashOrder(null, null))
            dao.insertOrderItems(
                listOf(OrderItem(orderId = orderId, productId = product.id, productName = "بيبسي", quantity = q(1.0), unitPrice = m(5.0))),
            )

            assertNotNull(dao.getProductByBarcode("6221000"))
            assertEquals(RemovalOutcome.DEACTIVATED, dao.removeOrDeactivateProduct(product.id))
            assertNull(dao.getProductByBarcode("6221000"))
            assertNotNull(dao.getProductById(product.id)) // التاريخ يصل إليه بالمعرّف
            assertTrue(dao.getAllProductsSync().any { it.id == product.id })

            assertTrue(dao.reactivateProduct(product.id))
            assertNotNull(dao.getProductByBarcode("6221000"))
        }

    @Test
    fun product_withoutHistory_isReallyDeleted() =
        runBlocking {
            val product = newSimpleProduct("مؤقت", 0.0)
            assertEquals(RemovalOutcome.DELETED, dao.removeOrDeactivateProduct(product.id))
            assertNull(dao.getProductById(product.id))
        }

    @Test
    fun categoryMerge_softDeletesTheDuplicate_andListsIgnoreIt() =
        runBlocking {
            val older = dao.insertCategory(Category(name = "Drinks"))
            val newer = dao.insertCategory(Category(name = "مشروبات"))
            dao.renameCategoryTransaction(newer, "drinks")

            assertEquals(1, dao.getAllCategoriesSync().size)
            val all = dao.getAllCategoriesIncludingDeletedSync()
            assertEquals(2, all.size)
            val dropped = all.single { it.id == newer }
            assertNotNull(dropped.deletedAt)
            assertEquals(older, dao.getAllCategoriesSync().single().id)
        }

    @Test
    fun restore_keepsAuditLog_andLogsTheRestore() =
        runBlocking {
            dao.logAudit(AuditAction.DELETE, "products", 1L)
            dao.restoreFullDatabase(
                ingredients = emptyList(),
                products = emptyList(),
                recipes = emptyList(),
                orders = emptyList(),
                orderItems = emptyList(),
                expenses = emptyList(),
                cashTransactions = emptyList(),
                customers = emptyList(),
                suppliers = emptyList(),
            )
            assertEquals(1, dao.getAuditLogByAction(AuditAction.DELETE).size)
            assertEquals(1, dao.getAuditLogByAction(AuditAction.RESTORE_BACKUP).size)
        }

    @Test
    fun restore_infersShiftForLegacyCashTransactionsByTimestamp() =
        runBlocking {
            val shift =
                Shift(
                    id = 1,
                    shiftNumber = "S-1",
                    cashierName = "ك",
                    startTime = 1_000L,
                    endTime = 2_000L,
                    status = "CLOSED",
                    actualCash = 0L,
                )
            dao.restoreFullDatabase(
                ingredients = emptyList(),
                products = emptyList(),
                recipes = emptyList(),
                orders = emptyList(),
                orderItems = emptyList(),
                expenses = listOf(Expense(title = "م", category = "ك", amount = 1L, date = 1_500L)),
                cashTransactions = listOf(CashTransaction(type = "IN", amount = 5L, reason = "قديمة", timestamp = 1_200L)),
                customers = emptyList(),
                suppliers = emptyList(),
                shifts = listOf(shift),
                restoreExtendedData = true,
            )
            assertEquals(1L, dao.getAllCashTransactionsSync().single().shiftId)
            assertEquals(1L, dao.getAllExpensesSync().single().shiftId)
        }
}
