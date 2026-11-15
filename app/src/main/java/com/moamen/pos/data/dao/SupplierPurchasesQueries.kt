package com.moamen.pos.data.dao

import androidx.room.Query
import androidx.room.Transaction
import com.moamen.pos.data.CancelledPurchaseRow
import com.moamen.pos.data.CountTotal
import com.moamen.pos.data.PurchaseBucketRow
import com.moamen.pos.data.PurchasesReportRaw
import com.moamen.pos.data.SupplierRemainingRaw
import com.moamen.pos.data.SupplierRemainingRow

interface SupplierPurchasesQueries : StoreSalesReportQueries {
    // ---- المرحلة 4 (المشتريات والموردون): استعلامات قراءة فقط، بلا تغيير في المخطط (انظر SupplierReportRows.kt) ----

    /** فواتير المشتريات غير الملغاة بدلاء من 15 دقيقة، مع المدفوع نقدًا وبنكيًا (الباقي آجل). */
    @Query(
        "SELECT (createdAt / 900000) * 900000 AS bucketStart, COUNT(*) AS count, " +
            "COALESCE(SUM(totalAmount), 0) AS total, COALESCE(SUM(paidAmount), 0) AS paid, " +
            "COALESCE(SUM(CASE WHEN paymentType COLLATE NOCASE IN " +
            REPORT_CASH_METHODS +
            " THEN paidAmount ELSE 0 END), 0) AS cashPaid, " +
            "COALESCE(SUM(CASE WHEN paymentType COLLATE NOCASE IN " +
            REPORT_BANK_METHODS +
            " THEN paidAmount ELSE 0 END), 0) AS bankPaid " +
            "FROM purchase_invoices " +
            "WHERE createdAt BETWEEN :from AND :to AND paymentStatus != 'CANCELLED' AND deletedAt IS NULL " +
            "GROUP BY createdAt / 900000 ORDER BY bucketStart",
    )
    suspend fun getPurchaseReportBuckets(
        from: Long,
        to: Long,
    ): List<PurchaseBucketRow>

    /** لقطة قراءة واحدة متسقة لتقرير «المشتريات». */
    @Transaction
    suspend fun loadPurchasesReport(
        from: Long,
        to: Long,
    ): PurchasesReportRaw =
        PurchasesReportRaw(
            purchases = getPurchaseReportBuckets(from, to),
            returns = getPurchaseReturnBuckets(from, to),
        )

    /** فواتير المشتريات الملغاة بتاريخ إنشائها (كما في cancelledPurchasesValue) مع السبب ومن ألغاها. */
    @Query(
        "SELECT p.invoiceNumber AS invoiceNumber, p.createdAt AS createdAt, p.supplierName AS supplierName, " +
            "p.totalAmount AS totalAmount, p.paidAmount AS paidAmount, p.cancelledAt AS cancelledAt, " +
            "p.cancelReason AS cancelReason, u.displayName AS cancelledByName " +
            "FROM purchase_invoices p LEFT JOIN users u ON u.id = p.cancelledBy " +
            "WHERE p.createdAt BETWEEN :from AND :to AND p.paymentStatus = 'CANCELLED' AND p.deletedAt IS NULL " +
            "ORDER BY p.createdAt DESC",
    )
    suspend fun getCancelledPurchases(
        from: Long,
        to: Long,
    ): List<CancelledPurchaseRow>

    /** كل الموردين غير المحذوفين (الموقوف يُحذف منطقيًا فيُستثنى أيضًا) برصيدهم المخزَّن. */
    @Query("SELECT id AS supplierId, name, phone, balance FROM suppliers WHERE deletedAt IS NULL ORDER BY name")
    suspend fun getSupplierRemainingRows(): List<SupplierRemainingRow>

    /** فواتير الفترة غير الملغاة التي بقي منها غير مدفوع (عددها ومجموع المتبقي). */
    @Query(
        "SELECT COUNT(*) AS count, COALESCE(SUM(totalAmount - paidAmount), 0) AS total FROM purchase_invoices " +
            "WHERE createdAt BETWEEN :from AND :to AND paymentStatus != 'CANCELLED' AND deletedAt IS NULL " +
            "AND totalAmount > paidAmount",
    )
    suspend fun getPeriodUnpaidPurchases(
        from: Long,
        to: Long,
    ): CountTotal

    /** لقطة قراءة واحدة متسقة لتقرير «المتبقي للموردين». */
    @Transaction
    suspend fun loadSupplierRemaining(
        from: Long,
        to: Long,
    ): SupplierRemainingRaw {
        val unpaid = getPeriodUnpaidPurchases(from, to)
        return SupplierRemainingRaw(
            suppliers = getSupplierRemainingRows(),
            periodUnpaidInvoices = unpaid.count,
            periodUnpaidAmount = unpaid.total,
        )
    }
}
