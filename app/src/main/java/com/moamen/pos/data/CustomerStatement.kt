package com.moamen.pos.data
import com.moamen.pos.data.dao.ReconciliationDao

/*
 * خطة صفحة الاستعلامات — المرحلة 3: محرك كشف حساب العميل.
 * دوال خالصة (بلا قاعدة بيانات) تحوّل [CustomerLedgerRaw] إلى كشف بأرصدة جارية، فتُختبر مباشرة،
 * وتستعملها تقارير العميل كلها (الكشف، المطابقة، الرصيد الافتتاحي، حركة التسديد).
 *
 * المعادلة هي نفسها في [ReconciliationDao.reconcileCustomerBalances]:
 *   الرصيد = آجل الفواتير غير الملغاة
 *          − الدين الملغي بالمرتجعات (حصة تناسبية من الآجل، بفرق تراكمي لكل فاتورة عبر [ReturnSettlement.creditReversal])
 *          − دفعات السداد
 *          − الاسترداد الفعلي للمرتجعات المردودة على حساب العميل (settledAmount).
 * ولهذا يطابق الرصيد الأخير في الكشف `customers.creditBalance` ما لم يُعدَّل الرصيد يدويًا.
 *
 * لا رصيد افتتاحي مخزَّن في قاعدة البيانات، فـ«الرصيد قبل الفترة» هو مجموع أثر الحركات السابقة للفترة.
 */

enum class StatementEntryType { INVOICE, RETURN, PAYMENT }

/**
 * سطر في كشف الحساب. [debit] يزيد الرصيد (عليه) و[credit] ينقصه (له).
 * الأسطر التي [affectsBalance] فيها خطأ إعلامية فقط (فاتورة نقدية، مرتجع لا يمس الحساب): مدينها ودائنها
 * متساويان ولا تدخل في الإجماليات ولا تغيّر الرصيد.
 */
data class StatementEntry(
    val type: StatementEntryType,
    val timestamp: Long,
    /** رقم الفاتورة أو المرتجع؛ فارغ لدفعات السداد. */
    val refNumber: String,
    /** رقم الفاتورة المرتبطة (للفاتورة والمرتجع) لربط بنودها في الكشف التفصيلي. */
    val orderId: Long?,
    /** شرح مختصر: طريقة الدفع / سبب المرتجع / ملاحظة السداد. */
    val note: String,
    val debit: Long,
    val credit: Long,
    val affectsBalance: Boolean,
    /** الرصيد بعد هذا السطر. */
    val balanceAfter: Long,
)

/** مكونات الرصيد المتوقَّع من كل الحركات حتى نهاية الفترة. */
data class StatementComponents(
    val creditSales: Long,
    val reversedCredit: Long,
    val payments: Long,
    val creditRefunds: Long,
) {
    val expected: Long get() = creditSales - reversedCredit - payments - creditRefunds
}

data class CustomerStatement(
    /** الرصيد قبل بداية الفترة (من الحركات). */
    val openingBalance: Long,
    /** أسطر الفترة فقط، من الأقدم. */
    val entries: List<StatementEntry>,
    /** الرصيد في نهاية الفترة. */
    val closingBalance: Long,
    /** مكونات الرصيد من أول حركة حتى نهاية الفترة. */
    val components: StatementComponents,
) {
    val periodDebit: Long get() = entries.filter { it.affectsBalance }.sumOf { it.debit }
    val periodCredit: Long get() = entries.filter { it.affectsBalance }.sumOf { it.credit }
}

object CustomerStatementEngine {
    private class Event(
        val type: StatementEntryType,
        val time: Long,
        val seq: Long,
        val ref: String,
        val orderId: Long?,
        val note: String,
        val debit: Long,
        val credit: Long,
        val affects: Boolean,
    )

    /**
     * يبني كشف الحساب من [raw] لفترة تبدأ عند [from]. كل ما في [raw] يُفترض أنه حتى نهاية الفترة
     * (الاستعلام يقيّد `createdAt <= to`)، فالرصيد الأخير = رصيد نهاية الفترة.
     */
    fun build(
        raw: CustomerLedgerRaw,
        from: Long,
    ): CustomerStatement {
        val events = ArrayList<Event>()
        var creditSales = 0L
        var reversed = 0L
        var payments = 0L
        var creditRefunds = 0L

        raw.orders.forEach { o ->
            if (o.creditAmount > 0L) {
                creditSales += o.creditAmount
                events +=
                    Event(
                        StatementEntryType.INVOICE,
                        o.createdAt,
                        o.orderId,
                        o.orderNumber,
                        o.orderId,
                        o.paymentMethod,
                        debit = o.creditAmount,
                        credit = 0L,
                        affects = true,
                    )
            } else {
                // فاتورة مدفوعة بالكامل وقت البيع: لا أثر على الحساب (تظهر عند طلب «إظهار الفواتير النقدية»)
                events +=
                    Event(
                        StatementEntryType.INVOICE,
                        o.createdAt,
                        o.orderId,
                        o.orderNumber,
                        o.orderId,
                        o.paymentMethod,
                        debit = o.totalAmount,
                        credit = o.totalAmount,
                        affects = false,
                    )
            }
        }

        // المرتجعات: الدين الملغي بفرق تراكمي لكل فاتورة بترتيب التنفيذ، فمجموعه = الحصة التناسبية الكاملة بلا فرق تقريب
        val refundedBefore = HashMap<Long, Long>()
        raw.returns.sortedWith(compareBy<CustomerReturnRow>({ it.createdAt }, { it.returnId })).forEach { r ->
            val before = refundedBefore[r.orderId] ?: 0L
            refundedBefore[r.orderId] = before + r.refundAmount
            val reversal =
                if (r.orderVoided) {
                    0L
                } else {
                    ReturnSettlement.creditReversal(r.orderCredit, r.orderTotal, before, r.refundAmount)
                }
            val toAccount = if (ReturnSettlement.isCustomerCreditRefund(r.refundMethod)) r.settledAmount else 0L
            reversed += reversal
            creditRefunds += toAccount
            val effect = reversal + toAccount
            events +=
                if (effect > 0L) {
                    Event(
                        StatementEntryType.RETURN,
                        r.createdAt,
                        r.returnId,
                        r.returnNumber,
                        r.orderId,
                        r.reason,
                        debit = 0L,
                        credit = effect,
                        affects = true,
                    )
                } else {
                    // مرتجع مردود نقدًا من فاتورة مدفوعة: لا أثر على الحساب
                    Event(
                        StatementEntryType.RETURN,
                        r.createdAt,
                        r.returnId,
                        r.returnNumber,
                        r.orderId,
                        r.reason,
                        debit = r.refundAmount,
                        credit = r.refundAmount,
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
                    p.method + (if (p.note.isNotBlank()) " — " + p.note.trim() else ""),
                    debit = 0L,
                    credit = p.amount,
                    affects = true,
                )
        }

        // ترتيب ثابت: الوقت ثم الفاتورة قبل المرتجع قبل السداد ثم رقم السجل
        val sorted =
            events.sortedWith(
                compareBy<Event>({ it.time }, { it.type.ordinal }, { it.seq }),
            )

        var balance = 0L
        sorted.filter { it.time < from && it.affects }.forEach { balance += it.debit - it.credit }
        val opening = balance

        val entries = ArrayList<StatementEntry>()
        sorted.filter { it.time >= from }.forEach { e ->
            if (e.affects) balance += e.debit - e.credit
            entries +=
                StatementEntry(
                    type = e.type,
                    timestamp = e.time,
                    refNumber = e.ref,
                    orderId = e.orderId,
                    note = e.note,
                    debit = e.debit,
                    credit = e.credit,
                    affectsBalance = e.affects,
                    balanceAfter = balance,
                )
        }

        return CustomerStatement(
            openingBalance = opening,
            entries = entries,
            closingBalance = balance,
            components = StatementComponents(creditSales, reversed, payments, creditRefunds),
        )
    }
}
