package com.moamen.pos.data
import com.moamen.pos.data.dao.ReconciliationDao

/*
 * خطة صفحة الاستعلامات — المرحلة 4: محرك كشف حساب المورد.
 * دوال خالصة (بلا قاعدة بيانات) تحوّل [SupplierLedgerRaw] إلى كشف بأرصدة جارية، فتُختبر مباشرة،
 * وتستعملها تقارير المورد كلها (الكشف، الرصيد الافتتاحي، حركة التسديد).
 *
 * المعادلة هي نفسها في [ReconciliationDao.reconcileSupplierBalances]:
 *   الرصيد = المتبقي غير المدفوع من فواتير المشتريات غير الملغاة (الإجمالي − المدفوع وقت الشراء)
 *          − دفعات سداد المورد (حركات الصندوق `SUPPLIER_PAYMENT`)
 *          − مرتجعات المشتريات المخصومة من حساب المورد (طريقة الرد غير النقدية).
 * ولهذا يطابق الرصيد الأخير في الكشف `suppliers.balance` ما لم يُعدَّل الرصيد يدويًا.
 *
 * رصيد المورد موقَّع: موجب = على المتجر للمورد (دين)، سالب = للمتجر عنده.
 * لا رصيد افتتاحي مخزَّن، فـ«الرصيد قبل الفترة» هو مجموع أثر الحركات السابقة للفترة.
 */

/**
 * سطر في كشف حساب المورد. [increase] يزيد الرصيد (مشتريات آجلة، أي دائن للمورد) و[decrease] ينقصه (سداد أو مرتجع، أي مدين).
 * الأسطر التي [affectsBalance] فيها خطأ إعلامية فقط (فاتورة مدفوعة بالكامل، مرتجع رُدّ نقدًا): زيادتها ونقصانها متساويان
 * ولا تدخل في الإجماليات ولا تغيّر الرصيد.
 */
data class SupplierStatementEntry(
    val type: StatementEntryType,
    val timestamp: Long,
    /** رقم الفاتورة أو المرتجع؛ فارغ لدفعات السداد. */
    val refNumber: String,
    /** رقم سجل الفاتورة لربط بنودها في الكشف التفصيلي (للفواتير فقط). */
    val invoiceId: Long?,
    /** شرح مختصر: طريقة الدفع / سبب المرتجع / ملاحظة السداد. */
    val note: String,
    val increase: Long,
    val decrease: Long,
    val affectsBalance: Boolean,
    /** الرصيد بعد هذا السطر. */
    val balanceAfter: Long,
)

/** مكونات الرصيد المتوقَّع من كل الحركات حتى نهاية الفترة. */
data class SupplierStatementComponents(
    val unpaidPurchases: Long,
    val payments: Long,
    val accountReturns: Long,
) {
    val expected: Long get() = unpaidPurchases - payments - accountReturns
}

data class SupplierStatement(
    /** الرصيد قبل بداية الفترة (من الحركات). */
    val openingBalance: Long,
    /** أسطر الفترة فقط، من الأقدم. */
    val entries: List<SupplierStatementEntry>,
    /** الرصيد في نهاية الفترة. */
    val closingBalance: Long,
    /** مكونات الرصيد من أول حركة حتى نهاية الفترة. */
    val components: SupplierStatementComponents,
) {
    val periodIncrease: Long get() = entries.filter { it.affectsBalance }.sumOf { it.increase }
    val periodDecrease: Long get() = entries.filter { it.affectsBalance }.sumOf { it.decrease }
}

object SupplierStatementEngine {
    /** اسم طريقة الرد النقدي كما تكتبها الشاشة (`CASH`) أو الكتابة العربية القديمة. */
    private const val CASH_REFUND_AR = "نقدي"
    private const val CASH_REFUND = "CASH"

    /**
     * هل يُخصم المرتجع من حساب المورد؟ نفس شرط ReconciliationDao بالحرف:
     * أي طريقة رد غير «نقدي»/CASH (بتجاهل حالة الأحرف اللاتينية) تُخصم من حسابه.
     */
    fun isAccountRefund(refundMethod: String): Boolean =
        !(
            refundMethod.equals(CASH_REFUND, ignoreCase = true) ||
                refundMethod == CASH_REFUND_AR
        )

    /** نص السداد المسجَّل في حركة الصندوق: «سداد مستحقات للمورد: الاسم (ملاحظة)». */
    private const val PAYMENT_PREFIX = "سداد مستحقات للمورد:"

    /**
     * ملاحظة دفعة السداد من نص حركة الصندوق: ما بين القوسين الأخيرين بعد اسم المورد، وفارغة إن لم توجد ملاحظة.
     * تعمل بلا اسم المورد أيضًا (يُحذف أول نص بين قوسين في آخر السطر).
     */
    fun paymentNote(
        reason: String,
        supplierName: String = "",
    ): String {
        var rest = reason.trim()
        if (rest.startsWith(PAYMENT_PREFIX)) rest = rest.removePrefix(PAYMENT_PREFIX).trim()
        val name = supplierName.trim()
        if (name.isNotEmpty() && rest.startsWith(name)) rest = rest.removePrefix(name).trim()
        if (rest.startsWith("(") && rest.endsWith(")")) return rest.substring(1, rest.length - 1).trim()
        if (name.isEmpty() && rest.endsWith(")")) {
            val open = rest.lastIndexOf(" (")
            if (open >= 0) return rest.substring(open + 2, rest.length - 1).trim()
        }
        return ""
    }

    private class Event(
        val type: StatementEntryType,
        val time: Long,
        val seq: Long,
        val ref: String,
        val invoiceId: Long?,
        val note: String,
        val increase: Long,
        val decrease: Long,
        val affects: Boolean,
    )

    /**
     * يبني كشف الحساب من [raw] لفترة تبدأ عند [from]. كل ما في [raw] يُفترض أنه حتى نهاية الفترة
     * (الاستعلام يقيّد التاريخ `<= to`)، فالرصيد الأخير = رصيد نهاية الفترة.
     */
    fun build(
        raw: SupplierLedgerRaw,
        from: Long,
    ): SupplierStatement {
        val events = ArrayList<Event>()
        var unpaidPurchases = 0L
        var accountReturns = 0L
        var payments = 0L

        raw.invoices.forEach { inv ->
            val unpaid = inv.unpaidAmount
            if (unpaid > 0L) {
                unpaidPurchases += unpaid
                events +=
                    Event(
                        StatementEntryType.INVOICE,
                        inv.createdAt,
                        inv.invoiceId,
                        inv.invoiceNumber,
                        inv.invoiceId,
                        inv.paymentType,
                        increase = unpaid,
                        decrease = 0L,
                        affects = true,
                    )
            } else {
                // فاتورة مدفوعة بالكامل وقت الشراء: لا أثر على الحساب (تظهر عند طلب «إظهار الفواتير النقدية»)
                events +=
                    Event(
                        StatementEntryType.INVOICE,
                        inv.createdAt,
                        inv.invoiceId,
                        inv.invoiceNumber,
                        inv.invoiceId,
                        inv.paymentType,
                        increase = inv.totalAmount,
                        decrease = inv.totalAmount,
                        affects = false,
                    )
            }
        }

        raw.returns.forEach { r ->
            if (isAccountRefund(r.refundMethod)) {
                accountReturns += r.amount
                events +=
                    Event(
                        StatementEntryType.RETURN,
                        r.createdAt,
                        r.returnId,
                        r.returnNumber,
                        null,
                        r.reason,
                        increase = 0L,
                        decrease = r.amount,
                        affects = true,
                    )
            } else {
                // مرتجع رُدّ نقدًا للصندوق: لا أثر على حساب المورد
                events +=
                    Event(
                        StatementEntryType.RETURN,
                        r.createdAt,
                        r.returnId,
                        r.returnNumber,
                        null,
                        r.reason,
                        increase = r.amount,
                        decrease = r.amount,
                        affects = false,
                    )
            }
        }

        raw.payments.forEach { p ->
            payments += p.amount
            events +=
                Event(
                    StatementEntryType.PAYMENT,
                    p.createdAt,
                    p.paymentId,
                    "",
                    null,
                    paymentNote(p.reason, raw.supplier?.name.orEmpty()),
                    increase = 0L,
                    decrease = p.amount,
                    affects = true,
                )
        }

        // ترتيب ثابت: الوقت ثم الفاتورة قبل المرتجع قبل السداد ثم رقم السجل
        val sorted = events.sortedWith(compareBy<Event>({ it.time }, { it.type.ordinal }, { it.seq }))

        var balance = 0L
        sorted.filter { it.time < from && it.affects }.forEach { balance += it.increase - it.decrease }
        val opening = balance

        val entries = ArrayList<SupplierStatementEntry>()
        sorted.filter { it.time >= from }.forEach { e ->
            if (e.affects) balance += e.increase - e.decrease
            entries +=
                SupplierStatementEntry(
                    type = e.type,
                    timestamp = e.time,
                    refNumber = e.ref,
                    invoiceId = e.invoiceId,
                    note = e.note,
                    increase = e.increase,
                    decrease = e.decrease,
                    affectsBalance = e.affects,
                    balanceAfter = balance,
                )
        }

        return SupplierStatement(
            openingBalance = opening,
            entries = entries,
            closingBalance = balance,
            components = SupplierStatementComponents(unpaidPurchases, payments, accountReturns),
        )
    }
}
