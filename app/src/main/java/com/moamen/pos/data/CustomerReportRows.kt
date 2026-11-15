package com.moamen.pos.data
import com.moamen.pos.data.dao.ReportDao

/*
 * خطة صفحة الاستعلامات — المرحلة 3 (العملاء): صفوف القراءة التي تُرجعها استعلامات [ReportDao].
 * كلها قراءة فقط ولا تغيّر المخطط. المبالغ بالقرش. رصيد العميل موقَّع: موجب = عليه (دين)، سالب = له.
 */

/** بيانات عميل واحد: الاسم والهاتف والرصيد المخزَّن الحالي في `customers.creditBalance`. */
data class CustomerInfoRow(
    val customerId: Long,
    val name: String,
    val phone: String,
    val storedBalance: Long,
)

/** صف في قائمة «ذمم العملاء»: كل عميل غير محذوف مع نقاطه ورصيده المخزَّن. */
data class CustomerReceivableRow(
    val customerId: Long,
    val name: String,
    val phone: String,
    val points: Int,
    val balance: Long,
)

/** بيانات «ذمم العملاء»: العملاء + عدد الفواتير المرتبطة بعملاء مسجلين في الفترة (كما كان في إحصائيات التبويب القديم). */
data class CustomerReceivablesRaw(
    val customers: List<CustomerReceivableRow>,
    val linkedOrders: Int,
)

/** فاتورة مبيعات غير ملغاة لعميل (تُحمَّل كل فواتيره حتى نهاية الفترة لحساب الرصيد قبل الفترة). */
data class CustomerOrderRow(
    val orderId: Long,
    val orderNumber: String,
    val createdAt: Long,
    val totalAmount: Long,
    val taxAmount: Long,
    val discountAmount: Long,
    val deliveryFee: Long,
    val cashPaid: Long,
    val cardPaid: Long,
    val qrPaid: Long,
    val creditAmount: Long,
    val paymentMethod: String,
) {
    /** المدفوع وقت البيع = الإجمالي − الآجل. */
    val paidAtSale: Long get() = totalAmount - creditAmount
}

/**
 * مرتجع على فاتورة عميل، مع بيانات الفاتورة اللازمة لحساب الدين الملغي ([ReturnSettlement]).
 * [orderVoided] = الفاتورة ملغاة أو محذوفة منطقيًا (لا يُعكس منها آجل، كما في ReconciliationDao).
 */
data class CustomerReturnRow(
    val returnId: Long,
    val returnNumber: String,
    val orderId: Long,
    val orderNumber: String,
    val createdAt: Long,
    val refundAmount: Long,
    val settledAmount: Long,
    val refundMethod: String,
    val reason: String,
    val orderCredit: Long,
    val orderTotal: Long,
    val orderVoided: Boolean,
)

/** دفعة سداد من عميل (`customer_payments`). */
data class CustomerPaymentRow(
    val paymentId: Long,
    val createdAt: Long,
    val amount: Long,
    val method: String,
    val note: String,
)

/** بند من فاتورة عميل في الفترة (للكشف التفصيلي وتقرير الإجمالي حسب الصنف). */
data class CustomerItemRow(
    val orderId: Long,
    val productId: Long,
    val productName: String,
    val quantity: Long,
    val unitPrice: Long,
    val discountAmount: Long,
)

/**
 * كل ما تحتاجه تقارير «عميل محدد»: فواتيره ومرتجعاته ودفعاته من أول حركة حتى نهاية الفترة،
 * وبنود فواتير الفترة فقط. [customer] = null إن لم يوجد العميل.
 */
data class CustomerLedgerRaw(
    val customer: CustomerInfoRow?,
    val orders: List<CustomerOrderRow>,
    val returns: List<CustomerReturnRow>,
    val payments: List<CustomerPaymentRow>,
    val items: List<CustomerItemRow>,
)

/** دفعة سداد لأي عميل (لتقارير «حركة السداد للعملاء»). */
data class CustomerPaymentMovementRow(
    val paymentId: Long,
    val createdAt: Long,
    val customerId: Long,
    val customerName: String,
    val amount: Long,
    val method: String,
    val note: String,
)
