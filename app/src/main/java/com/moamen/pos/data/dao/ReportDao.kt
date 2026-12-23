package com.moamen.pos.data.dao

import androidx.room.Dao

/** أسماء طرق الدفع المعتمدة لتوزيع الفواتير القديمة (نفس قوائم OrderPaymentSplit). */
internal const val REPORT_CASH_METHODS = "('CASH','نقدي','نقد')"
internal const val REPORT_CARD_METHODS = "('CARD','بطاقة','شبكة','فيزا')"

/** أسماء الدفع البنكي لفواتير المشتريات (نفس تطبيع PurchasePaymentType). */
internal const val REPORT_BANK_METHODS = "('BANK','بنك','تحويل بنكي')"

/** طرق رد المرتجع بالبطاقة (واجهة المرتجعات تكتب «بطاقة بنكية»؛ والبقية للبيانات القديمة والمستوردة). */
internal const val REPORT_CARD_REFUND_METHODS = "('CARD','بطاقة','بطاقة بنكية','شبكة','فيزا','VISA')"
internal const val REPORT_HAS_SPLIT = "(cashPaid + cardPaid + qrPaid + creditAmount) > 0"

// توزيع الدفع لكل فاتورة (نفس تعابير getSalesTotals، تُعاد هنا لتقارير الدلاء الزمنية)
internal const val REPORT_CASH_EXPR =
    "CASE WHEN " + REPORT_HAS_SPLIT + " THEN cashPaid " +
        "WHEN paymentMethod COLLATE NOCASE IN " + REPORT_CASH_METHODS + " THEN totalAmount ELSE 0 END"
internal const val REPORT_CARD_EXPR =
    "CASE WHEN " + REPORT_HAS_SPLIT + " THEN cardPaid " +
        "WHEN paymentMethod COLLATE NOCASE IN " + REPORT_CARD_METHODS + " THEN totalAmount ELSE 0 END"
internal const val REPORT_QR_EXPR =
    "CASE WHEN " + REPORT_HAS_SPLIT + " THEN qrPaid " +
        "WHEN paymentMethod COLLATE NOCASE NOT IN " + REPORT_CASH_METHODS + " " +
        "AND paymentMethod COLLATE NOCASE NOT IN " + REPORT_CARD_METHODS + " THEN totalAmount ELSE 0 END"
internal const val REPORT_CREDIT_EXPR = "CASE WHEN " + REPORT_HAS_SPLIT + " THEN creditAmount ELSE 0 END"

@Dao
interface ReportDao :
    ReportSummaryQueries,
    StoreSalesReportQueries,
    CustomerReportQueries,
    SupplierReportQueries,
    InventoryReportQueries,
    CashExpenseReportQueries,
    SalesOpsReportQueries,
    ZReportQueries
