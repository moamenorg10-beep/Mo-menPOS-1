package com.moamen.pos.domain.pricing

import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.DiscountType
import com.moamen.pos.domain.pricing.engine.CashRounding
import com.moamen.pos.util.Money

/** إجماليات السلة بالقرش. [total] = البنود بعد الخصم والضريبة + التوصيل، ومصدر كل الأرقام محرك [TaxCalculator]. */
data class CartTotals(
    val subtotalBeforeDiscount: Long,
    val itemDiscounts: Long,
    val orderDiscount: Long,
    val deliveryFee: Long,
    val invoice: TaxInvoiceResult,
    val roundingAdjustment: Long = 0L,
) {
    /** مجموع البنود بعد خصم الأصناف وقبل خصم الفاتورة (نفس `itemsSubtotal` القديم). */
    val itemsSubtotal: Long get() = (subtotalBeforeDiscount - itemDiscounts).coerceAtLeast(0L)
    val taxAmount: Long get() = invoice.taxTotal
    val netAmount: Long get() = invoice.netTotal
    val total: Long get() = invoice.total + deliveryFee + roundingAdjustment
}

/**
 * المدخل الوحيد لحساب إجمالي السلة (الشاشات والمستودع كلها تمر منه)، بدل تكرار الحساب في كل مكان:
 * خصم الصنف ← خصم الفاتورة (موزَّع على البنود) ← الضريبة لكل بند ← التوصيل (خارج الضريبة).
 */
object CartPricing {
    /** خصم الفاتورة بالقرش من مجموع البنود بعد خصم الأصناف (نسبة أو مبلغ ثابت، لا يتجاوز المجموع). */
    fun orderDiscountAmount(
        itemsSubtotal: Long,
        type: String,
        value: Double,
    ): Long =
        when (type) {
            DiscountType.PERCENTAGE -> Money.percentageDiscount(itemsSubtotal, value)
            DiscountType.FIXED -> Money.fromPounds(value).coerceAtMost(itemsSubtotal)
            else -> 0L
        }

    fun price(
        cart: List<CartItem>,
        orderDiscountType: String,
        orderDiscountValue: Double,
        deliveryFee: Long,
        context: TaxContext,
    ): CartTotals {
        val inputs =
            cart.map { item ->
                TaxLineInput(
                    grossAmount = item.subtotalBeforeDiscount,
                    discountAmount = item.itemDiscountAmount,
                    quantityMilli = item.quantity,
                    rate = context.rateFor(item.product.taxRateId),
                    priceIncludesTax = context.includesTax(item.product.priceIncludesTax),
                )
            }
        val itemsSubtotal = cart.sumOf { it.subtotal }
        val orderDiscount = orderDiscountAmount(itemsSubtotal, orderDiscountType, orderDiscountValue)
        val invoice = TaxCalculator.calculate(inputs, orderDiscount, context.exempt, context.roundingMode)
        val due = invoice.total + deliveryFee.coerceAtLeast(0L)
        val rounded = CashRounding.round(due, context.roundingStep, context.roundingDirection)
        return CartTotals(
            subtotalBeforeDiscount = cart.sumOf { it.subtotalBeforeDiscount },
            itemDiscounts = cart.sumOf { it.itemDiscountAmount },
            orderDiscount = invoice.orderDiscount,
            deliveryFee = deliveryFee.coerceAtLeast(0L),
            invoice = invoice,
            // لا تُقرَّب فاتورة إلى صفر
            roundingAdjustment = if (rounded.rounded > 0L) rounded.adjustment else 0L,
        )
    }
}
