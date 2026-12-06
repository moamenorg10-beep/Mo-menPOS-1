package com.moamen.pos.ui.screens

import android.content.Context
import android.widget.Toast
import com.moamen.pos.domain.permission.ActionPermission
import com.moamen.pos.ui.viewmodel.ReturnsViewModel

/** إلغاء فاتورة بعد فحص صلاحية «إلغاء فاتورة»: من ينقصه يطلب موافقة مدير لهذه الفاتورة بالذات، ثم تظهر النتيجة. */
internal fun OverrideGate.cancelOrder(
    returns: ReturnsViewModel,
    orderId: Long,
    reason: String,
    context: Context,
) = run(setOf(ActionPermission.INVOICE_CANCEL), orderId) {
    returns.cancelOrder(orderId, reason) { _, msg -> Toast.makeText(context, msg, Toast.LENGTH_LONG).show() }
}
