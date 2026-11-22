package com.moamen.pos

import com.moamen.pos.data.model.CartDraftRow
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.DiscountType
import com.moamen.pos.data.model.KitchenItemStatus
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductVariant
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.util.BackupHelper
import com.moamen.pos.util.CartDraft
import com.moamen.pos.util.CartDrafts
import com.moamen.pos.util.RoomCartDraftStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** حفظ السلة تلقائياً: التحويل لـ JSON والاسترجاع ومخزن القاعدة (Room في الذاكرة، يحتاج org.json). */
class CartDraftTest : StockTestBase() {
    private val repository by lazy { PosRepository(dao) }
    private val store by lazy { RoomCartDraftStore(repository) }

    private fun product(
        id: Long,
        name: String = "شاي",
    ) = Product(id = id, name = name, categoryId = null, price = 2000L)

    private fun sentLine(p: Product) =
        CartItem(
            product = p,
            quantity = 2000L,
            itemDiscountType = DiscountType.FIXED,
            itemDiscountValue = 1.5,
            itemNote = "من غير سكر",
            kitchenBatch = 2,
            kitchenStatus = KitchenItemStatus.PREPARING,
            kitchenSentAt = 5_000L,
        )

    private fun draftOf(vararg items: CartItem) =
        CartDraft(
            lines = items.map(CartDrafts::lineOf),
            orderType = OrderType.DINE_IN,
            deliveryFee = 1500L,
            discountType = DiscountType.PERCENTAGE,
            discountValue = 10.0,
            redeemedPoints = 0,
            customerId = 7L,
            customerPhone = "0100",
            customerAddress = "شارع 1",
            tableNumber = "5",
            prepSecondsOverride = 600,
            savedAt = 123L,
        )

    // ---------------------------------------------------------------- JSON

    @Test
    fun encodeDecode_roundTripsEverythingIncludingKitchenFields() {
        val draft = draftOf(sentLine(product(1)))
        val back = CartDrafts.decode(CartDrafts.encode(draft))
        assertEquals(draft, back)
        assertEquals(2, back?.lines?.single()?.kitchenBatch)
        assertEquals("5", back?.tableNumber)
    }

    @Test
    fun encodeDecode_keepsNullsAsNull() {
        val draft = draftOf(CartItem(product = product(1))).copy(customerId = null, tableNumber = null, prepSecondsOverride = null)
        val back = CartDrafts.decode(CartDrafts.encode(draft))
        assertNull(back?.customerId)
        assertNull(back?.tableNumber)
        assertNull(back?.prepSecondsOverride)
        assertNull(back?.lines?.single()?.variantId)
        assertNull(back?.lines?.single()?.kitchenSentAt)
    }

    @Test
    fun decode_rejectsCorruptUnknownVersionAndEmpty() {
        assertNull(CartDrafts.decode(null))
        assertNull(CartDrafts.decode(""))
        assertNull(CartDrafts.decode("{not json"))
        assertNull(CartDrafts.decode("""{"v":99,"lines":[{"productId":1}]}"""))
        assertNull(CartDrafts.decode("""{"v":1,"lines":[]}"""))
        assertNull(CartDrafts.decode("""{"v":1}"""))
    }

    @Test
    fun decode_cleansBadValues() {
        val json =
            """{"v":1,"orderType":"BOGUS","discountType":"X","deliveryFee":-5,"redeemedPoints":-1,
            |"lines":[{"productId":1,"productName":"شاي","quantity":1000},{"noProductId":true}]}
            """.trimMargin()
        val draft = CartDrafts.decode(json)
        assertNotNull(draft)
        assertEquals(OrderType.DINE_IN, draft?.orderType)
        assertEquals(DiscountType.NONE, draft?.discountType)
        assertEquals(0L, draft?.deliveryFee)
        assertEquals(0, draft?.redeemedPoints)
        assertEquals(1, draft?.lines?.size)
    }

    // ---------------------------------------------------------------- الاسترجاع

    @Test
    fun toCartItems_restoresLineWithKitchenStateAndAddons() {
        val tea = product(1)
        val items = CartDrafts.toCartItems(draftOf(sentLine(tea)), listOf(tea), emptyList(), emptyMap())
        val line = items.single()
        assertEquals(2000L, line.quantity)
        assertEquals("من غير سكر", line.itemNote)
        assertEquals(2, line.kitchenBatch)
        assertEquals(KitchenItemStatus.PREPARING, line.kitchenStatus)
        assertTrue(line.isSent)
    }

    @Test
    fun toCartItems_dropsMissingRenamedAndNonPositiveLines() {
        val tea = product(1)
        val draft =
            draftOf(
                sentLine(tea),
                sentLine(product(2, "قهوة")),
                sentLine(product(3)),
                CartItem(product = product(4), quantity = 0L),
            )
        val items =
            CartDrafts.toCartItems(
                draft,
                products = listOf(tea, product(2, "اسم جديد"), product(4)),
                addons = emptyList(),
                variants = emptyMap(),
            )
        assertEquals(listOf(1L), items.map { it.product.id })
    }

    @Test
    fun toCartItems_dropsLineWhoseVariantWasDeleted_andKeepsExistingVariant() {
        val shirt = product(1, "تيشيرت")
        val variant = ProductVariant(id = 9, productId = 1, name = "L", combinationKey = "L")
        val withVariant = CartItem(product = shirt, variant = variant)
        val draft = draftOf(withVariant)

        assertTrue(CartDrafts.toCartItems(draft, listOf(shirt), emptyList(), emptyMap()).isEmpty())
        val kept = CartDrafts.toCartItems(draft, listOf(shirt), emptyList(), mapOf(9L to variant))
        assertEquals(9L, kept.single().variant?.id)
    }

    // ---------------------------------------------------------------- الملف

    @Test
    fun store_saveLoadClear() =
        runBlocking {
            assertNull(store.load())
            val draft = draftOf(sentLine(product(1)))
            store.save(draft)
            assertEquals(draft, store.load())

            // الكتابة التانية بتستبدل الأولى
            store.save(draft.copy(tableNumber = "9"))
            assertEquals("9", store.load()?.tableNumber)

            store.clear()
            assertNull(store.load())
        }

    @Test
    fun store_corruptPayloadLoadsAsNull() =
        runBlocking {
            dao.saveCartDraftRow(CartDraftRow(payload = "{broken", savedAt = 1L))
            assertNull(store.load())
        }

    @Test
    fun store_keepsASingleRow() =
        runBlocking {
            val draft = draftOf(sentLine(product(1)))
            store.save(draft)
            store.save(draft.copy(tableNumber = "7"))
            store.save(draft.copy(tableNumber = "8"))

            val rows =
                db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM cart_drafts").use { cursor ->
                    cursor.moveToFirst()
                    cursor.getInt(0)
                }
            assertEquals(1, rows)
            assertEquals("8", store.load()?.tableNumber)
        }

    /** تهيئة المصنع (`restoreFullDatabase` بنسخة فاضية) والاستعادة بيمسحوا المسودة: معرّفات المنتجات فيها بقت قديمة. */
    @Test
    fun restoreOrFactoryReset_clearsTheDraft() =
        runBlocking {
            store.save(draftOf(sentLine(product(1))))
            assertNotNull(store.load())

            repository.restoreFullDatabase(BackupHelper.FullBackupData())

            assertNull(store.load())
        }
}
