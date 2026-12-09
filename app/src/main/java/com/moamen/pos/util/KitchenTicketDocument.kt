package com.moamen.pos.util

import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.OrderType

/**
 * بون المطبخ كمستند صورة. نفس شروط الإظهار بتاعة [PrinterTicketsAndLabels.buildKitchenLines] (اللي بتفضل مصدر نص
 * المعاينة والمشاركة): رقم الطلب والتاريخ والنوع والعميل وبيانات التوصيل والإضافات والملاحظات كلها بالإعدادات،
 * ورقم الطاولة دايماً كبير، والدفعات والإلغاء بعناوينهم.
 *
 * الكمية كبيرة في عمود لوحدها والصنف جنبها، فالمطبخ يقراها من بعيد.
 */
internal object KitchenTicketDocument {
    private const val EXTRA_INSET = 14
    private const val QTY_WEIGHT = 0.22f
    private const val NAME_WEIGHT = 0.78f

    fun build(
        order: Order,
        items: List<OrderItem>,
        settings: PrinterSettings,
        sectionTitle: String = "",
    ): PrintDocument =
        printDocument {
            banner("أوردر المطبخ / التحضير")
            // لما البون يتقسم على أكتر من محطة، اسم المحطة بيبان فوق كل جزء
            if (sectionTitle.isNotBlank()) center(sectionTitle, DocSize.LARGE, bold = true)
            val kitchenBatch = items.maxOfOrNull { it.kitchenBatch } ?: 0
            val onlyCancelled = items.isNotEmpty() && items.all { it.kitchenCancelledAt != null }
            if (onlyCancelled && settings.kitchenCancelHeader.isNotBlank()) {
                banner(settings.kitchenCancelHeader)
            } else if (kitchenBatch > 1 && settings.kitchenAdditionLabel.isNotBlank()) {
                center("${settings.kitchenAdditionLabel} $kitchenBatch", DocSize.LARGE, bold = true)
            }
            rule(RuleKind.DOUBLE)
            orderInfo(order, settings)
            rule(RuleKind.THIN)
            text("الأصناف المطلوبة للتحضير:", bold = true)
            rule(RuleKind.THIN)
            items.forEachIndexed { index, item ->
                if (index > 0) rule(RuleKind.DASHED)
                itemRows(item, settings)
            }
            rule(RuleKind.DOUBLE)
            center("*** بون تحضير المطبخ ***", bold = true)
            gap(GAP_SECTION)
        }

    private fun DocBuilder.orderInfo(
        order: Order,
        settings: PrinterSettings,
    ) {
        // الطلب لسه ما اتدفعش (إرسال من السلة) ملوش رقم فاتورة: السطر بيتشال بدل ما يطلع فاضي
        if (settings.kitchenShowOrderNumber && order.orderNumber.isNotBlank()) pair("رقم الطلب", order.orderNumber)
        if (settings.kitchenShowDateTime) pair("التاريخ", PrintDocuments.dateTime(order.createdAt))
        if (settings.kitchenShowOrderType) pair("نوع الطلب", kitchenTypeLabel(order.orderType))
        // رقم الطاولة أهم سطر للمطبخ، فبيظهر كبير ومن غير ما يتحكم فيه إعداد «إظهار اسم العميل»
        settings.tableNumberFor(order)?.let { center("${settings.tableLabel}: $it", DocSize.XLARGE, bold = true) }
        if (settings.kitchenShowCustomerName) pair("العميل/الطاولة", order.customerName)
        if (settings.kitchenShowDeliveryInfo) {
            if (order.customerPhone.isNotBlank()) pair("الهاتف", order.customerPhone)
            if (order.customerAddress.isNotBlank()) pair("العنوان", order.customerAddress)
        }
    }

    private fun DocBuilder.itemRows(
        item: OrderItem,
        settings: PrinterSettings,
    ) {
        val cancelMark =
            if (item.kitchenCancelledAt != null && settings.kitchenCancelledLabel.isNotBlank()) {
                "${settings.kitchenCancelledLabel} "
            } else {
                ""
            }
        row(
            DocCell("${item.quantity.formatQty()}×", QTY_WEIGHT, DocAlign.CENTER, bold = true, size = DocSize.LARGE, shrink = true),
            DocCell(cancelMark + ReceiptLayout.itemTitle(item.productName, item.variantName), NAME_WEIGHT, bold = true),
        )
        if (settings.kitchenShowAddons && item.addonNames.isNotEmpty()) {
            text("+ إضافات: ${item.addonNames.joinToString("، ")}", bold = true, inset = EXTRA_INSET)
        }
        if (settings.kitchenShowItemNotes && item.itemNote.isNotBlank()) {
            text("! ملاحظة: ${item.itemNote}", bold = true, inset = EXTRA_INSET)
        }
    }

    private fun kitchenTypeLabel(orderType: String): String =
        when (orderType) {
            OrderType.DELIVERY -> "دليفري (توصيل)"
            OrderType.TAKEAWAY -> "سفري (تيك أواي)"
            else -> "صالة (محلي)"
        }
}
