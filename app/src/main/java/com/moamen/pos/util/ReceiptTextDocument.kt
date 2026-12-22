package com.moamen.pos.util

import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem

/**
 * فاتورة العميل بشكل «النص» كمستند صورة (خيار `receiptStyle = "TEXT"` ورجوع لو الشكل المتصل ما اترسمش). شكلها شكل
 * الإيصال النصي المعتاد بس بتتطبع صورة، فنفس النتيجة على 58 و80 ومن غير مشاكل ترميز العربي بين الطابعات.
 *
 * شروط الإظهار (الضريبة، الخصم، بيانات العميل، طريقة الدفع، الإضافات، الملاحظات، الباركود) نفس الشكل المتصل
 * ([ReceiptBitmapRenderer]) بالظبط، والمحتوى نفس [PrinterTicketsAndLabels.generatePreviewText].
 */
internal object ReceiptTextDocument {
    private const val NAME_WEIGHT = 0.52f
    private const val QTY_WEIGHT = 0.18f
    private const val TOTAL_WEIGHT = 0.30f
    private const val EXTRA_INSET = 14

    fun build(
        order: Order,
        items: List<OrderItem>,
        settings: PrinterSettings,
        currencySymbol: String,
        cashierName: String,
    ): PrintDocument =
        printDocument {
            header(settings)
            rule(RuleKind.DOUBLE)
            orderInfo(order, settings, cashierName)
            rule(RuleKind.THIN)
            row(
                DocCell("الصنف", NAME_WEIGHT, bold = true),
                DocCell("الكمية", QTY_WEIGHT, DocAlign.CENTER, bold = true, shrink = true),
                DocCell("الإجمالي", TOTAL_WEIGHT, DocAlign.LEFT, bold = true, shrink = true),
            )
            rule(RuleKind.THIN)
            items.forEachIndexed { index, item ->
                if (index > 0) rule(RuleKind.DASHED)
                itemRows(item, settings, currencySymbol)
            }
            rule(RuleKind.THIN)
            totals(order, items, settings, currencySymbol)
            rule(RuleKind.DOUBLE)
            footer(order, settings)
        }

    private fun DocBuilder.header(settings: PrinterSettings) {
        if (settings.showLogo && settings.logoUri.isNotBlank()) logo(settings.logoUri)
        center(settings.storeName.ifBlank { "الفاتورة" }, DocSize.XLARGE, bold = true)
        if (settings.storeSubtitle.isNotBlank()) center(settings.storeSubtitle, bold = true)
        if (settings.branchName.isNotBlank()) center("فرع: ${settings.branchName}", bold = true)
        if (settings.taxNumber.isNotBlank()) center("الرقم الضريبي: ${settings.taxNumber}", bold = true)
        if (settings.phone.isNotBlank()) center("هاتف: ${settings.phone}", bold = true)
        if (settings.address.isNotBlank()) center("العنوان: ${settings.address}", bold = true)
    }

    private fun DocBuilder.orderInfo(
        order: Order,
        settings: PrinterSettings,
        cashierName: String,
    ) {
        pair("رقم الفاتورة", order.orderNumber)
        pair("تاريخ الطلب", PrintDocuments.dateTime(order.createdAt))
        pair("نوع الطلب", PrintDocuments.orderTypeLabel(order.orderType))
        settings.tableNumberFor(order)?.let { pair(settings.tableLabel, it) }
        pair("العميل/الطاولة", order.customerName.ifBlank { "عميل نقدي" })
        if (settings.receiptShowCustomerInfo) {
            if (order.customerPhone.isNotBlank()) pair("رقم الهاتف", order.customerPhone)
            if (order.customerAddress.isNotBlank()) pair("عنوان التوصيل", order.customerAddress)
        }
        if (settings.receiptShowPaymentMethod) pair("طريقة الدفع", PrintDocuments.paymentName(order.paymentMethod))
        if (cashierName.isNotBlank()) pair("المستخدم", cashierName)
    }

    private fun DocBuilder.itemRows(
        item: OrderItem,
        settings: PrinterSettings,
        currencySymbol: String,
    ) {
        val lineTotal = Money.multiplyPriceByQty(item.unitPrice, item.quantity) - item.discountAmount
        row(
            DocCell(ReceiptLayout.itemTitle(item.productName, item.variantName), NAME_WEIGHT, bold = true),
            DocCell(item.quantity.formatQty(), QTY_WEIGHT, DocAlign.CENTER, bold = true, shrink = true),
            DocCell(Money.format(lineTotal), TOTAL_WEIGHT, DocAlign.LEFT, bold = true, shrink = true),
        )
        if (settings.receiptShowAddons && item.addonNames.isNotEmpty()) {
            text("+ إضافات: ${item.addonNames.joinToString("، ")}", DocSize.SMALL, bold = true, inset = EXTRA_INSET)
        }
        if (settings.receiptShowItemNotes && item.itemNote.isNotBlank()) {
            text("• ملاحظة: ${item.itemNote}", DocSize.SMALL, bold = true, inset = EXTRA_INSET)
        }
        if (item.promotionName.isNotBlank()) {
            text("• ${item.promotionName}", DocSize.SMALL, bold = true, inset = EXTRA_INSET)
        }
        if (settings.receiptShowItemDiscount && item.discountAmount > 0L) {
            val discount = PrintDocuments.money(item.discountAmount, currencySymbol)
            text("• (خصم صنف: -$discount)", DocSize.SMALL, bold = true, inset = EXTRA_INSET)
        }
    }

    private fun DocBuilder.totals(
        order: Order,
        items: List<OrderItem>,
        settings: PrinterSettings,
        currencySymbol: String,
    ) {
        val itemsSubtotal = items.sumOf { Money.multiplyPriceByQty(it.unitPrice, it.quantity) - it.discountAmount }
        val discounts = if (settings.showDiscountRow) receiptDiscountRows(items, settings.discountLabels) else emptyList()
        if (discounts.isNotEmpty()) {
            val gross = items.sumOf { Money.multiplyPriceByQty(it.unitPrice, it.quantity) }
            pair(settings.discountLabels.gross, PrintDocuments.money(gross, currencySymbol))
            discounts.forEach { (label, amount) -> pair(label, "-${PrintDocuments.money(amount, currencySymbol)}") }
        }
        pair("مجموع الأصناف", PrintDocuments.money(itemsSubtotal, currencySymbol))
        if (settings.showDiscountRow && order.discountAmount > 0L) {
            pair("خصم الفاتورة", "-${PrintDocuments.money(order.discountAmount, currencySymbol)}")
        }
        if (order.deliveryFee > 0L) pair("رسوم التوصيل", "+${PrintDocuments.money(order.deliveryFee, currencySymbol)}")
        if (settings.showTaxRow) {
            for (line in receiptTaxLines(order, items, "ضريبة القيمة المضافة:")) {
                pair(line.label.trimEnd(':', ' '), PrintDocuments.money(line.amount, currencySymbol))
            }
        }
        roundingReceiptRow(order, settings.discountLabels.rounding)?.let { (label, value) -> pair(label, value) }
        gap(GAP_SMALL)
        pair("الإجمالي", PrintDocuments.money(order.totalAmount, currencySymbol), DocSize.LARGE)
    }

    private fun DocBuilder.footer(
        order: Order,
        settings: PrinterSettings,
    ) {
        if (settings.welcomeMessage.isNotBlank()) center(settings.welcomeMessage, bold = true)
        if (settings.footerMessage.isNotBlank()) center(settings.footerMessage, bold = true)
        if (settings.footerNote.isNotBlank()) center(settings.footerNote, bold = true)
        if (settings.receiptShowBarcode) barcode(order.orderNumber)
        gap(GAP_SECTION)
    }
}
