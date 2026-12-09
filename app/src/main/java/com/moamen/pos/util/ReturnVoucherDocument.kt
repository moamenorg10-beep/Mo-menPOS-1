package com.moamen.pos.util

import com.moamen.pos.data.model.ReturnItem
import com.moamen.pos.data.model.ReturnTransaction

/** إشعار مرتجع المبيعات كمستند صورة. نفس محتوى `EscPosHelper.buildReturnReceiptText` (نص المعاينة والمشاركة). */
internal object ReturnVoucherDocument {
    private const val NAME_WEIGHT = 0.52f
    private const val QTY_WEIGHT = 0.18f
    private const val AMOUNT_WEIGHT = 0.30f
    private const val EXTRA_INSET = 14

    fun build(
        returnTx: ReturnTransaction,
        items: List<ReturnItem>,
        storeName: String,
        currencySymbol: String,
    ): PrintDocument =
        printDocument {
            center(storeName, DocSize.LARGE, bold = true)
            center("إشعار دائن - مرتجع مبيعات", bold = true)
            center("RETURN / REFUND VOUCHER", DocSize.SMALL, bold = true)
            rule(RuleKind.DOUBLE)
            pair("رقم إشعار المرتجع", "#${returnTx.returnNumber}")
            pair("رقم الفاتورة الأصلية", "#${returnTx.orderNumber}")
            pair("التاريخ والوقت", PrintDocuments.dateTime(returnTx.createdAt))
            if (returnTx.customerName.isNotBlank()) pair("العميل", returnTx.customerName)
            pair("طريقة الاسترداد", PrintDocuments.paymentName(returnTx.refundMethod))
            if (returnTx.reason.isNotBlank()) pair("سبب الإرجاع", returnTx.reason)
            pair("إعادة للمخزون", if (returnTx.restockedToInventory) "نعم (تمت استعادة المكونات)" else "لا (تالف/إتلاف)")
            rule(RuleKind.THIN)
            row(
                DocCell("الأصناف المسترجعة", NAME_WEIGHT, bold = true),
                DocCell("الكمية", QTY_WEIGHT, DocAlign.CENTER, bold = true, shrink = true),
                DocCell("المبلغ", AMOUNT_WEIGHT, DocAlign.LEFT, bold = true, shrink = true),
            )
            rule(RuleKind.THIN)
            items.forEachIndexed { index, item ->
                if (index > 0) rule(RuleKind.DASHED)
                row(
                    DocCell(ReceiptLayout.itemTitle(item.productName, item.variantName), NAME_WEIGHT, bold = true),
                    DocCell(item.quantityReturned.formatQty(), QTY_WEIGHT, DocAlign.CENTER, bold = true, shrink = true),
                    DocCell(Money.format(item.refundSubtotal), AMOUNT_WEIGHT, DocAlign.LEFT, bold = true, shrink = true),
                )
                if (item.addonsText.isNotBlank()) text("• ${item.addonsText}", DocSize.SMALL, bold = true, inset = EXTRA_INSET)
            }
            rule(RuleKind.THIN)
            // المسترد فعلياً للعميل = المرتجع ناقص الجزء الآجل الذي أُلغي من دينه (لم يُدفع أصلاً)
            val cancelledCredit = returnTx.totalRefundAmount - returnTx.settledAmount
            if (cancelledCredit > 0L) {
                pair("قيمة المرتجع", PrintDocuments.money(returnTx.totalRefundAmount, currencySymbol))
                pair("ملغى من الآجل", PrintDocuments.money(cancelledCredit, currencySymbol))
            }
            pair("إجمالي المبلغ المسترد", PrintDocuments.money(returnTx.settledAmount, currencySymbol), DocSize.LARGE)
            rule(RuleKind.DOUBLE)
            center("تمت تسوية الحساب وإصدار الإشعار بنجاح", bold = true)
            center("*** إشعار مرتجع رسمي ***", bold = true)
            gap(GAP_SECTION)
        }
}
