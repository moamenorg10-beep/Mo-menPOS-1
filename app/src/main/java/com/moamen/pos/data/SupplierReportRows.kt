package com.moamen.pos.data
import com.moamen.pos.data.dao.ReportDao

/*
 * خطة صفحة الاستعلامات — المرحلة 4 (المشتريات والموردون): صفوف القراءة التي تُرجعها استعلامات [ReportDao].
 * كلها قراءة فقط ولا تغيّر المخطط. المبالغ بالقرش، والكميات ×1000 (Qty).
 * رصيد المورد موقَّع: موجب = على المتجر للمورد (دين)، سالب = للمتجر عند المورد.
 */

/** مشتريات دلو زمني واحد (فواتير غير ملغاة). المدفوع موزَّع على نقدي وبنكي، والباقي آجل. */
data class PurchaseBucketRow(
    val bucketStart: Long,
    val count: Int,
    val total: Long,
    val paid: Long,
    val cashPaid: Long,
    val bankPaid: Long,
)

/** كل ما يحتاجه «تقرير المشتريات»: دلاء الفواتير + دلاء مرتجعات المشتريات (بتاريخ تنفيذها). */
data class PurchasesReportRaw(
    val purchases: List<PurchaseBucketRow>,
    val returns: List<AmountBucketRow>,
)

/** فاتورة مشتريات ملغاة مع سبب الإلغاء ومن ألغاها (بتاريخ إنشائها، كما في cancelledPurchasesValue). */
data class CancelledPurchaseRow(
    val invoiceNumber: String,
    val createdAt: Long,
    val supplierName: String,
    val totalAmount: Long,
    val paidAmount: Long,
    val cancelledAt: Long?,
    val cancelReason: String?,
    val cancelledByName: String?,
)

/** بيانات مورد واحد: الاسم والهاتف والرصيد المخزَّن الحالي في `suppliers.balance`. */
data class SupplierInfoRow(
    val supplierId: Long,
    val name: String,
    val phone: String,
    val storedBalance: Long,
)

/** صف في قائمة «المتبقي للموردين»: كل مورد غير محذوف برصيده المخزَّن. */
data class SupplierRemainingRow(
    val supplierId: Long,
    val name: String,
    val phone: String,
    val balance: Long,
)

/** بيانات «المتبقي للموردين»: الموردون + فواتير الفترة التي بقي منها غير مدفوع. */
data class SupplierRemainingRaw(
    val suppliers: List<SupplierRemainingRow>,
    val periodUnpaidInvoices: Int,
    val periodUnpaidAmount: Long,
)

/** فاتورة مشتريات غير ملغاة لمورد (تُحمَّل كل فواتيره حتى نهاية الفترة لحساب الرصيد قبل الفترة). */
data class SupplierInvoiceRow(
    val invoiceId: Long,
    val invoiceNumber: String,
    val createdAt: Long,
    val totalAmount: Long,
    val paidAmount: Long,
    val paymentType: String,
) {
    /** المتبقي (الآجل) = الإجمالي − المدفوع وقت الشراء. */
    val unpaidAmount: Long get() = totalAmount - paidAmount
}

/** مرتجع مشتريات لمورد (`purchase_return_transactions`). */
data class SupplierReturnRow(
    val returnId: Long,
    val returnNumber: String,
    val invoiceNumber: String,
    val createdAt: Long,
    val amount: Long,
    val refundMethod: String,
    val reason: String,
)

/** دفعة سداد لمورد: حركة صندوق خارجة بفئة `SUPPLIER_PAYMENT` ومرجعها رقم المورد. [reason] نص الحركة كما سُجّل. */
data class SupplierPaymentRow(
    val paymentId: Long,
    val createdAt: Long,
    val amount: Long,
    val reason: String,
)

/** مبلغ نقدي رُدّ من المورد عند إلغاء فاتورة كانت مدفوعة نقدًا (حركة `PURCHASE_CANCEL`). */
data class SupplierCancelRefundRow(
    val invoiceId: Long,
    val invoiceNumber: String,
    /** وقت الإلغاء (وإن لم يُسجَّل فتاريخ إنشاء الفاتورة). */
    val refundedAt: Long,
    val amount: Long,
)

/** بند من فواتير مورد في الفترة (للإجمالي حسب الصنف). */
data class SupplierItemRow(
    val invoiceId: Long,
    val stockItemId: Long,
    val itemName: String,
    val unit: String,
    val quantity: Long,
    val totalCost: Long,
)

/**
 * كل ما تحتاجه تقارير «مورد محدد»: فواتيره ومرتجعاته ودفعاته من أول حركة حتى نهاية الفترة،
 * وبنود فواتير الفترة فقط. [supplier] = null إن لم يوجد المورد.
 */
data class SupplierLedgerRaw(
    val supplier: SupplierInfoRow?,
    val invoices: List<SupplierInvoiceRow>,
    val returns: List<SupplierReturnRow>,
    val payments: List<SupplierPaymentRow>,
    val cancelRefunds: List<SupplierCancelRefundRow>,
    val items: List<SupplierItemRow>,
)

/** دفعة سداد لأي مورد (لتقارير «حركة السداد للموردين»). [supplierName] فارغ إن لم يوجد المورد. */
data class SupplierPaymentMovementRow(
    val paymentId: Long,
    val createdAt: Long,
    val supplierId: Long,
    val supplierName: String,
    val amount: Long,
    val reason: String,
)
