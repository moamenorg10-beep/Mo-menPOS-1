package com.moamen.pos.data.dao

import androidx.room.Query
import androidx.room.Transaction
import com.moamen.pos.data.CountTotal
import com.moamen.pos.data.TaxReturnRaw

interface TaxReturnQueries : ReportSummaryQueries {
    /** الفواتير غير الملغاة التي عليها ضريبة: عددها وإجمالي قيمتها (الباقي من المبيعات بلا ضريبة). */
    @Query(
        "SELECT COUNT(*) AS count, COALESCE(SUM(totalAmount), 0) AS total FROM orders " +
            "WHERE createdAt BETWEEN :from AND :to AND status != 'CANCELLED' AND deletedAt IS NULL AND taxAmount > 0",
    )
    suspend fun getTaxedSalesTotal(
        from: Long,
        to: Long,
    ): CountTotal

    /** لقطة قراءة واحدة متسقة لتقريري «الإقرار الضريبي» و«الإقرار الضريبي مع المرتجع». */
    @Transaction
    suspend fun loadTaxReturn(
        from: Long,
        to: Long,
    ): TaxReturnRaw =
        TaxReturnRaw(
            sales = getSalesTotals(from, to),
            taxedSales = getTaxedSalesTotal(from, to),
            returns = getSalesReturnRows(from, to),
        )
}
