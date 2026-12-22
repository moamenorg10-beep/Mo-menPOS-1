package com.moamen.pos.data.dao

import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.domain.pricing.TaxLineResult

/**
 * لقطة الضريبة وقت البيع. لقطة البنود لازم تطابق السلة بند ببند، ومجاميعها تساوي الفاتورة بالقرش
 * (الضريبة، وإجمالي البنود + رسوم التوصيل) وإلا تُرفض المعاملة كلها.
 */
internal fun taxLinesConsistent(
    taxLines: List<TaxLineResult>?,
    itemCount: Int,
    order: Order,
): Boolean =
    taxLines == null ||
        (
            taxLines.size == itemCount &&
                taxLines.sumOf { it.taxAmount } == order.taxAmount &&
                taxLines.sumOf { it.totalAmount } + order.deliveryFee + order.roundingAdjustment == order.totalAmount
        )

/** ينسخ لقطة الضريبة إلى البند؛ بلا لقطة (null) يبقى البند بلا لقطة كالفواتير القديمة. */
internal fun OrderItem.withTaxSnapshot(tax: TaxLineResult?): OrderItem =
    if (tax == null) {
        this
    } else {
        copy(
            taxKind = tax.rate.kind,
            taxValue = tax.rate.value,
            taxName = tax.rate.name,
            taxNetAmount = tax.netAmount,
            taxAmount = tax.taxAmount,
            priceIncludesTax = tax.priceIncludesTax,
        )
    }
