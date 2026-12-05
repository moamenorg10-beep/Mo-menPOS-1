package com.moamen.pos.data.dao

import androidx.room.Query
import androidx.room.Transaction
import com.moamen.pos.data.CountTotal
import com.moamen.pos.data.LegacyTaxSales
import com.moamen.pos.data.TaxRateSalesRow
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

    /** صافي وضريبة كل نسبة من بنود الفواتير غير الملغاة ذات اللقطة (النسبة الصفرية تظهر بضريبة صفر). */
    @Query(
        "SELECT oi.taxName AS name, oi.taxKind AS kind, oi.taxValue AS value, COUNT(*) AS lines, " +
            "COALESCE(SUM(oi.taxNetAmount), 0) AS net, COALESCE(SUM(oi.taxAmount), 0) AS tax " +
            "FROM order_items oi JOIN orders o ON o.id = oi.orderId " +
            "WHERE o.createdAt BETWEEN :from AND :to AND o.status != 'CANCELLED' AND o.deletedAt IS NULL " +
            "AND oi.deletedAt IS NULL AND oi.taxKind != '' " +
            "GROUP BY oi.taxName, oi.taxKind, oi.taxValue ORDER BY oi.taxValue DESC, oi.taxName",
    )
    suspend fun getTaxByRate(
        from: Long,
        to: Long,
    ): List<TaxRateSalesRow>

    /** فواتير بلا أي بند بلقطة ضريبة (قديمة): العدد والأساس (الإجمالي − الضريبة) والضريبة. */
    @Query(
        "SELECT COUNT(*) AS count, COALESCE(SUM(o.totalAmount - o.taxAmount), 0) AS base, " +
            "COALESCE(SUM(o.taxAmount), 0) AS tax FROM orders o " +
            "WHERE o.createdAt BETWEEN :from AND :to AND o.status != 'CANCELLED' AND o.deletedAt IS NULL " +
            "AND NOT EXISTS (SELECT 1 FROM order_items oi WHERE oi.orderId = o.id AND oi.deletedAt IS NULL AND oi.taxKind != '')",
    )
    suspend fun getLegacyTaxSales(
        from: Long,
        to: Long,
    ): LegacyTaxSales

    /** رسوم توصيل الفواتير غير الملغاة التي لها بند بلقطة ضريبة. */
    @Query(
        "SELECT COALESCE(SUM(o.deliveryFee), 0) FROM orders o " +
            "WHERE o.createdAt BETWEEN :from AND :to AND o.status != 'CANCELLED' AND o.deletedAt IS NULL " +
            "AND EXISTS (SELECT 1 FROM order_items oi WHERE oi.orderId = o.id AND oi.deletedAt IS NULL AND oi.taxKind != '')",
    )
    suspend fun getSnapshotDelivery(
        from: Long,
        to: Long,
    ): Long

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
            byRate = getTaxByRate(from, to),
            legacySales = getLegacyTaxSales(from, to),
            snapshotDelivery = getSnapshotDelivery(from, to),
        )
}
