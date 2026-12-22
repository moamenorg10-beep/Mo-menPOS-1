package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.CartDraft
import com.moamen.pos.util.CartDraftStore
import com.moamen.pos.util.CartDrafts
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * حفظ تلقائي للسلة الحالية على الجهاز، علشان الطلب ما يضيعش لو التطبيق اتقفل أو الموبايل فصل شحن (خصوصاً بعد
 * الإرسال للمطبخ، لأن السلة كانت في الذاكرة بس لحد ما تتعلّق أو تتدفع).
 *
 * - بعد أي تغيير في السلة (أصناف، كميات، حالة المطبخ، طاولة، عميل، خصم، نوع الطلب) بيتكتب ملف المسودة بعد تأخير قصير.
 * - لما السلة تفضى (دفع، تعليق، تفريغ) أو تبقى في وضع تعديل فاتورة محفوظة، المسودة بتتمسح.
 * - أول ما التطبيق يفتح، لو السلة فاضية، المسودة بترجع قبل ما يبدأ الحفظ (علشان السلة الفاضية ما تمسحهاش).
 * - الإرسال للمطبخ والدفع مش بيستنوا التأخير: بيستخدموا [CartState.draftFlush] و[CartState.draftClear] (حفظ/مسح فوري).
 *   كل عمليات الكتابة على الملف متسلسلة بقفل واحد، فمسح الدفع ما يتغلبش عليه حفظ متأخر.
 * - كل ده مقفول من غير زر `enableCartDraft` (افتراضياً مقفول): من غيره مفيش حفظ ولا استرجاع، وأي مسودة قديمة بتتمسح.
 */
internal class CartDraftSync(
    private val scope: CoroutineScope,
    private val repository: PosRepository,
    private val state: CartState,
    private val store: CartDraftStore,
    private val appSettings: () -> AppSettings,
    private val saveDelayMs: Long = DEFAULT_SAVE_DELAY_MS,
) {
    private val lock = Mutex()
    private val restored = CompletableDeferred<Unit>()

    fun start() {
        state.draftFlush = { persist() }
        state.draftClear = { clearNow() }
        scope.launch {
            try {
                restore()
            } finally {
                restored.complete(Unit)
            }
            observe()
        }
    }

    /** يستنى انتهاء الاسترجاع (للاختبارات: بديل الانتظار بالـpolling). */
    suspend fun awaitRestored() = restored.await()

    private suspend fun restore() {
        if (!appSettings().enableCartDraft) {
            // الميزة مقفولة: ما يفضلش على الجهاز مسودة قديمة فيها بيانات عملاء
            clearNow()
            return
        }
        val draft = store.load() ?: return
        if (state.cart.value.isNotEmpty() || state.editingOrderId.value != null) return

        val addons = repository.allProductAddons.first()
        val variants =
            draft.lines
                .mapNotNull { it.variantId }
                .distinct()
                .mapNotNull { id -> repository.getProductVariant(id)?.let { id to it } }
                .toMap()
        val items = CartDrafts.toCartItems(draft, repository.getAllProductsSync(), addons, variants)
        if (items.isEmpty()) {
            clearNow()
            return
        }
        val customer = draft.customerId?.let { id -> repository.allCustomers.first().firstOrNull { it.id == id } }

        // الكاشير ممكن يكون بدأ يضيف أصناف وإحنا بنحمّل: ما نكتبش فوقها
        if (state.cart.value.isNotEmpty() || state.editingOrderId.value != null) return
        apply(draft, items, customer)
    }

    private fun apply(
        draft: CartDraft,
        items: List<CartItem>,
        customer: Customer?,
    ) {
        state.wholesale.value = draft.wholesale
        state.cart.value = items
        state.orderType.value = draft.orderType
        state.deliveryFee.value = draft.deliveryFee
        state.orderDiscountType.value = draft.discountType
        state.orderDiscountValue.value = draft.discountValue
        state.redeemedPoints.value = draft.redeemedPoints
        state.selectedCustomer.value = customer
        state.customerPhone.value = draft.customerPhone
        state.customerAddress.value = draft.customerAddress
        state.tableNumber.value = draft.tableNumber
        state.prepSecondsOverride.value = draft.prepSecondsOverride
    }

    private suspend fun observe() {
        merge(
            state.cart.map { },
            state.orderType.map { },
            state.deliveryFee.map { },
            state.orderDiscountType.map { },
            state.orderDiscountValue.map { },
            state.redeemedPoints.map { },
            state.selectedCustomer.map { },
            state.customerPhone.map { },
            state.customerAddress.map { },
            state.tableNumber.map { },
            state.prepSecondsOverride.map { },
            state.editingOrderId.map { },
            state.wholesale.map { },
        ).collectLatest {
            // تغييرات متتالية بتتجمّع في كتابة واحدة
            delay(saveDelayMs)
            persist()
        }
    }

    /** يمسح الملف فوراً؛ السلة بتتفرّغ قبل النداء، فأي حفظ متأخر بعده بيلاقي سلة فاضية ويمسح بدل ما يكتب. */
    private suspend fun clearNow() = lock.withLock { store.clear() }

    private suspend fun persist() =
        lock.withLock {
            val cart = state.cart.value
            if (!appSettings().enableCartDraft || cart.isEmpty() || state.editingOrderId.value != null) {
                store.clear()
                return@withLock
            }
            store.save(
                CartDraft(
                    lines = cart.map(CartDrafts::lineOf),
                    orderType = state.orderType.value,
                    deliveryFee = state.deliveryFee.value,
                    discountType = state.orderDiscountType.value,
                    discountValue = state.orderDiscountValue.value,
                    redeemedPoints = state.redeemedPoints.value,
                    customerId = state.selectedCustomer.value?.id,
                    customerPhone = state.customerPhone.value,
                    customerAddress = state.customerAddress.value,
                    tableNumber = state.tableNumber.value,
                    prepSecondsOverride = state.prepSecondsOverride.value,
                    savedAt = System.currentTimeMillis(),
                    wholesale = state.wholesale.value,
                ),
            )
        }

    companion object {
        const val DEFAULT_SAVE_DELAY_MS = 250L
    }
}
