package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.DiscountType
import com.moamen.pos.domain.permission.ActionPermission
import com.moamen.pos.domain.permission.DiscountPolicy
import com.moamen.pos.domain.pricing.CartPricing
import com.moamen.pos.util.AppSettings

/**
 * سياسة الخصم اليدوي: أي صلاحيات عمليات يحتاجها خصم مقترح (الخصم نفسه، وتجاوز الحد الأقصى إن فُعّل). المنطق خالص في
 * [DiscountPolicy]؛ هنا فقط قراءة الإعدادات والمستخدم. يستعملها [CartDiscountOperations] للفرض والواجهة لمعرفة ما يلزم قبل الإرسال.
 */
internal class DiscountGuard(
    private val permissions: PermissionGate,
    private val appSettings: () -> AppSettings,
) {
    /** الصلاحيات الناقصة لخصم بمبلغ [discountAmount] من أساس [baseAmount] (قرش). فارغة = يُطبَّق بلا تجاوز. */
    fun required(
        discountAmount: Long,
        baseAmount: Long,
        isRemoval: Boolean = discountAmount <= 0L,
    ): Set<ActionPermission> {
        val limit = if (permissions.actionsEnforced()) appSettings().discountLimitPercent else 0
        val exceeds = DiscountPolicy.exceedsLimit(discountAmount, baseAmount, limit)
        return DiscountPolicy.required(isRemoval, exceeds) { permissions.can(it) }
    }

    fun requiredForItem(
        item: CartItem,
        type: String,
        value: Double,
    ): Set<ActionPermission> {
        val amount = item.copy(itemDiscountType = type, itemDiscountValue = sanitize(type, value)).itemDiscountAmount
        return required(amount, item.subtotalBeforeDiscount, isRemoval = type == DiscountType.NONE || value <= 0.0)
    }

    fun requiredForOrder(
        cart: List<CartItem>,
        type: String,
        value: Double,
    ): Set<ActionPermission> {
        val subtotal = cart.sumOf { it.subtotal }
        val amount = CartPricing.orderDiscountAmount(subtotal, type, sanitize(type, value))
        return required(amount, subtotal, isRemoval = type == DiscountType.NONE || value <= 0.0)
    }

    private fun sanitize(
        type: String,
        value: Double,
    ): Double = sanitizeDiscountValue(type, value)
}

/** قيمة الخصم المقبولة: النسبة بين 0 و100%، والمبلغ لا يقل عن صفر. */
private fun sanitizeDiscountValue(
    type: String,
    value: Double,
): Double =
    if (type == DiscountType.PERCENTAGE) {
        value.coerceIn(0.0, DiscountPolicy.MAX_PERCENT.toDouble())
    } else {
        value.coerceAtLeast(0.0)
    }

/**
 * الخصم اليدوي على الصنف والفاتورة. الفحص هنا (وليس في الواجهة): بلا صلاحية الخصم أو فوق الحد بلا إذن تجاوز مدير
 * ([PermissionGate.authorize]) لا يتغير شيء ويعيد false، فلا مسار يتخطاه ولو استُدعي الـViewModel مباشرة.
 * إزالة الخصم متاحة دائماً. مفتاح الخصم اليدوي في الإعدادات يبقى كما كان ويسبق كل فحص.
 */
internal class CartDiscountOperations(
    private val state: CartState,
    private val permissions: PermissionGate,
    private val appSettings: () -> AppSettings,
    private val indexOfLine: (productId: Long, variantId: Long?) -> Int,
) {
    private val guard = DiscountGuard(permissions, appSettings)

    @Suppress("ReturnCount") // فحوص مبكرة: كل فحص يخرج بنتيجته
    fun setOrderDiscount(
        type: String,
        value: Double,
    ): Boolean {
        // الخصم اليدوي معطّل من الإعدادات: لا يُقبل أي خصم جديد ويُمسح الموجود
        if (!appSettings().enableManualDiscount && type != DiscountType.NONE) {
            clearOrderDiscount()
            return false
        }
        if (!permissions.authorize(guard.requiredForOrder(state.cart.value, type, value))) return false
        state.redeemedPoints.value = 0
        state.orderDiscountType.value = type
        state.orderDiscountValue.value = sanitizeDiscountValue(type, value)
        return true
    }

    fun clearOrderDiscount() {
        state.orderDiscountType.value = DiscountType.NONE
        state.orderDiscountValue.value = 0.0
        state.redeemedPoints.value = 0
    }

    @Suppress("ReturnCount") // فحوص مبكرة: كل فحص يخرج بنتيجته
    fun setItemDiscount(
        productId: Long,
        type: String,
        value: Double,
        variantId: Long?,
    ): Boolean {
        val current = state.cart.value.toMutableList()
        val index = indexOfLine(productId, variantId)
        if (index < 0) return false
        if (!permissions.authorize(guard.requiredForItem(current[index], type, value))) return false
        current[index] =
            current[index].copy(
                itemDiscountType = type,
                itemDiscountValue = sanitizeDiscountValue(type, value),
            )
        state.cart.value = current
        return true
    }

    fun removeItemDiscount(
        productId: Long,
        variantId: Long?,
    ) {
        val current = state.cart.value.toMutableList()
        val index = indexOfLine(productId, variantId)
        if (index >= 0) {
            current[index] = current[index].copy(itemDiscountType = DiscountType.NONE, itemDiscountValue = 0.0)
            state.cart.value = current
        }
    }
}
