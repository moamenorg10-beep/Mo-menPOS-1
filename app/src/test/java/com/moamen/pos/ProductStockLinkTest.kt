package com.moamen.pos

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.StockItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProductStockLinkTest {
    private lateinit var db: AppDatabase

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db =
            Room
                .inMemoryDatabaseBuilder(context, AppDatabase::class.java)
                .allowMainThreadQueries()
                .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `simple product without stockItemId checkout is blocked`() =
        runTest {
            // Create an open shift
            val shiftId =
                db.posDao().insertShift(
                    Shift(shiftNumber = "S1", cashierName = "Cashier 1", status = "OPEN"),
                )

            // 1. Create a SIMPLE product with stockItemId = null
            val product =
                Product(
                    id = 100L,
                    name = "ساندوتش تجريبي بدون مخزون",
                    price = 5000L, // 50.00 EGP
                    trackingMode = "SIMPLE",
                    stockItemId = null, // Explicitly null
                )
            db.posDao().insertProductNew(product)

            // 2. Prepare checkout with 1 unit (1000 milli-units)
            val cartItem =
                CartItem(
                    product = product,
                    quantity = 1000L,
                )
            val order =
                Order(
                    orderNumber = "ORD-TEST-001",
                    orderType = "TAKEAWAY",
                    totalAmount = 5000L,
                    shiftId = shiftId,
                )

            // 3. Execute checkout transaction
            val orderId =
                db.posDao().executeCheckoutTransaction(
                    order = order,
                    cartItems = listOf(cartItem),
                    pointsRedeemed = 0,
                    allowNegativeStock = false,
                )

            // 4. Verify outcome (Option A):
            // Checkout must be blocked (-1L)
            assertEquals(-1L, orderId)

            // 5. Verify no database mutations occurred
            val movements = db.posDao().getAllStockMovementsSync()
            assertTrue("No stock movements created", movements.isEmpty())
            val orders = db.posDao().getAllOrdersSync()
            assertTrue("No orders created", orders.isEmpty())
        }

    @Test
    fun `simple product with valid stockItemId checkout succeeds and deducts stock`() =
        runTest {
            val shiftId =
                db.posDao().insertShift(
                    Shift(shiftNumber = "S1", cashierName = "Cashier 1", status = "OPEN"),
                )

            // 1. Create a stock item with 10 units
            val stockItemId =
                db.posDao().createStockItemWithOpening(
                    item =
                        StockItem(
                            id = 0L,
                            name = "صنف مخزون مرتبط",
                            unit = "قطعة",
                            costPerUnitMilli = 2000L,
                            stockQuantity = 0L,
                            minStockAlert = 1000L,
                            trackingMode = "SIMPLE",
                        ),
                    openingQty = 10000L,
                )

            // 2. Create product linked to stockItem
            val product =
                Product(
                    id = 200L,
                    name = "منتج مرتبط بمخزون",
                    price = 5000L,
                    trackingMode = "SIMPLE",
                    stockItemId = stockItemId,
                )
            db.posDao().insertProductNew(product)

            val cartItem =
                CartItem(
                    product = product,
                    quantity = 1000L, // 1 unit
                )
            val order =
                Order(
                    orderNumber = "ORD-TEST-002",
                    orderType = "TAKEAWAY",
                    totalAmount = 5000L,
                    shiftId = shiftId,
                )

            val orderId =
                db.posDao().executeCheckoutTransaction(
                    order = order,
                    cartItems = listOf(cartItem),
                    pointsRedeemed = 0,
                    allowNegativeStock = false,
                )

            assertTrue("Checkout must succeed", orderId > 0L)

            // Stock quantity should now be 9000L (10000 - 1000)
            val updatedStock = db.posDao().getStockItemById(stockItemId)
            assertEquals(9000L, updatedStock?.stockQuantity)

            val movements = db.posDao().getAllStockMovementsSync()
            // 1 opening movement + 1 sale movement = 2
            assertEquals(2, movements.size)
            assertEquals("SALE", movements[1].type)
            assertEquals(-1000L, movements[1].qtyDelta)
        }
}
