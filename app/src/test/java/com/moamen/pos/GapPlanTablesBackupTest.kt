package com.moamen.pos

import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.CustomerDiscountEntity
import com.moamen.pos.data.model.CustomerGroup
import com.moamen.pos.data.model.CustomerPayment
import com.moamen.pos.data.model.CustomerPaymentAllocation
import com.moamen.pos.data.model.GapPlanTables
import com.moamen.pos.data.model.LoyaltyTier
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderPayment
import com.moamen.pos.data.model.PaymentAccountingKinds
import com.moamen.pos.data.model.PaymentMethod
import com.moamen.pos.data.model.PaymentType
import com.moamen.pos.data.model.PriceListEntity
import com.moamen.pos.data.model.PriceListItemEntity
import com.moamen.pos.data.model.PromotionEffectKinds
import com.moamen.pos.data.model.PromotionEntity
import com.moamen.pos.data.model.PromotionItemEntity
import com.moamen.pos.data.model.PromotionQuantityModes
import com.moamen.pos.data.model.TableClaim
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.util.BackupHelper
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * جداول خطة Aronium المضافة مخططاً (التسعير، الدفع، المجموعات، الولاء، حجز الطاولات) والأعمدة الجديدة في العملاء والمنتجات
 * والفواتير: تسافر مع النسخة الاحتياطية وتُستعاد على قاعدة حقيقية بمفاتيحها الأجنبية، والنسخ القديمة بلا أقسامها تُقرأ فارغة.
 */
class GapPlanTablesBackupTest : StockTestBase() {
    private val promotion =
        PromotionEntity(id = 1, name = "Happy Hour", daysMask = 0b0011111, dailyStartMinute = 960, dailyEndMinute = 1080)

    private fun tables(
        productId: Long,
        customerId: Long,
        orderId: Long,
        paymentId: Long,
    ) = GapPlanTables(
        promotions = listOf(promotion),
        promotionItems =
            listOf(
                PromotionItemEntity(
                    id = 1,
                    promotionId = 1,
                    productId = productId,
                    effectKind = PromotionEffectKinds.PERCENT,
                    effectValue = 1000,
                    quantityMode = PromotionQuantityModes.NEXT_UNITS,
                    buyQtyMilli = 2000,
                    getQtyMilli = 1000,
                ),
            ),
        customerGroups = listOf(CustomerGroup(id = 1, name = "VIP")),
        customerDiscounts =
            listOf(CustomerDiscountEntity(id = 1, customerId = customerId, productId = productId, percentBasisPoints = 500)),
        priceLists = listOf(PriceListEntity(id = 1, name = "Wholesale", allowPromotions = false)),
        priceListItems = listOf(PriceListItemEntity(id = 1, priceListId = 1, productId = productId, unitPrice = 9500)),
        paymentTypes =
            listOf(
                PaymentType(id = 1, name = "Cash", accountingKind = PaymentAccountingKinds.CASH, allowsChange = true, systemKey = "CASH"),
                PaymentType(
                    id = 2,
                    name = "Credit",
                    accountingKind = PaymentAccountingKinds.CREDIT,
                    countsAsPaid = false,
                    systemKey = "CREDIT",
                ),
            ),
        orderPayments =
            listOf(
                OrderPayment(
                    id = 1,
                    orderId = orderId,
                    paymentTypeId = 1,
                    amount = 4000,
                    typeName = "Cash",
                    accountingKind = PaymentAccountingKinds.CASH,
                ),
            ),
        customerPaymentAllocations =
            listOf(CustomerPaymentAllocation(id = 1, customerPaymentId = paymentId, orderId = orderId, amount = 1500)),
        loyaltyTiers = listOf(LoyaltyTier(id = 1, name = "Gold", minPoints = 500, earnMultiplierBasisPoints = 15000)),
        tableClaims = listOf(TableClaim(id = 1, tableNumber = "T5", deviceId = "dev-a", expiresAt = 1_000_000L)),
    )

    @Test
    fun everyNewTableSurvivesAJsonRoundTrip() {
        val original = tables(productId = 7, customerId = 8, orderId = 9, paymentId = 10)
        val data = BackupHelper.FullBackupData(BackupHelper.FORMAT_VERSION, gapPlan = original)
        val restored = BackupHelper.parseFullBackupJson(BackupHelper.createFullBackupJson(data)).gapPlan
        assertEquals(original, restored)
    }

    @Test
    fun anOldBackupWithoutTheSectionsRestoresAsEmptyTables() {
        val json = JSONObject(BackupHelper.createFullBackupJson(BackupHelper.FullBackupData(BackupHelper.FORMAT_VERSION)))
        val sections =
            listOf(
                "promotions",
                "promotionItems",
                "customerDiscounts",
                "priceLists",
                "priceListItems",
                "paymentTypes",
                "orderPayments",
                "customerPaymentAllocations",
                "customerGroups",
                "loyaltyTiers",
                "tableClaims",
            )
        sections.forEach { json.remove(it) }
        assertEquals(GapPlanTables(), BackupHelper.parseFullBackupJson(json.toString()).gapPlan)
    }

    @Test
    fun newColumnsOfExistingTablesRoundTripAndOldBackupsGetDefaults() {
        val customer =
            Customer(id = 1, name = "Sara", priceListId = 3, groupId = 4, cardNumber = "C-100", email = "s@x.com", birthDate = 86_400_000L)
        val data = BackupHelper.FullBackupData(BackupHelper.FORMAT_VERSION, customers = listOf(customer))
        val restored = BackupHelper.parseFullBackupJson(BackupHelper.createFullBackupJson(data)).customers.single()
        assertEquals(
            listOf(3L, 4L, "C-100", "s@x.com", 86_400_000L),
            listOf(restored.priceListId, restored.groupId, restored.cardNumber, restored.email, restored.birthDate),
        )

        val json = JSONObject(BackupHelper.createFullBackupJson(data))
        val row = json.getJSONArray("customers").getJSONObject(0)
        listOf("priceListId", "groupId", "cardNumber", "email", "birthDate").forEach { row.remove(it) }
        val old = BackupHelper.parseFullBackupJson(json.toString()).customers.single()
        assertEquals(listOf(null, null, null, "", null), listOf(old.priceListId, old.groupId, old.cardNumber, old.email, old.birthDate))
    }

    @Test
    fun newTablesExportAndRestoreOnARealDatabaseWithTheirForeignKeys() =
        runBlocking {
            val repo = PosRepository(dao)
            val product = newSimpleProduct("Tea", 10.0)
            val customerId = dao.insertCustomer(Customer(name = "Sara"))
            val order = Order(orderNumber = "ORD-${System.nanoTime()}", totalAmount = 4000, paymentMethod = PaymentMethod.CASH)
            val orderId = dao.insertOrder(order)
            val payment =
                CustomerPayment(
                    customerId = customerId,
                    amount = 1500,
                    method = "CASH",
                    note = "",
                    createdAt = 1L,
                    shiftId = null,
                    userId = null,
                )
            val paymentId = dao.insertCustomerPayment(payment)
            val original = tables(product.id, customerId, orderId, paymentId)

            dao.insertPromotions(original.promotions)
            dao.insertCustomerGroups(original.customerGroups)
            dao.insertPriceLists(original.priceLists)
            dao.insertPaymentTypes(original.paymentTypes)
            dao.insertLoyaltyTiers(original.loyaltyTiers)
            dao.insertTableClaims(original.tableClaims)
            dao.insertPromotionItems(original.promotionItems)
            dao.insertPriceListItems(original.priceListItems)
            dao.insertCustomerDiscounts(original.customerDiscounts)
            dao.insertOrderPayments(original.orderPayments)
            dao.insertCustomerPaymentAllocations(original.customerPaymentAllocations)

            val json = BackupHelper.createFullBackupJson(repo.exportFullBackupData())
            repo.restoreFullDatabase(BackupHelper.parseFullBackupJson(json))

            val after = repo.exportFullBackupData().gapPlan
            assertEquals(original, after)
            assertTrue(after.promotionItems.single().productId == product.id)
        }
}
