package com.moamen.pos.data.dao

import androidx.room.Query
import androidx.room.Transaction
import com.moamen.pos.data.FinancialSummaryCalculator
import com.moamen.pos.data.PurchaseReturnEntry
import com.moamen.pos.data.ReportData
import com.moamen.pos.data.model.Expense
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.ReturnTransaction
import kotlinx.coroutines.flow.Flow

interface ReportPeriodQueries : TaxReturnQueries {
    @Query("SELECT * FROM orders WHERE createdAt BETWEEN :from AND :to AND deletedAt IS NULL ORDER BY createdAt DESC")
    suspend fun getOrdersInRange(
        from: Long,
        to: Long,
    ): List<Order>

    @Query("SELECT * FROM expenses WHERE date BETWEEN :from AND :to AND deletedAt IS NULL ORDER BY date DESC")
    suspend fun getExpensesInRange(
        from: Long,
        to: Long,
    ): List<Expense>

    @Query("SELECT * FROM purchase_invoices WHERE createdAt BETWEEN :from AND :to AND deletedAt IS NULL ORDER BY createdAt DESC")
    suspend fun getPurchaseInvoicesInRange(
        from: Long,
        to: Long,
    ): List<PurchaseInvoice>

    @Query("SELECT * FROM return_transactions WHERE createdAt BETWEEN :from AND :to AND deletedAt IS NULL ORDER BY createdAt DESC")
    suspend fun getReturnsInRange(
        from: Long,
        to: Long,
    ): List<ReturnTransaction>

    @Query(
        "SELECT id, returnNumber, purchaseInvoiceId, invoiceNumber, supplierName, totalAmount AS amount, " +
            "reason, createdAt AS timestamp FROM purchase_return_transactions " +
            "WHERE createdAt BETWEEN :from AND :to AND deletedAt IS NULL ORDER BY createdAt DESC",
    )
    suspend fun getPurchaseReturnEntriesInRange(
        from: Long,
        to: Long,
    ): List<PurchaseReturnEntry>

    /** لقطة قراءة واحدة متسقة لكل أرقام الفترة وقوائمها. */
    @Transaction
    suspend fun loadReport(
        from: Long,
        to: Long,
    ): ReportData =
        ReportData(
            summary =
                FinancialSummaryCalculator.build(
                    sales = getSalesTotals(from, to),
                    itemDiscounts = getItemDiscountsTotal(from, to),
                    cancelledSales = getCancelledSalesTotal(from, to),
                    expenses = getExpensesTotal(from, to),
                    activePurchases = getActivePurchasesTotal(from, to),
                    cancelledPurchases = getCancelledPurchasesTotal(from, to),
                    purchaseReturns = getPurchaseReturnsTotal(from, to),
                    returnRows = getSalesReturnRows(from, to),
                    restockedLines = getRestockedLines(from, to),
                ),
            orders = getOrdersInRange(from, to),
            expenses = getExpensesInRange(from, to),
            purchases = getPurchaseInvoicesInRange(from, to),
            returns = getReturnsInRange(from, to),
            purchaseReturns = getPurchaseReturnEntriesInRange(from, to),
        )

    /**
     * إشارة تغيّر: تُعاد كلما كُتب أي جدول يدخل في التقرير (Room يعيد الإصدار عند إبطال أي جدول في الاستعلام)،
     * فيُعاد تحميل التقرير تلقائياً دون مراقبة كل الجداول بكامل صفوفها.
     */
    @Query(
        "SELECT (SELECT COUNT(*) FROM orders) + (SELECT COUNT(*) FROM order_items) + (SELECT COUNT(*) FROM expenses) + " +
            "(SELECT COUNT(*) FROM purchase_invoices) + (SELECT COUNT(*) FROM return_transactions) + " +
            "(SELECT COUNT(*) FROM return_items) + (SELECT COUNT(*) FROM purchase_return_transactions)",
    )
    fun observeReportTick(): Flow<Long>
}
