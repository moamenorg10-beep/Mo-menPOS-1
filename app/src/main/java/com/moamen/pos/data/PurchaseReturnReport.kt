package com.moamen.pos.data

import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchasePaymentStatus

/**
 * مساعدات فواتير التوريد المتعلقة بالمرتجعات. مرتجعات المشتريات لها جدول حقيقي (`purchase_return_transactions`)
 * وهو مصدر التقارير الوحيد؛ وسم الملاحظات "[مرتجع بقيمة ...]" يبقى فقط علامةً على الفاتورة لعرض حالتها ([hasReturns]).
 */
object PurchaseReturnReport {
    const val NOTE_MARKER = "[مرتجع بقيمة "

    /** هل نُفِّذ أي مرتجع على هذه الفاتورة؟ */
    fun hasReturns(invoice: PurchaseInvoice): Boolean = invoice.notes.contains(NOTE_MARKER)

    fun isCancelled(invoice: PurchaseInvoice): Boolean = invoice.paymentStatus == PurchasePaymentStatus.CANCELLED
}
