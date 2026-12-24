package com.moamen.pos

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.SectorPresets
import com.moamen.pos.data.model.DiscountType
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductAddon
import com.moamen.pos.data.repository.LookupRepository
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.ui.viewmodel.CartOperations
import com.moamen.pos.ui.viewmodel.CartState
import com.moamen.pos.ui.viewmodel.PermissionGate
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.CartDraft
import com.moamen.pos.util.CartDrafts
import com.moamen.pos.util.parseQuantityInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** سطر السلة: سطر جديد أو دمج حسب الإعداد، وكل عملية بتطبّق على سطرها بس. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CartLineModeTest : StockTestBase() {
    private val burger = Product(id = 1, name = "برجر", categoryId = null, price = 5_000L)
    private val cheese = ProductAddon(id = 1, name = "جبنة", price = 1_000L)

    private fun cartOps(
        state: CartState,
        newLine: Boolean,
    ): CartOperations =
        CartOperations(
            scope = CoroutineScope(Dispatchers.Unconfined),
            repository = PosRepository(dao),
            lookups = LookupRepository(dao),
            permissions = PermissionGate { null },
            context = ApplicationProvider.getApplicationContext<Context>(),
            state = state,
            appSettings = { AppSettings(newLinePerAdd = newLine, enableSoundEffects = false) },
            features = testFeatures { AppSettings() },
            heldInvoices = { emptyList() },
            allProductAddons = { listOf(cheese) },
        )

    @Test
    fun newLineMode_addsSeparateLines_andAddonAppliesToOneOnly() {
        val state = CartState()
        val ops = cartOps(state, newLine = true)
        ops.addToCart(burger)
        ops.addToCart(burger)
        val (first, second) = state.cart.value
        assertNotEquals(first.lineId, second.lineId)

        ops.updateCartItemAddons(second.lineId, listOf(cheese))

        assertEquals(listOf(5_000L, 6_000L), state.cart.value.map { it.subtotal })
    }

    @Test
    fun incrementAndRemove_targetTheirOwnLine() {
        val state = CartState()
        val ops = cartOps(state, newLine = true)
        ops.addToCart(burger)
        ops.addToCart(burger)
        val (first, second) = state.cart.value

        ops.incrementLine(second.lineId)
        assertEquals(listOf(1_000L, 2_000L), state.cart.value.map { it.quantity })

        ops.removeFromCart(first.lineId)
        assertEquals(listOf(second.lineId), state.cart.value.map { it.lineId })
    }

    @Test
    fun arrowsOnFractionalQuantity_applyImmediately() {
        val state = CartState()
        val ops = cartOps(state, newLine = true)
        ops.addToCart(burger, quantityMilli = 1_500L)
        val id =
            state.cart.value
                .single()
                .lineId

        ops.incrementLine(id)
        ops.incrementLine(id)
        assertEquals(
            3_500L,
            state.cart.value
                .single()
                .quantity,
        )

        ops.decrementLine(id)
        assertEquals(
            2_500L,
            state.cart.value
                .single()
                .quantity,
        )
    }

    @Test
    fun mergeMode_mergesIntoPlainLineOnly() {
        val state = CartState()
        val ops = cartOps(state, newLine = false)
        ops.addToCart(burger)
        ops.addToCart(burger)
        assertEquals(listOf(2_000L), state.cart.value.map { it.quantity })

        ops.updateCartItemAddons(
            state.cart.value
                .single()
                .lineId,
            listOf(cheese),
        )
        ops.addToCart(burger)
        ops.addToCart(burger)

        assertEquals(listOf(2_000L, 2_000L), state.cart.value.map { it.quantity })
        assertEquals(listOf(listOf(cheese), emptyList()), state.cart.value.map { it.selectedAddons })
    }

    @Test
    fun mergeMode_doesNotMergeIntoNotedLine() {
        val state = CartState()
        val ops = cartOps(state, newLine = false)
        ops.addToCart(burger)
        ops.updateCartItemNote(
            state.cart.value
                .single()
                .lineId,
            "بدون بصل",
        )
        ops.addToCart(burger)

        assertEquals(2, state.cart.value.size)
        assertEquals(
            DiscountType.NONE,
            state.cart.value
                .last()
                .itemDiscountType,
        )
    }

    @Test
    fun draft_keepsLineIds() {
        val state = CartState()
        val ops = cartOps(state, newLine = true)
        ops.addToCart(burger)
        ops.addToCart(burger)
        val draft =
            CartDraft(
                lines = state.cart.value.map(CartDrafts::lineOf),
                orderType = state.orderType.value,
                deliveryFee = 0L,
                discountType = DiscountType.NONE,
                discountValue = 0.0,
                redeemedPoints = 0,
                customerId = null,
                customerPhone = "",
                customerAddress = "",
                tableNumber = null,
                prepSecondsOverride = null,
                savedAt = 1L,
            )
        val decoded = requireNotNull(CartDrafts.decode(CartDrafts.encode(draft)))
        val restored = CartDrafts.toCartItems(decoded, listOf(burger), emptyList(), emptyMap())

        assertEquals(state.cart.value.map { it.lineId }, restored.map { it.lineId })
    }

    @Test
    fun typedQuantity_acceptsArabicDigits_andRejectsInvalid() {
        assertEquals(24_000L, parseQuantityInput("٢٤"))
        assertEquals(1_500L, parseQuantityInput("١٫٥"))
        assertEquals(250L, parseQuantityInput("0.25"))
        assertNull(parseQuantityInput(""))
        assertNull(parseQuantityInput("0"))
        assertNull(parseQuantityInput("-2"))
        assertNull(parseQuantityInput("6224000000000"))
    }

    @Test
    fun sectorDefaults_newLineForFoodOnly() {
        assertEquals(true, SectorPresets.forSector("RESTAURANT").newLinePerAdd)
        assertEquals(true, SectorPresets.forSector("BAKERY").newLinePerAdd)
        listOf("GENERAL", "SUPERMARKET", "PHARMACY", "RETAIL", "ELECTRONICS").forEach {
            assertEquals(false, SectorPresets.forSector(it).newLinePerAdd)
        }
    }
}
