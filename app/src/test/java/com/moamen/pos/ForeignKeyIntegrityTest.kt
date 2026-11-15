package com.moamen.pos

import android.database.sqlite.SQLiteConstraintException
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.User
import com.moamen.pos.data.repository.PosRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** المرحلة 2-أ/2-ب/2-ج: RESTRICT على السجلات المالية، SET_NULL على المراجع الاختيارية، وحمايات الحذف. */
class ForeignKeyIntegrityTest : StockTestBase() {
    private fun order(
        customerId: Long? = null,
        userId: Long? = null,
        shiftId: Long? = null,
    ) = Order(
        orderNumber = "T-${System.nanoTime()}",
        totalAmount = m(10.0),
        paymentMethod = "CASH",
        customerId = customerId,
        userId = userId,
        shiftId = shiftId,
    )

    private suspend fun newUser() = dao.insertUser(User(username = "u${System.nanoTime()}", displayName = "كاشير", passwordHash = "x"))

    @Test
    fun orderWithUnknownCustomerOrUser_isRejected() =
        runBlocking {
            for (bad in listOf(order(customerId = 777L), order(userId = 777L))) {
                try {
                    dao.insertOrder(bad)
                    fail("مرجع غير موجود يجب أن يُرفض")
                } catch (_: SQLiteConstraintException) {
                }
            }
            assertEquals(0, count("orders"))
        }

    @Test
    fun deletingUser_nullsOrderUserId_andKeepsTheOrder() =
        runBlocking {
            val userId = newUser()
            val orderId = dao.insertOrder(order(userId = userId))
            dao.deleteUser(userId)
            assertNull(dao.getOrderById(orderId)?.userId)
        }

    @Test
    fun deletingProductWithOrderItems_isRejectedByForeignKey() =
        runBlocking {
            val product = newSimpleProduct("شاي", 10.0)
            val orderId = dao.insertOrder(order())
            dao.insertOrderItems(
                listOf(OrderItem(orderId = orderId, productId = product.id, productName = "شاي", quantity = q(1.0), unitPrice = m(10.0))),
            )
            try {
                dao.deleteProductRow(product.id)
                fail("حذف منتج له حركة يجب أن يُرفض")
            } catch (_: SQLiteConstraintException) {
            }
            assertFalse(dao.deleteProduct(product.id))
        }

    @Test
    fun customerDeleteGuard_blocksCustomersWithOrdersOrBalance_allowsClean() =
        runBlocking {
            val clean = dao.insertCustomer(Customer(name = "نظيف"))
            assertTrue(dao.deleteCustomerIfUnlinked(clean))

            val withOrder = dao.insertCustomer(Customer(name = "له طلب"))
            dao.insertOrder(order(customerId = withOrder))
            assertFalse(dao.deleteCustomerIfUnlinked(withOrder))

            val indebted = dao.insertCustomer(Customer(name = "عليه رصيد", creditBalance = m(5.0)))
            assertFalse(dao.deleteCustomerIfUnlinked(indebted))
        }

    @Test
    fun shiftDeleteGuard_blocksShiftsWithOrders_allowsEmpty() =
        runBlocking {
            val empty = dao.insertShift(Shift(shiftNumber = "S-E", cashierName = "ك"))
            assertTrue(dao.deleteShiftIfUnlinked(empty))

            val used = dao.insertShift(Shift(shiftNumber = "S-U", cashierName = "ك"))
            dao.insertOrder(order(shiftId = used))
            assertFalse(dao.deleteShiftIfUnlinked(used))
            assertEquals(1, dao.getAllShiftsSync().size)
        }

    /** cash_transactions.refId رابط متعدد الأنواع بلا FK: نتأكد أن بيع الكاش يكتب refId لطلب موجود فعلاً. */
    @Test
    fun cashSaleTransaction_refIdPointsToExistingOrder() =
        runBlocking {
            val repo = PosRepository(dao)
            dao.insertShift(Shift(shiftNumber = "S-C", cashierName = "ك"))
            val product = newSimpleProduct("قهوة", 10.0)
            val orderId = repo.checkoutPaid(listOf(CartItem(product = product, quantity = q(1.0))))
            assertTrue(orderId > 0L)
            val orphans =
                db.openHelper.readableDatabase
                    .query(
                        "SELECT COUNT(*) FROM cash_transactions WHERE category = 'SALE' AND refId NOT IN (SELECT id FROM orders)",
                    ).use {
                        it.moveToFirst()
                        it.getInt(0)
                    }
            assertEquals(0, orphans)
            val linked =
                db.openHelper.readableDatabase
                    .query(
                        "SELECT COUNT(*) FROM cash_transactions WHERE refId = $orderId",
                    ).use {
                        it.moveToFirst()
                        it.getInt(0)
                    }
            assertTrue("حركة الكاش يجب أن تحمل refId الطلب", linked >= 1)
        }
}
