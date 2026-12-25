package com.moamen.pos.data

import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.domain.pricing.TaxRefundCalculator
import com.moamen.pos.domain.pricing.TaxRefundShare
import com.moamen.pos.util.Money
import java.math.BigDecimal
import java.math.RoundingMode

/** أقصى ما يُسترد من الفاتورة: التقريب لأعلى لا يُرد (المرحلة 4ج). */
val Order.refundableTotal: Long get() = totalAmount - roundingAdjustment.coerceAtLeast(0L)

class OrderPointsSnapshot(
    val totalAmount: Long,
    val roundingAdjustment: Long,
    val deliveryFee: Long,
    val taxAmount: Long,
    val pointsEarned: Long,
)

object RefundCalculator {
    fun calculateRefundAmountExcludingTax(
        order: Order,
        refundAmount: Long,
    ): Long {
        val goodsTotal = order.totalAmount - order.roundingAdjustment
        return calculateRefundAmountExcludingTax(goodsTotal, order.deliveryFee, order.taxAmount, refundAmount)
    }

    /** نقاط الولاء المعكوسة بعد استرداد [refundedTotal] من الفاتورة (تُستعمل في إعادة حساب المزامنة). */
    fun reversedPoints(
        order: OrderPointsSnapshot,
        refundedTotal: Long,
    ): Long {
        val basis = (order.totalAmount - order.roundingAdjustment - order.taxAmount - order.deliveryFee).coerceAtLeast(0L)
        if (basis <= 0L || order.pointsEarned <= 0L) return 0L
        val refundedNet =
            calculateRefundAmountExcludingTax(
                order.totalAmount - order.roundingAdjustment,
                order.deliveryFee,
                order.taxAmount,
                refundedTotal,
            )
        return (order.pointsEarned * refundedNet / basis).coerceIn(0L, order.pointsEarned)
    }

    /** نفس الحساب من أرقام الطلب مباشرة (تقارير SQL لا تحمّل الطلب كاملاً). */
    fun calculateRefundAmountExcludingTax(
        orderTotal: Long,
        deliveryFee: Long,
        tax: Long,
        refundAmount: Long,
    ): Long {
        if (refundAmount <= 0L) return 0L

        val amountIncludingTax = (orderTotal - deliveryFee).coerceAtLeast(0L)
        if (amountIncludingTax <= 0L) return 0L

        val amountExcludingTax = (amountIncludingTax - tax.coerceAtLeast(0L)).coerceAtLeast(0L)
        return BigDecimal
            .valueOf(refundAmount)
            .multiply(BigDecimal.valueOf(amountExcludingTax))
            .divide(BigDecimal.valueOf(amountIncludingTax), 0, RoundingMode.HALF_UP)
            .longValueExact()
    }

    /**
     * إجمالي الاسترداد (بالضريبة) لكميات [quantities] (مفتاحها معرّف البند). بنود اللقطة تُسترد بصافيها وضريبتها المحفوظين
     * بفرق تراكمي مع [alreadyReturned] (المرتجع سابقاً لكل بند)، والبنود القديمة بالتوزيع النسبي القديم.
     */
    fun calculate(
        order: Order,
        orderItems: List<OrderItem>,
        quantities: Map<Long, Long>,
        alreadyReturned: Map<Long, Long> = emptyMap(),
    ): Long {
        val itemsById = orderItems.associateBy { it.id }
        if (quantities.any { (id, qty) ->
                val item = itemsById[id]
                item == null || qty < 0L || qty > item.quantity
            }
        ) {
            return 0L
        }
        val refundAmount =
            orderItems.sumOf { item ->
                val quantity = quantities[item.id] ?: 0L
                when {
                    quantity <= 0L -> 0L
                    item.hasTaxSnapshot -> snapshotRefund(item, quantity, alreadyReturned).totalAmount
                    else -> calculateItemRefundAmount(order, orderItems, item, quantity)
                }
            }
        return refundAmount.coerceIn(0L, (order.refundableTotal - order.deliveryFee).coerceAtLeast(0L))
    }

    /** حصة استرداد بند له لقطة ضريبة: صافٍ + ضريبة بنسبة اللقطة المحفوظة وقت البيع. */
    fun snapshotRefund(
        item: OrderItem,
        quantity: Long,
        alreadyReturned: Map<Long, Long>,
    ): TaxRefundShare {
        val before = alreadyReturned[item.id] ?: 0L
        return TaxRefundCalculator.lineRefund(item.taxNetAmount, item.taxAmount, item.quantity, before, quantity)
    }

    /** الضريبة داخل استرداد [refundAmount] لبند: من لقطته إن وُجدت، وإلا بنسبة ضريبة فاتورته القديمة. */
    fun refundTax(
        order: Order,
        item: OrderItem,
        quantity: Long,
        refundAmount: Long,
        alreadyReturned: Map<Long, Long>,
    ): Long =
        if (item.hasTaxSnapshot) {
            snapshotRefund(item, quantity, alreadyReturned).taxAmount
        } else {
            (refundAmount - calculateRefundAmountExcludingTax(order, refundAmount)).coerceAtLeast(0L)
        }

    private fun calculateItemRefundAmount(
        order: Order,
        orderItems: List<OrderItem>,
        item: OrderItem,
        quantity: Long,
    ): Long {
        if (item.quantity <= 0L || quantity <= 0L) return 0L
        val itemsSubtotal =
            orderItems.sumOf { orderItem ->
                (Money.multiplyPriceByQty(orderItem.unitPrice, orderItem.quantity) - orderItem.discountAmount).coerceAtLeast(0L)
            }
        if (itemsSubtotal <= 0L) return 0L

        val itemSubtotal = (Money.multiplyPriceByQty(item.unitPrice, item.quantity) - item.discountAmount).coerceAtLeast(0L)
        val orderDiscount = order.discountAmount.coerceAtLeast(0L).coerceAtMost(itemsSubtotal)
        val allocatedOrderDiscount =
            BigDecimal
                .valueOf(orderDiscount)
                .multiply(BigDecimal.valueOf(itemSubtotal))
                .divide(BigDecimal.valueOf(itemsSubtotal), 0, RoundingMode.HALF_UP)
                .longValueExact()
        val taxableItemsSubtotal = (itemsSubtotal - orderDiscount).coerceAtLeast(0L)
        val discountedItemSubtotal = (itemSubtotal - allocatedOrderDiscount).coerceAtLeast(0L)
        val returnedSubtotal =
            BigDecimal
                .valueOf(discountedItemSubtotal)
                .multiply(BigDecimal.valueOf(quantity))
                .divide(BigDecimal.valueOf(item.quantity), 0, RoundingMode.HALF_UP)
                .longValueExact()
        val returnedTax =
            if (taxableItemsSubtotal > 0L) {
                BigDecimal
                    .valueOf(order.taxAmount.coerceAtLeast(0L))
                    .multiply(BigDecimal.valueOf(returnedSubtotal))
                    .divide(BigDecimal.valueOf(taxableItemsSubtotal), 0, RoundingMode.HALF_UP)
                    .longValueExact()
            } else {
                0L
            }
        return returnedSubtotal + returnedTax
    }
}
