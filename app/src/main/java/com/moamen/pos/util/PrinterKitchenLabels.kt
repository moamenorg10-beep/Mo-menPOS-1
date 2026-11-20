package com.moamen.pos.util

import android.content.Context
import com.moamen.pos.R

/**
 * يملّى عناوين بون التحضير للدفعات والإلغاء من `strings.xml` وقت الطباعة (كود التوليد ما بيحملش نصوص،
 * زي `tableLabel`). غير مخزّنة مع إعدادات الطابعة.
 */
internal fun PrinterSettings.withKitchenLabels(context: Context): PrinterSettings =
    copy(
        kitchenAdditionLabel = context.getString(R.string.kitchen_ticket_addition),
        kitchenCancelledLabel = context.getString(R.string.kitchen_ticket_cancelled_item),
        kitchenCancelHeader = context.getString(R.string.kitchen_ticket_cancel_header),
    )
