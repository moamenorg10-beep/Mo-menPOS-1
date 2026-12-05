package com.moamen.pos.data

import com.moamen.pos.data.dao.ReportDao
import com.moamen.pos.data.model.Expense
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.util.Money

/*
 * المرحلة 7-أ: تقارير الفترة تُحسب بتجميعات SQL (SUM/COUNT) على فهارس التاريخ، لا بتحميل كل الجداول في الذاكرة.
 * الاستعلامات في [ReportDao] تُرجع صفاً مجمّعاً صغيراً، و[FinancialSummaryCalculator] يركّبها في
 * [FinancialSummary]. الحسابات التي تحتاج تقريباً لكل مرتجع على حدة (استبعاد الضريبة من المرتجع، تكلفة ما أُعيد للمخزون)
 * تأتي كصفوف المرتجعات في الفترة فقط (عدد صغير) وتُجمَّع بنفس دوال المال المعتمدة.
 */

/** إجماليات مبيعات الفترة (الطلبات غير الملغاة). توزيع الدفع بنفس منطق [OrderPaymentSplit.of]. */
data class SalesTotals(
    val ordersCount: Int,
    val grossSales: Long,
    val tax: Long,
    val orderDiscounts: Long,
    val deliveryFees: Long,
    val foodCost: Long,
    val cashSales: Long,
    val cardSales: Long,
    val qrSales: Long,
    val creditSales: Long,
    val dineInCount: Int,
    val takeawayCount: Int,
    val deliveryCount: Int,
)

/** عدد وقيمة مجموعة سجلات. */
data class CountTotal(
    val count: Int,
    val total: Long,
)

/** مرتجع مبيعات داخل الفترة مع أرقام طلبه الأصلي (null إن لم يوجد الطلب). */
data class SalesReturnRow(
    val refund: Long,
    val orderTotal: Long?,
    val orderDeliveryFee: Long?,
    val orderTax: Long?,
    /** ضريبة المرتجع من لقطات بنوده؛ null إن كان فيه بند قديم بلا لقطة (فتُحسب نسبياً من الفاتورة). */
    val refundTax: Long? = null,
) {
    /** أساس المرتجع بدون ضريبة: من لقطة الضريبة المحفوظة إن وُجدت، وإلا بالتوزيع النسبي القديم على الفاتورة. */
    val baseExcludingTax: Long
        get() {
            val total = orderTotal
            return when {
                refundTax != null -> (refund - refundTax).coerceAtLeast(0L)
                total == null -> refund
                else -> RefundCalculator.calculateRefundAmountExcludingTax(total, orderDeliveryFee ?: 0L, orderTax ?: 0L, refund)
            }
        }
}

/** سطر مرتجع أُعيد للمخزون: الكمية (×1000) وتكلفة وحدة الصنف وقت البيع (بالقرش). */
data class RestockedLine(
    val quantity: Long,
    val unitCost: Long,
)

data class FinancialSummary(
    val ordersCount: Int = 0,
    val grossSales: Long = 0L,
    val tax: Long = 0L,
    val discounts: Long = 0L,
    val deliveryFees: Long = 0L,
    val foodCost: Long = 0L,
    val cashSales: Long = 0L,
    val cardSales: Long = 0L,
    val qrSales: Long = 0L,
    val creditSales: Long = 0L,
    val dineInCount: Int = 0,
    val takeawayCount: Int = 0,
    val deliveryCount: Int = 0,
    val expensesTotal: Long = 0L,
    val purchasesTotal: Long = 0L,
    val purchasesCount: Int = 0,
    val cancelledPurchasesValue: Long = 0L,
    val cancelledPurchasesCount: Int = 0,
    val purchaseReturnsTotal: Long = 0L,
    val purchaseReturnsCount: Int = 0,
    val cancelledSalesValue: Long = 0L,
    val cancelledSalesCount: Int = 0,
    val salesReturnsCount: Int = 0,
    val totalRefunds: Long = 0L,
    val refundedRevenueWithoutTax: Long = 0L,
    val restockedCost: Long = 0L,
) {
    val revenueWithoutTax: Long get() = grossSales - tax
    val grossProfit: Long get() = revenueWithoutTax - foodCost
    val grossMargin: Double
        get() = if (revenueWithoutTax > 0L) grossProfit.toDouble() / revenueWithoutTax.toDouble() * 100.0 else 0.0
    val netProfit: Long get() = grossProfit - expensesTotal - refundedRevenueWithoutTax + restockedCost
}

/** مرتجع مشتريات معروض في التقرير (من جدول purchase_return_transactions). */
data class PurchaseReturnEntry(
    val id: Long,
    val returnNumber: String,
    val purchaseInvoiceId: Long,
    val invoiceNumber: String,
    val supplierName: String,
    val amount: Long,
    val reason: String,
    val timestamp: Long,
)

/** كل ما تحتاجه شاشة التقارير لفترة واحدة، من لقطة قراءة واحدة متسقة. */
data class ReportData(
    val summary: FinancialSummary = FinancialSummary(),
    val orders: List<Order> = emptyList(),
    val expenses: List<Expense> = emptyList(),
    val purchases: List<PurchaseInvoice> = emptyList(),
    val returns: List<ReturnTransaction> = emptyList(),
    val purchaseReturns: List<PurchaseReturnEntry> = emptyList(),
)

object FinancialSummaryCalculator {
    @Suppress("LongParameterList") // يحافظ على وضوح مدخلات تجميع التقرير دون كائن وسيط موازٍ لنموذج النتائج
    fun build(
        sales: SalesTotals,
        itemDiscounts: Long,
        cancelledSales: CountTotal,
        expenses: CountTotal,
        activePurchases: CountTotal,
        cancelledPurchases: CountTotal,
        purchaseReturns: CountTotal,
        returnRows: List<SalesReturnRow>,
        restockedLines: List<RestockedLine>,
    ): FinancialSummary =
        FinancialSummary(
            ordersCount = sales.ordersCount,
            grossSales = sales.grossSales,
            tax = sales.tax,
            discounts = sales.orderDiscounts + itemDiscounts,
            deliveryFees = sales.deliveryFees,
            foodCost = sales.foodCost,
            cashSales = sales.cashSales,
            cardSales = sales.cardSales,
            qrSales = sales.qrSales,
            creditSales = sales.creditSales,
            dineInCount = sales.dineInCount,
            takeawayCount = sales.takeawayCount,
            deliveryCount = sales.deliveryCount,
            expensesTotal = expenses.total,
            purchasesTotal = activePurchases.total,
            purchasesCount = activePurchases.count,
            cancelledPurchasesValue = cancelledPurchases.total,
            cancelledPurchasesCount = cancelledPurchases.count,
            purchaseReturnsTotal = purchaseReturns.total,
            purchaseReturnsCount = purchaseReturns.count,
            cancelledSalesValue = cancelledSales.total,
            cancelledSalesCount = cancelledSales.count,
            salesReturnsCount = returnRows.size,
            totalRefunds = returnRows.sumOf { it.refund },
            refundedRevenueWithoutTax = returnRows.sumOf { it.baseExcludingTax },
            restockedCost = restockedLines.sumOf { Money.costForQty(it.quantity, it.unitCost) },
        )
}

// ---- مطابقة الأرصدة (المرحلة 7-ج) ----
data class CustomerBalanceRow(
    val customerId: Long,
    val name: String,
    val storedBalance: Long,
) {
    val stored: Long get() = storedBalance
}

data class CustomerAmount(
    val customerId: Long,
    val amount: Long,
)

data class CreditReturnRow(
    val customerId: Long,
    val creditAmount: Long,
    val totalAmount: Long,
    val refunded: Long,
)

/** نتيجة مطابقة رصيد عميل: [difference] = المخزَّن − المتوقَّع من الحركات (صفر = سليم). */
data class CustomerBalanceCheck(
    val customerId: Long,
    val name: String,
    val stored: Long,
    val expected: Long,
) {
    val difference: Long get() = stored - expected
    val isConsistent: Boolean get() = difference == 0L
}

// ---- مطابقة أرصدة الموردين (المرحلة 0) ----
data class SupplierBalanceRow(
    val supplierId: Long,
    val name: String,
    val storedBalance: Long,
) {
    val stored: Long get() = storedBalance
}

data class SupplierAmount(
    val supplierId: Long,
    val amount: Long,
)

/** نتيجة مطابقة رصيد مورد: [difference] = المخزَّن − المتوقَّع من الحركات (صفر = سليم). */
data class SupplierBalanceCheck(
    val supplierId: Long,
    val name: String,
    val stored: Long,
    val expected: Long,
) {
    val difference: Long get() = stored - expected
    val isConsistent: Boolean get() = difference == 0L
}
