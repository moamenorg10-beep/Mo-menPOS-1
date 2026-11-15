package com.moamen.pos

import com.moamen.pos.data.model.Order
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.ui.viewmodel.OrdersViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OrdersViewModelTest : StockTestBase() {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setMainDispatcher() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun resetMainDispatcher() {
        Dispatchers.resetMain()
    }

    @Test
    fun requestingAllHistoryLoadsOrdersOutsideDefaultWindow() =
        runTest(testDispatcher) {
            val orderNumber = "OrdersViewModel test"
            dao.insertOrder(Order(orderNumber = orderNumber, createdAt = System.currentTimeMillis() - 180L * DAY_MILLIS))
            val viewModel = OrdersViewModel(PosRepository(dao))

            viewModel.requestOrdersFrom("test", 0L)
            val orders = viewModel.orders.first { found -> found.any { it.orderNumber == orderNumber } }

            assertEquals(1, orders.size)
            assertEquals(1, viewModel.orderCount.first { it == 1 })
        }

    private companion object {
        const val DAY_MILLIS = 24L * 60L * 60L * 1000L
    }
}
