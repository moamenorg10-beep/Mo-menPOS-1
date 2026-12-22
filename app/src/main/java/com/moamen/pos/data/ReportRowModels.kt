package com.moamen.pos.data

/*
 * خطة صفحة الاستعلامات — المرحلة 2 (المتجر والمبيعات): صفوف القراءة التي تُرجعها استعلامات [ReportDao].
 * كلها قراءة فقط ولا تغيّر المخطط. التجميع الزمني يتم في SQL على دلاء من ربع ساعة ([REPORT_BUCKET_MILLIS])، ثم يُسند كل دلو
 * إلى يومه المحلي في طبقة العرض؛ بذلك لا يتأثر الحساب بالمنطقة الزمنية ولا بالتوقيت الصيفي داخل SQL.
 */

/** مبيعات دلو زمني واحد (الطلبات غير الملغاة). توزيع الدفع بنفس منطق [SalesTotals]. */
data class SalesBucketRow(
    val bucketStart: Long,
    val count: Int,
    val gross: Long,
    val tax: Long,
    val delivery: Long,
    val cash: Long,
    val card: Long,
    val qr: Long,
    val credit: Long,
)

/** مبلغ وعدد دلو زمني واحد (مرتجعات مبيعات، مشتريات، مرتجعات مشتريات، مصروفات). */
data class AmountBucketRow(
    val bucketStart: Long,
    val count: Int,
    val amount: Long,
)

/** كل ما تحتاجه تقارير «حركة المتجر» من الفترة. */
data class StoreMovementRaw(
    val sales: List<SalesBucketRow>,
    val salesReturns: List<AmountBucketRow>,
    val purchases: List<AmountBucketRow>,
    val purchaseReturns: List<AmountBucketRow>,
    val expenses: List<AmountBucketRow>,
)

/** فاتورة مبيعات فيها خصم (على الفاتورة أو على بنودها). */
data class DiscountOrderRow(
    val orderId: Long,
    val orderNumber: String,
    val createdAt: Long,
    val customerName: String,
    val orderDiscount: Long,
    val itemDiscount: Long,
    /** جزءان من [itemDiscount] حسب المصدر الآلي. */
    val promotionDiscount: Long = 0L,
    val customerDiscount: Long = 0L,
)

/** فاتورة مبيعات فيها جزء آجل. */
data class CreditOrderRow(
    val orderId: Long,
    val orderNumber: String,
    val createdAt: Long,
    val customerName: String,
    val totalAmount: Long,
    val creditAmount: Long,
)

/** فاتورة مبيعات ملغاة مع سبب الإلغاء ومن ألغاها. */
data class CancelledOrderRow(
    val orderNumber: String,
    val createdAt: Long,
    val customerName: String,
    val totalAmount: Long,
    val cancelledAt: Long?,
    val cancelReason: String?,
    val cancelledByName: String?,
)

/** بند فاتورة ذات ضريبة (لتوزيع ضريبة الفاتورة على بنودها). الترتيب: رقم الفاتورة ثم رقم البند. */
data class TaxItemRow(
    val orderId: Long,
    val orderTax: Long,
    val productId: Long,
    val productName: String,
    val quantity: Long,
    val unitPrice: Long,
    val discountAmount: Long,
    /** لقطة الضريبة المحفوظة على البند؛ [taxKind] فارغ = فاتورة قديمة بلا لقطة (تُوزَّع ضريبتها). */
    val taxKind: String = "",
    val taxNetAmount: Long = 0L,
    val itemTax: Long = 0L,
)

/** ضريبة عميل واحد في الفترة ([customerId] = null لفواتير العميل النقدي العام). */
data class CustomerTaxRow(
    val customerId: Long?,
    val customerName: String,
    val ordersCount: Int,
    val total: Long,
    val tax: Long,
)

/** بنود الفواتير ذات الضريبة + ضريبة المبيعات الكلية في الفترة (لإظهار ما لم يُوزَّع على بنود). */
data class TaxByItemRaw(
    val rows: List<TaxItemRow>,
    val salesTax: Long,
)
