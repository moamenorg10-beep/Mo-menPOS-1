package com.moamen.pos

import android.database.sqlite.SQLiteConstraintException
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.model.HeldInvoice
import com.moamen.pos.data.model.HeldInvoiceItem
import com.moamen.pos.data.model.KitchenItemStatus
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.PaymentMethod
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.TableNumbers
import com.moamen.pos.util.BackupHelper
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

/**
 * المرحلة 3 من خطة الطاولات والمطبخ: حقول الطاولة ووقت التحضير وحالة بنود المطبخ على المخطط v1.
 * بتتأكد إنها بتتحفظ في القاعدة وفي النسخة الاحتياطية (ذهاباً وإياباً)، وإن نسخة قديمة من غير الحقول دي بتتستعاد بقيمها الافتراضية،
 * وإن مشغّلات القاعدة بترفض القيم الغلط.
 */
class KitchenFieldsPersistenceTest : StockTestBase() {
    @Before
    fun installValueTriggers() {
        AppDatabase.installTriggers(db.openHelper.writableDatabase)
    }

    private inline fun assertRejected(
        message: String,
        block: () -> Unit,
    ) {
        try {
            block()
            fail(message)
        } catch (_: SQLiteConstraintException) {
        }
    }

    private fun validOrder() = newOrder().copy(paymentMethod = PaymentMethod.CASH)

    private fun fullOrder() = newOrder().copy(id = 5, tableNumber = "VIP1", prepSecondsOverride = 900)

    private fun fullOrderItem() =
        OrderItem(
            id = 6,
            orderId = 5,
            productId = 1,
            productName = "شاي",
            quantity = 1000,
            unitPrice = 1000,
            kitchenBatch = 2,
            kitchenStatus = KitchenItemStatus.PREPARING,
            kitchenSentAt = 1_700_000_000_000,
            kitchenReadyAt = 1_700_000_300_000,
            kitchenCancelledAt = 1_700_000_400_000,
        )

    // ---------------------------------------------------------------- النسخة الاحتياطية

    @Test
    fun backup_roundTripsEveryNewField() {
        val backup =
            BackupHelper.FullBackupData(
                version = BackupHelper.FORMAT_VERSION,
                products = listOf(Product(id = 1, name = "شاي", price = 1000, prepTimeSeconds = 480)),
                orders = listOf(fullOrder()),
                orderItems = listOf(fullOrderItem()),
                heldInvoices = listOf(HeldInvoice(id = 7, tableNumber = "12", prepSecondsOverride = 600)),
                heldInvoiceItems =
                    listOf(
                        HeldInvoiceItem(
                            id = 8,
                            heldInvoiceId = 7,
                            productId = 1,
                            kitchenBatch = 1,
                            kitchenStatus = KitchenItemStatus.READY,
                            kitchenSentAt = 11L,
                            kitchenReadyAt = 22L,
                            kitchenCancelledAt = 33L,
                        ),
                    ),
            )

        val restored = BackupHelper.parseFullBackupJson(BackupHelper.createFullBackupJson(backup))

        assertEquals(480, restored.products.single().prepTimeSeconds)
        val order = restored.orders.single()
        assertEquals("VIP1", order.tableNumber)
        assertEquals(900, order.prepSecondsOverride)
        val item = restored.orderItems.single()
        assertEquals(2, item.kitchenBatch)
        assertEquals(KitchenItemStatus.PREPARING, item.kitchenStatus)
        assertEquals(1_700_000_000_000, item.kitchenSentAt)
        assertEquals(1_700_000_300_000, item.kitchenReadyAt)
        assertEquals(1_700_000_400_000, item.kitchenCancelledAt)
        val held = restored.heldInvoices.single()
        assertEquals("12", held.tableNumber)
        assertEquals(600, held.prepSecondsOverride)
        val heldItem = restored.heldInvoiceItems.single()
        assertEquals(1, heldItem.kitchenBatch)
        assertEquals(KitchenItemStatus.READY, heldItem.kitchenStatus)
        assertEquals(listOf(11L, 22L, 33L), listOf(heldItem.kitchenSentAt, heldItem.kitchenReadyAt, heldItem.kitchenCancelledAt))
    }

    @Test
    fun backup_defaultsRoundTripAsNullAndZero() {
        val backup =
            BackupHelper.FullBackupData(
                version = BackupHelper.FORMAT_VERSION,
                products = listOf(Product(id = 1, name = "شاي", price = 1000)),
                orders = listOf(newOrder().copy(id = 5)),
                orderItems = listOf(OrderItem(id = 6, orderId = 5, productId = 1, productName = "شاي", quantity = 1000, unitPrice = 1000)),
            )
        val restored = BackupHelper.parseFullBackupJson(BackupHelper.createFullBackupJson(backup))
        assertNull(restored.products.single().prepTimeSeconds)
        assertNull(restored.orders.single().tableNumber)
        assertNull(restored.orders.single().prepSecondsOverride)
        val item = restored.orderItems.single()
        assertEquals(0, item.kitchenBatch)
        assertEquals(KitchenItemStatus.NEW, item.kitchenStatus)
        assertNull(item.kitchenSentAt)
        assertNull(item.kitchenReadyAt)
        assertNull(item.kitchenCancelledAt)
    }

    @Test
    fun legacyBackupWithoutTheNewKeys_restoresWithDefaults_andLosesNothing() {
        val legacy =
            """
            {"version":1,
             "products":[{"id":1,"name":"شاي","price":1000,"uuid":"p-1"}],
             "orders":[{"id":5,"orderNumber":"A-1","customerName":"عميل","totalAmount":1000,"uuid":"o-1"}],
             "orderItems":[{"id":6,"orderId":5,"productId":1,"productName":"شاي","quantity":1000,"unitPrice":1000,"uuid":"i-1"}],
             "heldInvoices":[{"id":7,"referenceNote":"طاولة 3"}],
             "heldInvoiceItems":[{"id":8,"heldInvoiceId":7,"productId":1,"quantity":2000,"itemNote":"بدون سكر"}]}
            """.trimIndent()

        val restored = BackupHelper.parseFullBackupJson(legacy)

        assertEquals("شاي", restored.products.single().name)
        assertNull(restored.products.single().prepTimeSeconds)
        assertEquals("A-1", restored.orders.single().orderNumber)
        assertNull(restored.orders.single().tableNumber)
        assertNull(restored.orders.single().prepSecondsOverride)
        assertEquals(1000L, restored.orderItems.single().unitPrice)
        assertEquals(0, restored.orderItems.single().kitchenBatch)
        assertEquals(KitchenItemStatus.NEW, restored.orderItems.single().kitchenStatus)
        assertEquals("طاولة 3", restored.heldInvoices.single().referenceNote)
        assertNull(restored.heldInvoices.single().tableNumber)
        assertEquals("بدون سكر", restored.heldInvoiceItems.single().itemNote)
        assertEquals(2000L, restored.heldInvoiceItems.single().quantity)
        assertEquals(KitchenItemStatus.NEW, restored.heldInvoiceItems.single().kitchenStatus)
    }

    @Test
    fun backup_badValuesAreCleanedOnRestore() {
        val json =
            """
            {"version":1,
             "products":[{"id":1,"name":"شاي","price":1000,"prepTimeSeconds":-30,"uuid":"p-1"}],
             "orders":[{"id":5,"orderNumber":"A-1","tableNumber":"   ","prepSecondsOverride":-1,"uuid":"o-1"},
                       {"id":6,"orderNumber":"A-2","tableNumber":"  B2  ","uuid":"o-2"}],
             "orderItems":[{"id":6,"orderId":5,"productId":1,"productName":"شاي","quantity":1000,"unitPrice":1000,
                            "kitchenBatch":-4,"kitchenStatus":"weird","uuid":"i-1"}],
             "heldInvoices":[{"id":7,"tableNumber":"123456789012345"}],
             "heldInvoiceItems":[{"id":8,"heldInvoiceId":7,"productId":1,"kitchenStatus":"ready"}]}
            """.trimIndent()

        val restored = BackupHelper.parseFullBackupJson(json)

        assertNull(restored.products.single().prepTimeSeconds)
        assertNull(restored.orders[0].tableNumber)
        assertNull(restored.orders[0].prepSecondsOverride)
        assertEquals("B2", restored.orders[1].tableNumber)
        assertEquals(0, restored.orderItems.single().kitchenBatch)
        assertEquals(KitchenItemStatus.NEW, restored.orderItems.single().kitchenStatus)
        assertEquals("123456789012", restored.heldInvoices.single().tableNumber)
        assertEquals(KitchenItemStatus.READY, restored.heldInvoiceItems.single().kitchenStatus)
    }

    // ---------------------------------------------------------------- القاعدة

    @Test
    fun database_storesTableTimeAndKitchenFields() =
        runBlocking {
            val product = newSimpleProduct("شاي", opening = 5.0)
            dao.updateProduct(product.copy(prepTimeSeconds = 480))
            val orderId = dao.insertOrder(validOrder().copy(tableNumber = "VIP1", prepSecondsOverride = 900))
            dao.insertOrderItems(
                listOf(
                    OrderItem(
                        orderId = orderId,
                        productId = product.id,
                        productName = "شاي",
                        quantity = q(1.0),
                        unitPrice = m(10.0),
                        kitchenBatch = 3,
                        kitchenStatus = KitchenItemStatus.READY,
                        kitchenSentAt = 5L,
                        kitchenReadyAt = 9L,
                    ),
                ),
            )

            assertEquals(480, dao.getProductById(product.id)?.prepTimeSeconds)
            val order: Order = checkNotNull(dao.getOrderById(orderId))
            assertEquals("VIP1", order.tableNumber)
            assertEquals(900, order.prepSecondsOverride)
            val item = dao.getOrderItemsForOrderSync(orderId).single()
            assertEquals(3, item.kitchenBatch)
            assertEquals(KitchenItemStatus.READY, item.kitchenStatus)
            assertEquals(5L, item.kitchenSentAt)
            assertEquals(9L, item.kitchenReadyAt)
            assertNull(item.kitchenCancelledAt)
        }

    @Test
    fun database_heldInvoiceKeepsTableAndItemState() =
        runBlocking {
            val product = newSimpleProduct("شاي", opening = 5.0)
            val heldId =
                dao.insertHeldInvoiceWithItems(
                    HeldInvoice(tableNumber = "7", prepSecondsOverride = 300),
                    listOf(
                        HeldInvoiceItem(
                            heldInvoiceId = 0,
                            productId = product.id,
                            kitchenBatch = 1,
                            kitchenStatus = KitchenItemStatus.PREPARING,
                            kitchenSentAt = 42L,
                        ),
                    ),
                )
            val held = checkNotNull(dao.getHeldInvoiceById(heldId))
            assertEquals("7", held.tableNumber)
            assertEquals(300, held.prepSecondsOverride)
            val item = dao.getHeldInvoiceItems(heldId).single()
            assertEquals(1, item.kitchenBatch)
            assertEquals(KitchenItemStatus.PREPARING, item.kitchenStatus)
            assertEquals(42L, item.kitchenSentAt)
        }

    @Test
    fun database_defaultsApplyToRowsInsertedWithoutTheColumns() {
        // صف بدون الأعمدة الجديدة (زي نسخة قديمة أو دفعة مزامنة قديمة) لازم ياخد DEFAULT مش يفشل
        val sqlite = db.openHelper.writableDatabase
        sqlite.execSQL("INSERT INTO held_invoices (referenceNote, orderType, deliveryFee, discountType, discountValue, customerName, customerPhone, customerAddress, createdAt) VALUES ('x','DINE_IN',0,'NONE',0,'عميل','','',1)")
        sqlite.query("SELECT tableNumber, prepSecondsOverride FROM held_invoices").use { c ->
            assertTrue(c.moveToFirst())
            assertTrue(c.isNull(0))
            assertTrue(c.isNull(1))
        }
    }

    @Test
    fun valueTriggers_rejectBadKitchenStatusNegativeBatchAndNegativeTimes_butAllowNull() =
        runBlocking {
            val product = newSimpleProduct("شاي", opening = 5.0)
            val orderId = dao.insertOrder(validOrder())

            fun item(
                status: String = KitchenItemStatus.NEW,
                batch: Int = 0,
            ) = OrderItem(
                orderId = orderId,
                productId = product.id,
                productName = "شاي",
                quantity = q(1.0),
                unitPrice = m(10.0),
                kitchenStatus = status,
                kitchenBatch = batch,
            )
            assertRejected("حالة مطبخ غلط") { runBlocking { dao.insertOrderItems(listOf(item(status = "DONE"))) } }
            assertRejected("دفعة سالبة") { runBlocking { dao.insertOrderItems(listOf(item(batch = -1))) } }
            dao.insertOrderItems(listOf(item(), item(status = KitchenItemStatus.PREPARING, batch = 4)))

            assertRejected("بند معلّق بحالة غلط") {
                runBlocking {
                    dao.insertHeldInvoiceWithItems(
                        HeldInvoice(),
                        listOf(HeldInvoiceItem(heldInvoiceId = 0, productId = product.id, kitchenStatus = "oops")),
                    )
                }
            }
            assertRejected("وقت تحضير منتج سالب") { runBlocking { dao.updateProduct(product.copy(prepTimeSeconds = -1)) } }
            assertRejected("وقت طلب سالب") { runBlocking { dao.insertOrder(validOrder().copy(prepSecondsOverride = -5)) } }
            dao.insertOrder(validOrder().copy(prepSecondsOverride = null, tableNumber = null))
            dao.updateProduct(product.copy(prepTimeSeconds = null))
        }

    // ---------------------------------------------------------------- التنظيف

    @Test
    fun tableNumbers_normalize_trimsBlanksAndTruncates() {
        assertNull(TableNumbers.normalize(null))
        assertNull(TableNumbers.normalize("   "))
        assertEquals("7", TableNumbers.normalize(" 7 "))
        assertEquals("VIP1", TableNumbers.normalize("VIP1"))
        assertEquals("123456789012", TableNumbers.normalize("1234567890123456"))
        assertEquals("12345678901", TableNumbers.normalize("12345678901 3"))
    }

    @Test
    fun kitchenItemStatus_normalize_matchesCaseInsensitively_andFallsBackToNew() {
        assertEquals(KitchenItemStatus.READY, KitchenItemStatus.normalize(" ready "))
        assertEquals(KitchenItemStatus.PREPARING, KitchenItemStatus.normalize("PREPARING"))
        assertEquals(KitchenItemStatus.NEW, KitchenItemStatus.normalize("done"))
        assertEquals(KitchenItemStatus.NEW, KitchenItemStatus.normalize(null))
    }
}
