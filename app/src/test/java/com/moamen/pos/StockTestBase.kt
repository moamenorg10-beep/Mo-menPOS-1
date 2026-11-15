package com.moamen.pos

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.dao.PosDao
import com.moamen.pos.data.model.*
import com.moamen.pos.data.repository.ReportRepository
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
abstract class StockTestBase {
    protected val db: AppDatabase by lazy {
        Room
            .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }
    protected val dao: PosDao by lazy {
        db.posDao()
    }
    protected val reportRepository by lazy {
        ReportRepository(dao, dao)
    }

    @Before
    fun baseSetUp() {
    }

    @After
    fun baseTearDown() = db.close()

    protected fun q(v: Double): Long = Qty.fromDouble(v)

    protected fun m(v: Double): Long = Money.fromPounds(v)

    protected fun c(v: Double): Long = Money.costFromPounds(v)

    protected fun assertQty(
        expected: Double,
        actual: Long?,
    ) {
        assertNotNull(actual)
        assertEquals(Qty.fromDouble(expected), actual ?: 0L)
    }

    protected suspend fun assertLedger(itemId: Long) {
        val stockQuantity = dao.getStockItemById(itemId)?.stockQuantity ?: 0
        assertEquals(stockQuantity, dao.sumMovementDelta(itemId))
        assertTrue(dao.sumBatchRemaining(itemId) <= stockQuantity)
    }

    protected fun count(table: String): Int =
        db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM $table").use { c ->
            c.moveToFirst()
            c.getInt(0)
        }

    protected fun newOrder(total: Double = 100.0) =
        Order(
            orderNumber = "T-${System.nanoTime()}",
            customerId = null,
            shiftId = null,
            totalAmount = Money.fromPounds(total),
            taxAmount = Money.fromPounds(0.0),
            totalFoodCost = Money.fromPounds(0.0),
            status = "COMPLETED",
            paymentMethod = "بطاقة",
            customerName = "عميل",
            createdAt = System.currentTimeMillis(),
        )

    protected suspend fun newSimpleProduct(
        name: String,
        opening: Double,
        cost: Double = 10.0,
        mode: String = "SIMPLE",
        batch: String = "",
        expiry: String = "",
    ): Product {
        val pid =
            dao.createProductWithStock(
                Product(name = name, price = Money.fromPounds(20.0), trackingMode = mode),
                StockItem(name = name, unit = "قطعة", costPerUnitMilli = Money.costFromPounds(cost), stockQuantity = 0L, minStockAlert = 0L),
                Qty.fromDouble(opening),
                emptyList(),
                batch,
                expiry,
            )
        return dao.getProductById(pid) ?: error("Product not found for id $pid")
    }
}
