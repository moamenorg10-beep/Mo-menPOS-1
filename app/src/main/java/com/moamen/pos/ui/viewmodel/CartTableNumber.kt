package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.model.OrderType
import com.moamen.pos.data.model.TableNumberOutcome
import com.moamen.pos.data.model.TableNumberProblem
import com.moamen.pos.data.model.TableNumbers
import com.moamen.pos.domain.feature.FeatureId

/**
 * رقم الطاولة على السلة (خطة الطاولات، المرحلة 4). بيتحقق من الزر والصيغة وإن مفيش طلب مفتوح (فاتورة معلقة)
 * على نفس الرقم، وبعدين بيكتبه على [CartState.tableNumber]. الفحص هنا لحظي للواجهة؛ الحارس النهائي
 * وقت التعليق في `HeldInvoiceDao.insertHeldInvoiceWithItemsIfTableFree`.
 * رقم فاضي = مسح الطاولة.
 */
internal fun CartOperations.setTableNumber(raw: String?): TableNumberOutcome {
    if (!features.isOn(FeatureId.TABLE_NUMBERS)) return TableNumberOutcome.DISABLED
    if (_editingOrderId.value != null) return TableNumberOutcome.EDITING
    if (raw.isNullOrBlank()) {
        state.tableNumber.value = null
        return TableNumberOutcome.CLEARED
    }
    when (TableNumbers.problemOf(raw)) {
        TableNumberProblem.TOO_LONG -> return TableNumberOutcome.TOO_LONG
        TableNumberProblem.INVALID_CHARS -> return TableNumberOutcome.INVALID_CHARS
        TableNumberProblem.EMPTY -> return TableNumberOutcome.CLEARED
        null -> Unit
    }
    val canonical = TableNumbers.canonical(raw)
    if (TableNumbers.isTaken(canonical, heldInvoices().map { it.heldInvoice.tableNumber })) return TableNumberOutcome.OCCUPIED
    state.tableNumber.value = canonical
    return TableNumberOutcome.OK
}

/** رقم الطاولة اللي بيتحفظ مع الطلب: للصالة بس (السفري والدليفري بيعرضوا الاسم أو رقم الفاتورة). */
internal fun CartOperations.tableNumberToPersist(): String? = state.tableNumber.value?.takeIf { _orderType.value == OrderType.DINE_IN }
