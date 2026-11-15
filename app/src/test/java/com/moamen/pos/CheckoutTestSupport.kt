package com.moamen.pos

import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.util.Money

/**
 * يحسب إجمالي الفاتورة المتوقع بنفس قواعد الشاشة (خصم الأصناف -> خصم الفاتورة -> الضريبة -> التوصيل).
 *
 * متعمَّد أنه مكتوب هنا مستقلًا عن [PosRepository.checkout] كي لا يختبر الكود نفسه بنفسه:
 * أي اختلاف بين هذه القاعدة وقاعدة الإنتاج يظهر كرفض للدفع (-1) في الاختبارات.
 */
fun expectedCheckoutTotal(
    cartItems: List<CartItem>,
    taxRate: Double = 0.0,
    orderType: String = "DINE_IN",
    deliveryFee: Long = 0L,
    orderDiscountType: String = "NONE",
    orderDiscountValue: Double = 0.0,
): Long {
    val itemsSubtotal = cartItems.sumOf { it.subtotal }
    val orderDiscount =
        when (orderDiscountType) {
            "PERCENTAGE" -> Money.percentageDiscount(itemsSubtotal, orderDiscountValue)
            "FIXED" -> Money.fromPounds(orderDiscountValue).coerceAtMost(itemsSubtotal)
            else -> 0L
        }
    val taxable = (itemsSubtotal - orderDiscount).coerceAtLeast(0L)
    val taxRatePercent = if (taxRate <= 1.0 && taxRate > 0.0) taxRate * 100.0 else taxRate
    val tax = Money.calculateTax(taxable, taxRatePercent)
    val delivery = if (orderType == "DELIVERY") deliveryFee.coerceAtLeast(0L) else 0L
    return taxable + tax + delivery
}

/**
 * [PosRepository.checkout] مع دفع كامل مطابق للإجمالي (نقدي، أو بطاقة لو [paymentMethod] == "CARD").
 *
 * الـ checkout الحقيقي يرفض (-1) أي فاتورة مجموع مدفوعاتها لا يساوي إجماليها، فاستدعاؤه
 * بدون مبالغ دفع في الاختبارات يرجع -1 قبل أي معاملة. استخدم هذه الدالة في أي اختبار
 * هدفه المخزون/الوصفات/المرتجعات لا قاعدة الدفع نفسها.
 * الوسائط الافتراضية مطابقة لافتراضيات [PosRepository.checkout].
 */
suspend fun PosRepository.checkoutPaid(
    cartItems: List<CartItem>,
    taxRate: Double = 0.0,
    paymentMethod: String = "CASH",
    customerId: Long? = null,
    orderType: String = "DINE_IN",
    deliveryFee: Long = 0L,
    orderDiscountType: String = "NONE",
    orderDiscountValue: Double = 0.0,
    pointsRedeemed: Int = 0,
    allowNegativeStock: Boolean = false,
    enableAutoBomDeduction: Boolean = true,
    blockExpiredSales: Boolean = false,
    replaceOrderId: Long? = null,
): Long {
    val total =
        expectedCheckoutTotal(
            cartItems = cartItems,
            taxRate = taxRate,
            orderType = orderType,
            deliveryFee = deliveryFee,
            orderDiscountType = orderDiscountType,
            orderDiscountValue = orderDiscountValue,
        )
    val isCard = paymentMethod == "CARD"
    return checkout(
        cartItems = cartItems,
        taxRate = taxRate,
        paymentMethod = paymentMethod,
        customerId = customerId,
        orderType = orderType,
        deliveryFee = deliveryFee,
        orderDiscountType = orderDiscountType,
        orderDiscountValue = orderDiscountValue,
        pointsRedeemed = pointsRedeemed,
        cashPaid = if (isCard) 0L else total,
        cardPaid = if (isCard) total else 0L,
        allowNegativeStock = allowNegativeStock,
        enableAutoBomDeduction = enableAutoBomDeduction,
        blockExpiredSales = blockExpiredSales,
        replaceOrderId = replaceOrderId,
    )
}
