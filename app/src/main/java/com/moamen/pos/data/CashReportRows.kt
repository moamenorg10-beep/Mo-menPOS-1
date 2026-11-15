package com.moamen.pos.data
import com.moamen.pos.data.dao.ReportDao

/*
 * خطة صفحة الاستعلامات — المرحلة 6 (الصندوق والمصروفات): صفوف القراءة التي تُرجعها استعلامات [ReportDao].
 * كلها قراءة فقط ولا تغيّر المخطط. المبالغ بالقرش.
 */

/** حركة واحدة في دفتر الصندوق النقدي (`cash_transactions`) مع من نفّذها. [type] = IN / OUT / SALE. */
data class CashMovementRow(
    val txId: Long,
    val timestamp: Long,
    val type: String,
    val category: String,
    val amount: Long,
    val reason: String,
    val userName: String?,
)

/** كل ما يحتاجه «تقرير حركة الصندوق» نقدًا: الرصيد قبل الفترة (صافي كل الحركات السابقة) + حركات الفترة. */
data class CashMovementRaw(
    val openingBalance: Long,
    val movements: List<CashMovementRow>,
)

/** أنواع حركة البطاقة المشتقة (لا يوجد دفتر حركات للبطاقة؛ تُشتق من الفواتير والدفعات والمرتجعات). */
object CardMovementKind {
    /** الجزء المدفوع بالبطاقة من فاتورة (وارد، بتاريخ إنشائها). */
    const val SALE = "SALE"

    /** إلغاء فاتورة دُفع جزء منها بالبطاقة (صادر، بتاريخ الإلغاء). */
    const val SALE_CANCEL = "SALE_CANCEL"

    /** دفعة سداد من عميل آجل بالبطاقة (وارد). */
    const val CUSTOMER_PAYMENT = "CUSTOMER_PAYMENT"

    /** مرتجع مبيعات رُدّ مبلغه الفعلي على البطاقة (صادر). */
    const val RETURN_REFUND = "RETURN_REFUND"

    /** هل النوع وارد (يزيد رصيد البطاقة)؟ وإلا صادر. */
    fun isIncoming(kind: String): Boolean = kind == SALE || kind == CUSTOMER_PAYMENT
}

/** حركة بطاقة مشتقة واحدة. [number] رقم الفاتورة أو المرتجع (فارغ لدفعات العملاء)، و[party] اسم العميل إن وُجد. */
data class CardMovementRow(
    val kind: String,
    val refId: Long,
    val number: String,
    val party: String,
    val timestamp: Long,
    val amount: Long,
)

/** كل ما يحتاجه «تقرير حركة الصندوق» بالبطاقة: صافي الحركات السابقة للفترة + حركات الفترة. */
data class CardMovementRaw(
    val openingBalance: Long,
    val movements: List<CardMovementRow>,
)

/** مصروف واحد في الفترة مع من سجّله والمورد المرتبط به (إن وُجد). */
data class ExpenseReportRow(
    val expenseId: Long,
    val date: Long,
    val title: String,
    val category: String,
    val amount: Long,
    val notes: String,
    val userName: String?,
    val supplierName: String?,
)
