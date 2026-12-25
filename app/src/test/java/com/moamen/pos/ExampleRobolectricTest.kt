package com.moamen.pos

import android.content.Context
import android.util.Base64
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.FinancialReportCalculator
import com.moamen.pos.data.InventoryCostCalculator
import com.moamen.pos.data.RefundCalculator
import com.moamen.pos.data.ShiftCashCalculator
import com.moamen.pos.data.StockAvailability
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.CashTransaction
import com.moamen.pos.data.model.HeldInvoice
import com.moamen.pos.data.model.HeldInvoiceItem
import com.moamen.pos.data.model.Ingredient
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.OrderItemIngredient
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchaseItem
import com.moamen.pos.data.model.Recipe
import com.moamen.pos.data.model.RecipeDetail
import com.moamen.pos.data.model.ReturnItem
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.data.model.User
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.util.BackupHelper
import com.moamen.pos.util.Money
import com.moamen.pos.util.PasswordHasher
import com.moamen.pos.util.PrinterConfigManager
import com.moamen.pos.util.PrinterSettings
import com.moamen.pos.util.Qty
import com.moamen.pos.util.ReceiptTextDocument
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val CORRECT_PASSWORD = "correct horse battery staple"
private const val LEGACY_PASSWORD = "legacy-pass"
private const val PRODUCT_NAME = "Product"
private const val DISCOUNT_TYPE_FIXED = "FIXED"
private const val COFFEE_PRODUCT_NAME = "Coffee"

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {
    private fun q(v: Double): Long = Qty.fromDouble(v)

    private fun m(v: Double): Long = Money.fromPounds(v)

    private fun c(v: Double): Long = Money.costFromPounds(v)

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Mo'menPOS", appName)
    }

    @Test
    fun `receipt does not claim to contain an ungenerated QR code`() {
        val order = Order(orderNumber = "ORD-QR", totalAmount = m(10.0), taxAmount = 0L)
        val settings = PrinterSettings(showLogo = false, openCashDrawer = false)
        // الطباعة صورة (مفيش نص في البايتات)، فبنفحص المستند اللي بيترسم منه
        val receiptText = ReceiptTextDocument.build(order, emptyList(), settings, "ج.م", "").plainText()
        val previewText = PrinterConfigManager.generatePreviewText(order, emptyList(), settings)

        assertFalse(receiptText.contains("QR CODE VERIFIED"))
        assertFalse(receiptText.contains("QR الضريبي"))
        assertFalse(previewText.contains("QR Code"))
    }

    @Test
    fun `printer settings discard previously stored demonstration details`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = context.getSharedPreferences("momen_pos_printer_prefs", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        try {
            preferences
                .edit()
                .putString("taxNumber", "300987654300003")
                .putString("phone", "01000000000")
                .putString("address", "القاهرة - مصر")
                .putString("footerNote", "فاتورة ضريبية مبسطة صالحة للاسترجاع خلال 14 يوم")
                .commit()

            val settings = PrinterConfigManager.getSettings(context)

            assertEquals("", settings.taxNumber)
            assertEquals("", settings.phone)
            assertEquals("", settings.address)
            assertEquals("", settings.footerNote)
        } finally {
            preferences.edit().clear().commit()
        }
    }

    @Test
    fun `test recipe BOM food cost calculation`() {
        // Double espresso requires 18g coffee beans @ $0.04/g = $0.72
        val detail =
            RecipeDetail(
                recipeId = 1,
                productId = 1,
                stockItemId = 1,
                itemName = "Espresso Beans",
                unit = "g",
                costPerUnitMilli = c(0.04),
                quantityRequired = q(18.0),
                currentStock = q(5000.0),
            )
        val calculatedCost = detail.calculatedCost
        assertEquals(m(0.72), calculatedCost)

        val sellingPrice = m(3.50)
        val grossProfit = sellingPrice - calculatedCost
        val margin = (grossProfit.toDouble() / sellingPrice.toDouble()) * 100.0
        assertEquals(m(2.78), grossProfit)
        assertEquals(79.428, margin, 0.01)
    }

    @Test
    fun `password hashes verify and use unique salts`() {
        val firstHash = PasswordHasher.hash(CORRECT_PASSWORD)
        val secondHash = PasswordHasher.hash(CORRECT_PASSWORD)

        assertNotEquals(firstHash, secondHash)
        assertTrue(PasswordHasher.verify(CORRECT_PASSWORD, firstHash))
        assertFalse(PasswordHasher.verify("incorrect password", firstHash))
        // المرحلة 7-ج: لا مقارنة نصية مباشرة. القيمة غير المجزّأة تُرفض حتى لو طابقت كلمة المرور حرفياً.
        assertFalse(PasswordHasher.verify(LEGACY_PASSWORD, LEGACY_PASSWORD))
        assertFalse(PasswordHasher.verify("", ""))
    }

    @Test
    fun `password verifier rejects attacker controlled excessive iterations`() {
        val salt = Base64.encodeToString(ByteArray(16), Base64.NO_WRAP)
        val derivedKey = Base64.encodeToString(ByteArray(32), Base64.NO_WRAP)
        val hostileHash = "pbkdf2:PBKDF2WithHmacSHA256:2147483647:$salt:$derivedKey"

        assertFalse(PasswordHasher.verify("password", hostileHash))
    }

    @Test
    fun `return amount prorates item discounts and tax but excludes delivery`() {
        val order =
            Order(
                id = 7,
                orderNumber = "ORD-7",
                totalAmount = m(215.0),
                taxAmount = m(25.0),
                deliveryFee = m(20.0),
                discountAmount = m(10.0),
            )
        val item =
            OrderItem(
                id = 42,
                orderId = order.id,
                productId = 4,
                productName = PRODUCT_NAME,
                quantity = q(2.0),
                unitPrice = m(100.0),
                discountAmount = m(20.0),
            )

        assertEquals(m(97.5), RefundCalculator.calculate(order, listOf(item), mapOf(item.id to q(1.0))))
        assertEquals(m(195.0), RefundCalculator.calculate(order, listOf(item), mapOf(item.id to q(2.0))))
        assertEquals(0L, RefundCalculator.calculate(order, listOf(item), mapOf(item.id to q(3.0))))
    }

    @Test
    fun `refund revenue excludes proportional tax and delivery`() {
        val order =
            Order(
                orderNumber = "ORD-TAX",
                totalAmount = m(125.0),
                taxAmount = m(15.0),
                deliveryFee = m(10.0),
            )

        assertEquals(m(100.0), RefundCalculator.calculateRefundAmountExcludingTax(order, m(115.0)))
        assertEquals(m(50.0), RefundCalculator.calculateRefundAmountExcludingTax(order, m(57.5)))
    }

    @Test
    fun `profit reverses cost only for returned stock`() {
        val orderItem =
            OrderItem(
                id = 12,
                orderId = 7,
                productId = 4,
                productName = "Product",
                quantity = q(2.0),
                unitPrice = m(55.0),
                unitCostQirsh = c(20.0),
            )
        val returnedItem =
            ReturnItem(
                returnTransactionId = 9,
                productId = orderItem.productId,
                productName = orderItem.productName,
                quantityReturned = q(1.0),
                unitPrice = m(55.0),
                refundSubtotal = m(55.0),
            )
        val transaction =
            ReturnTransaction(
                id = 9,
                returnNumber = "RET-9",
                orderId = orderItem.orderId,
                orderNumber = "ORD-7",
                totalRefundAmount = m(55.0),
                restockedToInventory = true,
            )

        assertEquals(
            m(20.0),
            FinancialReportCalculator.calculateRestockedCost(
                listOf(transaction),
                listOf(orderItem),
                listOf(returnedItem),
            ),
        )
        assertEquals(
            0L,
            FinancialReportCalculator.calculateRestockedCost(
                listOf(transaction.copy(restockedToInventory = false)),
                listOf(orderItem),
                listOf(returnedItem),
            ),
        )
    }

    @Test
    fun `inventory restock recomputes weighted average unit cost`() {
        assertEquals(
            c(3.0),
            InventoryCostCalculator.weightedAverageUnitCost(
                currentStockMilli = q(5.0),
                currentUnitCostMilliQirsh = c(2.0),
                receivedStockMilli = q(5.0),
                totalCostQirsh = m(20.0),
            ),
        )
        assertEquals(
            null,
            InventoryCostCalculator.weightedAverageUnitCost(
                currentStockMilli = q(5.0),
                currentUnitCostMilliQirsh = c(2.0),
                receivedStockMilli = 0L,
                totalCostQirsh = m(20.0),
            ),
        )
    }

    @Test
    fun `financial report includes order and item discounts`() {
        val order = Order(id = 7, orderNumber = "ORD-7", totalAmount = m(50.0), taxAmount = 0L, discountAmount = m(10.0))
        val orderItems =
            listOf(
                OrderItem(
                    id = 1,
                    orderId = 7,
                    productId = 1,
                    productName = "A",
                    quantity = q(1.0),
                    unitPrice = m(20.0),
                    discountAmount = m(4.0),
                ),
                OrderItem(
                    id = 2,
                    orderId = 8,
                    productId = 2,
                    productName = "B",
                    quantity = q(1.0),
                    unitPrice = m(30.0),
                    discountAmount = m(6.0),
                ),
            )

        assertEquals(
            m(14.0),
            FinancialReportCalculator.calculateTotalDiscounts(listOf(order), orderItems),
        )
    }

    @Test
    fun `full backup round trip preserves financial records and hashes legacy passwords`() {
        val order =
            Order(
                id = 1,
                orderNumber = "ORD-1",
                customerId = 8,
                totalAmount = m(115.0),
                taxAmount = m(15.0),
                customerPhone = "0500000000",
                customerAddress = "Riyadh",
                orderType = "DELIVERY",
                deliveryFee = m(10.0),
                discountAmount = m(2.0),
                discountType = DISCOUNT_TYPE_FIXED,
                discountValue = 2.0,
            )
        val orderItem =
            OrderItem(
                id = 2,
                orderId = order.id,
                productId = 3,
                productName = "Coffee",
                quantity = q(1.0),
                unitPrice = m(100.0),
                unitCostQirsh = m(20.0),
                discountAmount = m(5.0),
                discountType = DISCOUNT_TYPE_FIXED,
                discountValue = 5.0,
            )
        val returnTransaction =
            ReturnTransaction(
                id = 4,
                returnNumber = "RET-4",
                orderId = order.id,
                orderNumber = order.orderNumber,
                totalRefundAmount = m(50.0),
                restockedToInventory = true,
            )
        val legacyPassword = "legacy-password"
        val backupData =
            BackupHelper.FullBackupData(
                version = BackupHelper.FORMAT_VERSION,
                orders = listOf(order),
                orderItems = listOf(orderItem),
                purchaseInvoices =
                    listOf(
                        PurchaseInvoice(
                            id = 5,
                            invoiceNumber = "PUR-5",
                            supplierId = 6,
                            supplierName = "Supplier",
                            totalAmount = m(80.0),
                            paidAmount = m(30.0),
                            paymentType = "CASH",
                            paymentStatus = "PARTIAL",
                        ),
                    ),
                purchaseItems =
                    listOf(
                        PurchaseItem(
                            id = 7,
                            purchaseInvoiceId = 5,
                            stockItemId = 9,
                            itemName = "Beans",
                            unit = "g",
                            quantity = q(10.0),
                            unitCostMilli = c(8.0),
                            totalCost = m(80.0),
                        ),
                    ),
                returnTransactions = listOf(returnTransaction),
                returnItems =
                    listOf(
                        ReturnItem(
                            id = 10,
                            returnTransactionId = returnTransaction.id,
                            productId = 3,
                            productName = "Coffee",
                            quantityReturned = q(1.0),
                            unitPrice = m(50.0),
                            refundSubtotal = m(50.0),
                            orderItemId = orderItem.id,
                        ),
                    ),
                shifts = listOf(Shift(id = 11, shiftNumber = "SH-11", cashierName = "Cashier", actualCash = m(90.0))),
                users = listOf(User(id = 12, username = "cashier", displayName = "Cashier", passwordHash = legacyPassword)),
                suppliers = listOf(Supplier(id = 6, name = "Supplier")),
                heldInvoices = listOf(HeldInvoice(id = 13, referenceNote = "Table 1")),
                heldInvoiceItems = listOf(HeldInvoiceItem(id = 14, heldInvoiceId = 13, productId = 3)),
                orderItemIngredients =
                    listOf(
                        OrderItemIngredient(id = 15, orderItemId = orderItem.id, stockItemId = 16, quantityPerUnit = q(18.0)),
                    ),
            )

        val json = BackupHelper.createFullBackupJson(backupData)
        val restored = BackupHelper.parseFullBackupJson(json)

        assertEquals(BackupHelper.FORMAT_VERSION, restored.version)
        assertEquals(8L, restored.orders.single().customerId)
        assertEquals("DELIVERY", restored.orders.single().orderType)
        assertEquals(m(5.0), restored.orderItems.single().discountAmount)
        assertEquals(m(80.0), restored.purchaseItems.single().totalCost)
        assertEquals(m(50.0), restored.returnTransactions.single().totalRefundAmount)
        assertEquals(m(90.0), restored.shifts.single().actualCash!!)
        assertTrue(PasswordHasher.isHashed(restored.users.single().passwordHash))
        assertTrue(PasswordHasher.verify(legacyPassword, restored.users.single().passwordHash))
        assertFalse(json.contains(legacyPassword))
        assertEquals(13L, restored.heldInvoices.single().id)
        assertEquals(14L, restored.heldInvoiceItems.single().id)
        assertEquals(orderItem.id, restored.returnItems.single().orderItemId)
        assertEquals(q(18.0), restored.orderItemIngredients.single().quantityPerUnit)
    }

    @Test
    fun `minimal full backups without extended financial tables remain readable`() {
        val restored =
            BackupHelper.parseFullBackupJson(
                """{"version":1,"orders":[{"id":1,"orderNumber":"ORD-1","totalAmount":1000}]}""",
            )

        assertEquals(1, restored.version) // ملف بصيغة v1 (الإصدار المعتمد حالياً)
        assertEquals(0L, restored.orders.single().deliveryFee)
        assertTrue(restored.purchaseInvoices.isEmpty())
        assertTrue(restored.returnTransactions.isEmpty())
        assertTrue(restored.users.isEmpty())
    }

    @Test
    fun `returns and cancellations restock the recipe captured at checkout`(): Unit =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val database =
                Room
                    .inMemoryDatabaseBuilder(context, AppDatabase::class.java)
                    .allowMainThreadQueries()
                    .build()

            try {
                val dao = database.posDao()
                val ingredientId =
                    dao.createStockItemWithOpening(
                        Ingredient(name = "Beans", unit = "g", costPerUnitMilli = c(1.0), stockQuantity = q(0.0), minStockAlert = q(1.0)),
                        openingQty = q(10.0),
                    )
                val productId = dao.insertProductNew(Product(name = COFFEE_PRODUCT_NAME, price = m(10.0), trackingMode = "RECIPE"))
                dao.insertRecipe(Recipe(productId = productId, stockItemId = ingredientId, quantityRequired = q(1.0)))
                val repository = PosRepository(dao)
                val orderId =
                    repository.checkoutPaid(
                        cartItems =
                            listOf(
                                CartItem(Product(id = productId, name = COFFEE_PRODUCT_NAME, price = m(10.0), trackingMode = "RECIPE")),
                                CartItem(Product(id = productId, name = COFFEE_PRODUCT_NAME, price = m(10.0), trackingMode = "RECIPE")),
                            ),
                        taxRate = 0.0,
                        paymentMethod = "CARD",
                    )
                val order = dao.getOrderById(orderId)!!
                val orderItems = dao.getOrderItemsForOrderSync(orderId)
                assertEquals(q(8.0), dao.getIngredientById(ingredientId)!!.stockQuantity)

                dao.deleteRecipesForProduct(productId)
                dao.insertRecipe(Recipe(productId = productId, stockItemId = ingredientId, quantityRequired = q(3.0)))

                val firstReturnId = repository.processReturn(order, listOf(orderItems.first() to q(1.0)), "test", "CARD", true)
                assertTrue(firstReturnId > 0)
                assertEquals(q(9.0), dao.getIngredientById(ingredientId)!!.stockQuantity)
                assertEquals(-1L, repository.processReturn(order, listOf(orderItems.first() to q(1.0)), "duplicate", "CARD", true))

                val secondReturnId = repository.processReturn(order, listOf(orderItems.last() to q(1.0)), "test", "CARD", true)
                assertTrue(secondReturnId > 0)
                assertEquals(q(10.0), dao.getIngredientById(ingredientId)!!.stockQuantity)

                val cancellableOrderId =
                    repository.checkoutPaid(
                        cartItems = listOf(CartItem(Product(id = productId, name = "Coffee", price = m(10.0), trackingMode = "RECIPE"))),
                        taxRate = 0.0,
                        paymentMethod = "CARD",
                    )
                dao.deleteRecipesForProduct(productId)
                dao.insertRecipe(Recipe(productId = productId, stockItemId = ingredientId, quantityRequired = q(5.0)))

                assertTrue(dao.executeCancelOrderTransaction(cancellableOrderId))
                assertEquals(q(10.0), dao.getIngredientById(ingredientId)!!.stockQuantity)
            } finally {
                database.close()
            }
        }

    @Test
    fun `stock availability rejects insufficient missing and nonfinite stock`() {
        val currentStock = mapOf(1L to q(4.0), 2L to q(10.0))

        assertTrue(StockAvailability.canFulfill(currentStock, mapOf(1L to q(4.0), 2L to q(8.0))))
        assertFalse(StockAvailability.canFulfill(currentStock, mapOf(1L to q(5.0))))
        assertFalse(StockAvailability.canFulfill(currentStock, mapOf(3L to q(1.0))))
        assertFalse(StockAvailability.canFulfill(currentStock, mapOf(1L to -1L)))
    }

    @Test
    fun `expected shift cash counts expense cash out only once`() {
        val cashTransactions =
            listOf(
                CashTransaction(type = "IN", amount = m(100.0), reason = "رصيد افتتاحي", category = "OPENING_FLOAT"),
                CashTransaction(type = "IN", amount = m(5.0), reason = "إيداع يدوي"),
                CashTransaction(type = "OUT", amount = m(30.0), reason = "سحب مصروف: مستلزمات", category = "EXPENSE"),
                CashTransaction(type = "OUT", amount = m(10.0), reason = "سداد مستحقات مورد"),
            )

        val expectedCash =
            ShiftCashCalculator.calculateExpectedCash(
                openingCash = m(100.0),
                cashSales = m(200.0),
                cashReturns = m(15.0),
                expenses = m(30.0),
                cashTransactions = cashTransactions,
            )

        assertEquals(m(250.0), expectedCash)
    }
}
