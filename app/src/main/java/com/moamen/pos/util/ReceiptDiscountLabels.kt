package com.moamen.pos.util

import com.moamen.pos.data.model.OrderItem

/** عناوين صفوف الخصم، تُملأ من `strings.xml` وقت قراءة إعدادات الطباعة. */
data class ReceiptDiscountLabels(
    val gross: String = "",
    val promotion: String = "",
    val customer: String = "",
    val manual: String = "",
)

/**
 * صفوف خصومات البنود المحفوظة على الإيصال: كل عرض باسمه، ثم خصم العميل، ثم اليدوي. المبالغ بالقرش وموجبة.
 * فارغة إن لم يكن في الفاتورة خصم آلي (يبقى الإيصال كما كان).
 */
fun receiptDiscountRows(
    items: List<OrderItem>,
    labels: ReceiptDiscountLabels,
): List<Pair<String, Long>> {
    if (items.none { it.promotionDiscountAmount > 0L || it.customerDiscountAmount > 0L }) return emptyList()
    val promotions =
        items
            .filter { it.promotionDiscountAmount > 0L }
            .groupBy { it.promotionName.ifBlank { labels.promotion } }
            .map { (name, rows) -> name to rows.sumOf { it.promotionDiscountAmount } }
    val customer = items.sumOf { it.customerDiscountAmount }
    val manual = items.sumOf { it.discountAmount - it.promotionDiscountAmount - it.customerDiscountAmount }
    return (promotions + (labels.customer to customer) + (labels.manual to manual)).filter { it.second > 0L }
}

/** صفوف خصومات البنود إن كان صف الخصم ظاهراً في إعدادات الطباعة. */
internal fun PrinterSettings.shownDiscountRows(items: List<OrderItem>): List<Pair<String, Long>> =
    if (showDiscountRow) {
        receiptDiscountRows(items, discountLabels)
    } else {
        emptyList()
    }
