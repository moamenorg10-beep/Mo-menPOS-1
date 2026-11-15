package com.moamen.pos

import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.ui.viewmodel.OrdersWindow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * المرحلة 4.1: الطلبات لا تُحمَّل كلها في الذاكرة. نافذة افتراضية (90 يوماً + الوردية المفتوحة) تتسع عند الطلب،
 * وعدد الفواتير بـ COUNT، وطلبات المتصل بالاستعلام لا بالنافذة.
 */
class Phase4OrdersWindowTest : StockTestBase() {
    private val day = 24L * 60L * 60L * 1000L
    private val now = 1_800_000_000_000L
    private var seq = 0

    private fun orderAt(
        daysAgo: Long,
        customerId: Long? = null,
        phone: String = "",
    ) = Order(
        orderNumber = "W-${++seq}",
        customerId = customerId,
        customerPhone = phone,
        createdAt = now - daysAgo * day,
    )

    private fun newWindow(
        scope: CoroutineScope,
        shift: Shift? = null,
    ) = OrdersWindow(scope, PosRepository(dao), MutableStateFlow(shift), now = { now })

    private suspend fun OrdersWindow.awaitSize(size: Int): List<Order> = withTimeout(10_000) { orders.first { it.size == size } }

    @Test
    fun getOrdersFrom_returnsOnlyNewerOrders_newestFirst() =
        runBlocking {
            dao.insertOrder(orderAt(5))
            dao.insertOrder(orderAt(1))
            dao.insertOrder(orderAt(40))
            val loaded = dao.getOrdersFrom(now - 10 * day).first()
            assertEquals(2, loaded.size)
            assertTrue(loaded[0].createdAt > loaded[1].createdAt)
        }

    @Test
    fun ordersCount_countsEveryOrderWithoutLoadingRows() =
        runBlocking {
            repeat(3) { dao.insertOrder(orderAt(it * 100L)) }
            assertEquals(3, dao.observeOrdersCount().first())
        }

    @Test
    fun defaultWindow_excludesOrdersOlderThanNinetyDays() =
        runBlocking {
            dao.insertOrder(orderAt(10))
            dao.insertOrder(orderAt(89))
            dao.insertOrder(orderAt(120))
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                assertEquals(2, newWindow(scope).awaitSize(2).size)
            } finally {
                scope.cancel()
            }
        }

    @Test
    fun request_widensWindow_andWithdrawingShrinksItBack() =
        runBlocking {
            dao.insertOrder(orderAt(10))
            dao.insertOrder(orderAt(400))
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val window = newWindow(scope)
                window.awaitSize(1)
                window.request("orders_screen", 0L)
                window.awaitSize(2)
                // شاشة ثانية تطلب نطاقاً آخر: انصراف الأولى لا يلغي طلب الثانية
                window.request("returns", now - 500 * day)
                window.request("orders_screen", null)
                window.awaitSize(2)
                window.request("returns", null)
                assertEquals(1, window.awaitSize(1).size)
            } finally {
                scope.cancel()
            }
        }

    @Test
    fun openShiftOlderThanWindow_isStillLoadedInFull() =
        runBlocking {
            dao.insertOrder(orderAt(10))
            dao.insertOrder(orderAt(150))
            val shift = Shift(shiftNumber = "S-1", cashierName = "ك", startTime = now - 200 * day)
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                assertEquals(2, newWindow(scope, shift).awaitSize(2).size)
            } finally {
                scope.cancel()
            }
        }

    @Test
    fun callerLookup_usesCustomerIdOrPhoneAcrossAllHistory() =
        runBlocking {
            // orders.customerId مفتاح أجنبي على customers: لا بد من عميلين حقيقيين
            val first = dao.insertCustomer(Customer(name = "عميل أول"))
            val second = dao.insertCustomer(Customer(name = "عميل ثان"))
            dao.insertOrder(orderAt(500, customerId = first))
            dao.insertOrder(orderAt(300, phone = "01012345678"))
            dao.insertOrder(orderAt(1, customerId = second, phone = "01099999999"))
            assertEquals(2, dao.getOrdersForCallerSync(first, "01012345678").size)
            assertEquals(1, dao.getOrdersForCallerSync(null, "01012345678").size)
            assertEquals(0, dao.getOrdersForCallerSync(null, "01055555555").size)
        }
}
