package com.moamen.pos.data.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import com.moamen.pos.data.AmountBucketRow
import com.moamen.pos.data.CancelledOrderRow
import com.moamen.pos.data.CancelledPurchaseRow
import com.moamen.pos.data.CardMovementRaw
import com.moamen.pos.data.CardMovementRow
import com.moamen.pos.data.CashMovementRaw
import com.moamen.pos.data.CashMovementRow
import com.moamen.pos.data.CountTotal
import com.moamen.pos.data.CreditOrderRow
import com.moamen.pos.data.CustomerInfoRow
import com.moamen.pos.data.CustomerItemRow
import com.moamen.pos.data.CustomerLedgerRaw
import com.moamen.pos.data.CustomerOrderRow
import com.moamen.pos.data.CustomerPaymentMovementRow
import com.moamen.pos.data.CustomerPaymentRow
import com.moamen.pos.data.CustomerReceivableRow
import com.moamen.pos.data.CustomerReceivablesRaw
import com.moamen.pos.data.CustomerReturnRow
import com.moamen.pos.data.CustomerTaxRow
import com.moamen.pos.data.DamagedReportRow
import com.moamen.pos.data.DiscountOrderRow
import com.moamen.pos.data.ExpenseReportRow
import com.moamen.pos.data.ExpiryBatchRow
import com.moamen.pos.data.FinancialSummaryCalculator
import com.moamen.pos.data.ProductMovementRaw
import com.moamen.pos.data.PurchaseBucketRow
import com.moamen.pos.data.PurchaseReturnEntry
import com.moamen.pos.data.PurchasesReportRaw
import com.moamen.pos.data.ReportData
import com.moamen.pos.data.RestockedLine
import com.moamen.pos.data.SalesBucketRow
import com.moamen.pos.data.SalesReturnRow
import com.moamen.pos.data.SalesTotals
import com.moamen.pos.data.StockItemInfoRow
import com.moamen.pos.data.StockMovementReportRow
import com.moamen.pos.data.StocktakeRow
import com.moamen.pos.data.StoreMovementRaw
import com.moamen.pos.data.SupplierCancelRefundRow
import com.moamen.pos.data.SupplierInfoRow
import com.moamen.pos.data.SupplierInvoiceRow
import com.moamen.pos.data.SupplierItemRow
import com.moamen.pos.data.SupplierLedgerRaw
import com.moamen.pos.data.SupplierPaymentMovementRow
import com.moamen.pos.data.SupplierPaymentRow
import com.moamen.pos.data.SupplierRemainingRaw
import com.moamen.pos.data.SupplierRemainingRow
import com.moamen.pos.data.SupplierReturnRow
import com.moamen.pos.data.TaxByItemRaw
import com.moamen.pos.data.TaxItemRow
import com.moamen.pos.data.TaxReturnRaw
import com.moamen.pos.data.model.Expense
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.ReturnTransaction
import kotlinx.coroutines.flow.Flow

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

/**
 * المرحلة 7-أ: تقارير الفترة بتجميعات SQL على فهارس التاريخ (`createdAt` / `date`). كل ما هنا قراءة فقط.
 * النطاق شامل الطرفين (BETWEEN) كما كان التصفية في الذاكرة؛ والصفوف المحذوفة منطقياً (`deletedAt`) مستبعدة.
 */
@Dao
interface ReportDao {
    @Query(
        "SELECT COUNT(*) AS ordersCount, " +
            "COALESCE(SUM(totalAmount), 0) AS grossSales, " +
            "COALESCE(SUM(taxAmount), 0) AS tax, " +
            "COALESCE(SUM(discountAmount), 0) AS orderDiscounts, " +
            "COALESCE(SUM(deliveryFee), 0) AS deliveryFees, " +
            "COALESCE(SUM(totalFoodCost), 0) AS foodCost, " +
            "COALESCE(SUM(CASE WHEN " + REPORT_HAS_SPLIT + " THEN cashPaid " +
            "WHEN paymentMethod COLLATE NOCASE IN " + REPORT_CASH_METHODS + " THEN totalAmount ELSE 0 END), 0) AS cashSales, " +
            "COALESCE(SUM(CASE WHEN " + REPORT_HAS_SPLIT + " THEN cardPaid " +
            "WHEN paymentMethod COLLATE NOCASE IN " + REPORT_CARD_METHODS + " THEN totalAmount ELSE 0 END), 0) AS cardSales, " +
            "COALESCE(SUM(CASE WHEN " + REPORT_HAS_SPLIT + " THEN qrPaid " +
            "WHEN paymentMethod COLLATE NOCASE NOT IN " + REPORT_CASH_METHODS + " " +
            "AND paymentMethod COLLATE NOCASE NOT IN " + REPORT_CARD_METHODS + " THEN totalAmount ELSE 0 END), 0) AS qrSales, " +
            "COALESCE(SUM(CASE WHEN " + REPORT_HAS_SPLIT + " THEN creditAmount ELSE 0 END), 0) AS creditSales, " +
            "COALESCE(SUM(CASE WHEN orderType = 'DINE_IN' THEN 1 ELSE 0 END), 0) AS dineInCount, " +
            "COALESCE(SUM(CASE WHEN orderType = 'TAKEAWAY' THEN 1 ELSE 0 END), 0) AS takeawayCount, " +
            "COALESCE(SUM(CASE WHEN orderType = 'DELIVERY' THEN 1 ELSE 0 END), 0) AS deliveryCount " +
            "FROM orders WHERE createdAt BETWEEN :from AND :to AND status != 'CANCELLED' AND deletedAt IS NULL",
    )
    suspend fun getSalesTotals(
        from: Long,
        to: Long,
    ): SalesTotals

    @Query(
        "SELECT COALESCE(SUM(oi.discountAmount), 0) FROM order_items oi JOIN orders o ON o.id = oi.orderId " +
            "WHERE o.createdAt BETWEEN :from AND :to AND o.status != 'CANCELLED' " +
            "AND o.deletedAt IS NULL AND oi.deletedAt IS NULL",
    )
    suspend fun getItemDiscountsTotal(
        from: Long,
        to: Long,
    ): Long

    @Query(
        "SELECT COUNT(*) AS count, COALESCE(SUM(totalAmount), 0) AS total FROM orders " +
            "WHERE createdAt BETWEEN :from AND :to AND status = 'CANCELLED' AND deletedAt IS NULL",
    )
    suspend fun getCancelledSalesTotal(
        from: Long,
        to: Long,
    ): CountTotal

    @Query(
        "SELECT COUNT(*) AS count, COALESCE(SUM(amount), 0) AS total FROM expenses " +
            "WHERE date BETWEEN :from AND :to AND deletedAt IS NULL",
    )
    suspend fun getExpensesTotal(
        from: Long,
        to: Long,
    ): CountTotal

    @Query(
        "SELECT COUNT(*) AS count, COALESCE(SUM(totalAmount), 0) AS total FROM purchase_invoices " +
            "WHERE createdAt BETWEEN :from AND :to AND paymentStatus != 'CANCELLED' AND deletedAt IS NULL",
    )
    suspend fun getActivePurchasesTotal(
        from: Long,
        to: Long,
    ): CountTotal

    @Query(
        "SELECT COUNT(*) AS count, COALESCE(SUM(totalAmount), 0) AS total FROM purchase_invoices " +
            "WHERE createdAt BETWEEN :from AND :to AND paymentStatus = 'CANCELLED' AND deletedAt IS NULL",
    )
    suspend fun getCancelledPurchasesTotal(
        from: Long,
        to: Long,
    ): CountTotal

    /** مرتجعات المشتريات بتاريخ تنفيذها (وليس تاريخ فاتورة التوريد). */
    @Query(
        "SELECT COUNT(*) AS count, COALESCE(SUM(totalAmount), 0) AS total FROM purchase_return_transactions " +
            "WHERE createdAt BETWEEN :from AND :to AND deletedAt IS NULL",
    )
    suspend fun getPurchaseReturnsTotal(
        from: Long,
        to: Long,
    ): CountTotal

    @Query(
        "SELECT rt.totalRefundAmount AS refund, o.totalAmount AS orderTotal, " +
            "o.deliveryFee AS orderDeliveryFee, o.taxAmount AS orderTax " +
            "FROM return_transactions rt LEFT JOIN orders o ON o.id = rt.orderId " +
            "WHERE rt.createdAt BETWEEN :from AND :to AND rt.deletedAt IS NULL",
    )
    suspend fun getSalesReturnRows(
        from: Long,
        to: Long,
    ): List<SalesReturnRow>

    @Query(
        "SELECT ri.quantityReturned AS quantity, " +
            "COALESCE((SELECT oi.unitCostQirsh FROM order_items oi WHERE oi.orderId = rt.orderId " +
            "AND oi.productId = ri.productId ORDER BY oi.id LIMIT 1), 0) AS unitCost " +
            "FROM return_items ri JOIN return_transactions rt ON rt.id = ri.returnTransactionId " +
            "WHERE rt.createdAt BETWEEN :from AND :to AND rt.restockedToInventory = 1 " +
            "AND rt.deletedAt IS NULL AND ri.deletedAt IS NULL",
    )
    suspend fun getRestockedLines(
        from: Long,
        to: Long,
    ): List<RestockedLine>

    // ---- قوائم الفترة (للألسنة): مرتبة من الأحدث ----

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

    // ---- المرحلة 2 (المتجر والمبيعات): تقارير الفترة بدلاء زمنية من 15 دقيقة (انظر ReportRowModels.kt) ----

    @Query(
        "SELECT (createdAt / 900000) * 900000 AS bucketStart, COUNT(*) AS count, " +
            "COALESCE(SUM(totalAmount), 0) AS gross, COALESCE(SUM(taxAmount), 0) AS tax, " +
            "COALESCE(SUM(deliveryFee), 0) AS delivery, " +
            "COALESCE(SUM(" + REPORT_CASH_EXPR + "), 0) AS cash, " +
            "COALESCE(SUM(" + REPORT_CARD_EXPR + "), 0) AS card, " +
            "COALESCE(SUM(" + REPORT_QR_EXPR + "), 0) AS qr, " +
            "COALESCE(SUM(" + REPORT_CREDIT_EXPR + "), 0) AS credit " +
            "FROM orders WHERE createdAt BETWEEN :from AND :to AND status != 'CANCELLED' AND deletedAt IS NULL " +
            "GROUP BY createdAt / 900000 ORDER BY bucketStart",
    )
    suspend fun getSalesBuckets(
        from: Long,
        to: Long,
    ): List<SalesBucketRow>

    @Query(
        "SELECT (createdAt / 900000) * 900000 AS bucketStart, COUNT(*) AS count, " +
            "COALESCE(SUM(totalRefundAmount), 0) AS amount FROM return_transactions " +
            "WHERE createdAt BETWEEN :from AND :to AND deletedAt IS NULL " +
            "GROUP BY createdAt / 900000 ORDER BY bucketStart",
    )
    suspend fun getSalesReturnBuckets(
        from: Long,
        to: Long,
    ): List<AmountBucketRow>

    @Query(
        "SELECT (createdAt / 900000) * 900000 AS bucketStart, COUNT(*) AS count, " +
            "COALESCE(SUM(totalAmount), 0) AS amount FROM purchase_invoices " +
            "WHERE createdAt BETWEEN :from AND :to AND paymentStatus != 'CANCELLED' AND deletedAt IS NULL " +
            "GROUP BY createdAt / 900000 ORDER BY bucketStart",
    )
    suspend fun getPurchaseBuckets(
        from: Long,
        to: Long,
    ): List<AmountBucketRow>

    @Query(
        "SELECT (createdAt / 900000) * 900000 AS bucketStart, COUNT(*) AS count, " +
            "COALESCE(SUM(totalAmount), 0) AS amount FROM purchase_return_transactions " +
            "WHERE createdAt BETWEEN :from AND :to AND deletedAt IS NULL " +
            "GROUP BY createdAt / 900000 ORDER BY bucketStart",
    )
    suspend fun getPurchaseReturnBuckets(
        from: Long,
        to: Long,
    ): List<AmountBucketRow>

    @Query(
        "SELECT (date / 900000) * 900000 AS bucketStart, COUNT(*) AS count, " +
            "COALESCE(SUM(amount), 0) AS amount FROM expenses " +
            "WHERE date BETWEEN :from AND :to AND deletedAt IS NULL " +
            "GROUP BY date / 900000 ORDER BY bucketStart",
    )
    suspend fun getExpenseBuckets(
        from: Long,
        to: Long,
    ): List<AmountBucketRow>

    /** لقطة قراءة واحدة متسقة لتقريري «حركة المتجر». */
    @Transaction
    suspend fun loadStoreMovement(
        from: Long,
        to: Long,
    ): StoreMovementRaw =
        StoreMovementRaw(
            sales = getSalesBuckets(from, to),
            salesReturns = getSalesReturnBuckets(from, to),
            purchases = getPurchaseBuckets(from, to),
            purchaseReturns = getPurchaseReturnBuckets(from, to),
            expenses = getExpenseBuckets(from, to),
        )

    /** فواتير غير ملغاة فيها خصم (على الفاتورة أو على بنودها)، من الأحدث. مجموعها = discounts في FinancialSummary. */
    @Query(
        "SELECT * FROM (SELECT o.id AS orderId, o.orderNumber AS orderNumber, o.createdAt AS createdAt, " +
            "o.customerName AS customerName, o.discountAmount AS orderDiscount, " +
            "COALESCE((SELECT SUM(oi.discountAmount) FROM order_items oi " +
            "WHERE oi.orderId = o.id AND oi.deletedAt IS NULL), 0) AS itemDiscount " +
            "FROM orders o WHERE o.createdAt BETWEEN :from AND :to AND o.status != 'CANCELLED' AND o.deletedAt IS NULL) " +
            "WHERE orderDiscount + itemDiscount > 0 ORDER BY createdAt DESC",
    )
    suspend fun getDiscountOrders(
        from: Long,
        to: Long,
    ): List<DiscountOrderRow>

    /** فواتير غير ملغاة فيها جزء آجل (بتعريف creditSales في FinancialSummary). */
    @Query(
        "SELECT id AS orderId, orderNumber, createdAt, customerName, totalAmount, creditAmount FROM orders " +
            "WHERE createdAt BETWEEN :from AND :to AND status != 'CANCELLED' AND deletedAt IS NULL " +
            "AND creditAmount > 0 ORDER BY createdAt DESC",
    )
    suspend fun getCreditOrders(
        from: Long,
        to: Long,
    ): List<CreditOrderRow>

    /** فواتير المبيعات الملغاة بتاريخ إنشائها (كما في cancelledSalesValue) مع السبب ومن ألغاها. */
    @Query(
        "SELECT o.orderNumber AS orderNumber, o.createdAt AS createdAt, o.customerName AS customerName, " +
            "o.totalAmount AS totalAmount, o.cancelledAt AS cancelledAt, o.cancelReason AS cancelReason, " +
            "u.displayName AS cancelledByName FROM orders o LEFT JOIN users u ON u.id = o.cancelledBy " +
            "WHERE o.createdAt BETWEEN :from AND :to AND o.status = 'CANCELLED' AND o.deletedAt IS NULL " +
            "ORDER BY o.createdAt DESC",
    )
    suspend fun getCancelledOrders(
        from: Long,
        to: Long,
    ): List<CancelledOrderRow>

    /** بنود الفواتير غير الملغاة ذات الضريبة فقط، لتوزيع ضريبة الفاتورة عليها (لا ضريبة مخزَّنة على البند). */
    @Query(
        "SELECT o.id AS orderId, o.taxAmount AS orderTax, oi.productId AS productId, oi.productName AS productName, " +
            "oi.quantity AS quantity, oi.unitPrice AS unitPrice, oi.discountAmount AS discountAmount " +
            "FROM orders o JOIN order_items oi ON oi.orderId = o.id " +
            "WHERE o.createdAt BETWEEN :from AND :to AND o.status != 'CANCELLED' AND o.deletedAt IS NULL " +
            "AND oi.deletedAt IS NULL AND o.taxAmount > 0 ORDER BY o.id, oi.id",
    )
    suspend fun getTaxItemRows(
        from: Long,
        to: Long,
    ): List<TaxItemRow>

    /** لقطة قراءة واحدة متسقة لتقرير «إجمالي الضرائب حسب الصنف». */
    @Transaction
    suspend fun loadTaxByItem(
        from: Long,
        to: Long,
    ): TaxByItemRaw = TaxByItemRaw(rows = getTaxItemRows(from, to), salesTax = getSalesTotals(from, to).tax)

    /** ضريبة المبيعات لكل عميل (الفواتير غير الملغاة ذات الضريبة). الأعلى ضريبة أولاً. */
    @Query(
        "SELECT o.customerId AS customerId, COALESCE(MAX(c.name), MAX(o.customerName)) AS customerName, " +
            "COUNT(*) AS ordersCount, COALESCE(SUM(o.totalAmount), 0) AS total, COALESCE(SUM(o.taxAmount), 0) AS tax " +
            "FROM orders o LEFT JOIN customers c ON c.id = o.customerId " +
            "WHERE o.createdAt BETWEEN :from AND :to AND o.status != 'CANCELLED' AND o.deletedAt IS NULL " +
            "GROUP BY o.customerId HAVING SUM(o.taxAmount) > 0 ORDER BY tax DESC, customerName",
    )
    suspend fun getTaxByCustomer(
        from: Long,
        to: Long,
    ): List<CustomerTaxRow>

    // ---- المرحلة 3 (العملاء): استعلامات قراءة فقط، بلا تغيير في المخطط (انظر CustomerReportRows.kt) ----

    @Query("SELECT id AS customerId, name, phone, creditBalance AS storedBalance FROM customers WHERE id = :customerId LIMIT 1")
    suspend fun getCustomerInfoRow(customerId: Long): CustomerInfoRow?

    /** كل العملاء غير المحذوفين (الموقوف يُحذف منطقيًا فيُستثنى أيضًا) بنقاطهم ورصيدهم المخزَّن. */
    @Query(
        "SELECT id AS customerId, name, phone, points, creditBalance AS balance FROM customers " +
            "WHERE deletedAt IS NULL ORDER BY name",
    )
    suspend fun getCustomerReceivableRows(): List<CustomerReceivableRow>

    /** فواتير الفترة المرتبطة بعملاء مسجلين (بنفس تعريف إحصائيات التبويب القديم: كل فواتير الفترة غير المحذوفة). */
    @Query(
        "SELECT COUNT(*) FROM orders WHERE createdAt BETWEEN :from AND :to " +
            "AND customerId IS NOT NULL AND customerId > 0 AND deletedAt IS NULL",
    )
    suspend fun countCustomerLinkedOrders(
        from: Long,
        to: Long,
    ): Int

    /** لقطة قراءة واحدة متسقة لتقرير «ذمم العملاء». */
    @Transaction
    suspend fun loadCustomerReceivables(
        from: Long,
        to: Long,
    ): CustomerReceivablesRaw =
        CustomerReceivablesRaw(
            customers = getCustomerReceivableRows(),
            linkedOrders = countCustomerLinkedOrders(from, to),
        )

    /** فواتير عميل غير الملغاة من أول حركة حتى [to] (لحساب الرصيد قبل الفترة). */
    @Query(
        "SELECT id AS orderId, orderNumber, createdAt, totalAmount, taxAmount, discountAmount, deliveryFee, " +
            "cashPaid, cardPaid, qrPaid, creditAmount, paymentMethod FROM orders " +
            "WHERE customerId = :customerId AND status != 'CANCELLED' AND deletedAt IS NULL AND createdAt <= :to " +
            "ORDER BY createdAt, id",
    )
    suspend fun getCustomerLedgerOrders(
        customerId: Long,
        to: Long,
    ): List<CustomerOrderRow>

    /** مرتجعات فواتير عميل حتى [to] مع آجل الفاتورة وإجماليها (لحساب الدين الملغي). */
    @Query(
        "SELECT rt.id AS returnId, rt.returnNumber AS returnNumber, rt.orderId AS orderId, rt.orderNumber AS orderNumber, " +
            "rt.createdAt AS createdAt, rt.totalRefundAmount AS refundAmount, rt.settledAmount AS settledAmount, " +
            "rt.refundMethod AS refundMethod, rt.reason AS reason, o.creditAmount AS orderCredit, " +
            "o.totalAmount AS orderTotal, " +
            "CASE WHEN o.status = 'CANCELLED' OR o.deletedAt IS NOT NULL THEN 1 ELSE 0 END AS orderVoided " +
            "FROM return_transactions rt JOIN orders o ON o.id = rt.orderId " +
            "WHERE o.customerId = :customerId AND rt.deletedAt IS NULL AND rt.createdAt <= :to " +
            "ORDER BY rt.createdAt, rt.id",
    )
    suspend fun getCustomerLedgerReturns(
        customerId: Long,
        to: Long,
    ): List<CustomerReturnRow>

    /** دفعات سداد عميل حتى [to]. */
    @Query(
        "SELECT id AS paymentId, createdAt, amount, method, note FROM customer_payments " +
            "WHERE customerId = :customerId AND deletedAt IS NULL AND createdAt <= :to ORDER BY createdAt, id",
    )
    suspend fun getCustomerLedgerPayments(
        customerId: Long,
        to: Long,
    ): List<CustomerPaymentRow>

    /** بنود فواتير عميل غير الملغاة في الفترة فقط. */
    @Query(
        "SELECT o.id AS orderId, oi.productId AS productId, oi.productName AS productName, oi.quantity AS quantity, " +
            "oi.unitPrice AS unitPrice, oi.discountAmount AS discountAmount " +
            "FROM orders o JOIN order_items oi ON oi.orderId = o.id " +
            "WHERE o.customerId = :customerId AND o.createdAt BETWEEN :from AND :to " +
            "AND o.status != 'CANCELLED' AND o.deletedAt IS NULL AND oi.deletedAt IS NULL " +
            "ORDER BY o.createdAt, o.id, oi.id",
    )
    suspend fun getCustomerLedgerItems(
        customerId: Long,
        from: Long,
        to: Long,
    ): List<CustomerItemRow>

    /** لقطة قراءة واحدة متسقة لكل تقارير «عميل محدد» (الفترة [from, to]). */
    @Transaction
    suspend fun loadCustomerLedger(
        customerId: Long,
        from: Long,
        to: Long,
    ): CustomerLedgerRaw =
        CustomerLedgerRaw(
            customer = getCustomerInfoRow(customerId),
            orders = getCustomerLedgerOrders(customerId, to),
            returns = getCustomerLedgerReturns(customerId, to),
            payments = getCustomerLedgerPayments(customerId, to),
            items = getCustomerLedgerItems(customerId, from, to),
        )

    /** دفعات سداد كل العملاء في الفترة، من الأقدم (حركة السداد). */
    @Query(
        "SELECT cp.id AS paymentId, cp.createdAt AS createdAt, cp.customerId AS customerId, c.name AS customerName, " +
            "cp.amount AS amount, cp.method AS method, cp.note AS note " +
            "FROM customer_payments cp JOIN customers c ON c.id = cp.customerId " +
            "WHERE cp.createdAt BETWEEN :from AND :to AND cp.deletedAt IS NULL ORDER BY cp.createdAt, cp.id",
    )
    suspend fun getCustomerPaymentRowsInRange(
        from: Long,
        to: Long,
    ): List<CustomerPaymentMovementRow>

    // ---- المرحلة 4 (المشتريات والموردون): استعلامات قراءة فقط، بلا تغيير في المخطط (انظر SupplierReportRows.kt) ----

    /** فواتير المشتريات غير الملغاة بدلاء من 15 دقيقة، مع المدفوع نقدًا وبنكيًا (الباقي آجل). */
    @Query(
        "SELECT (createdAt / 900000) * 900000 AS bucketStart, COUNT(*) AS count, " +
            "COALESCE(SUM(totalAmount), 0) AS total, COALESCE(SUM(paidAmount), 0) AS paid, " +
            "COALESCE(SUM(CASE WHEN paymentType COLLATE NOCASE IN " + REPORT_CASH_METHODS + " THEN paidAmount ELSE 0 END), 0) AS cashPaid, " +
            "COALESCE(SUM(CASE WHEN paymentType COLLATE NOCASE IN " + REPORT_BANK_METHODS + " THEN paidAmount ELSE 0 END), 0) AS bankPaid " +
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

    @Query("SELECT id AS supplierId, name, phone, balance AS storedBalance FROM suppliers WHERE id = :supplierId LIMIT 1")
    suspend fun getSupplierInfoRow(supplierId: Long): SupplierInfoRow?

    /** فواتير مورد غير الملغاة من أول حركة حتى [to] (لحساب الرصيد قبل الفترة). */
    @Query(
        "SELECT id AS invoiceId, invoiceNumber, createdAt, totalAmount, paidAmount, paymentType FROM purchase_invoices " +
            "WHERE supplierId = :supplierId AND paymentStatus != 'CANCELLED' AND deletedAt IS NULL AND createdAt <= :to " +
            "ORDER BY createdAt, id",
    )
    suspend fun getSupplierLedgerInvoices(
        supplierId: Long,
        to: Long,
    ): List<SupplierInvoiceRow>

    /** مرتجعات المشتريات لمورد حتى [to]. */
    @Query(
        "SELECT id AS returnId, returnNumber, invoiceNumber, createdAt, totalAmount AS amount, refundMethod, reason " +
            "FROM purchase_return_transactions " +
            "WHERE supplierId = :supplierId AND deletedAt IS NULL AND createdAt <= :to ORDER BY createdAt, id",
    )
    suspend fun getSupplierLedgerReturns(
        supplierId: Long,
        to: Long,
    ): List<SupplierReturnRow>

    /** دفعات سداد مورد حتى [to]: حركات الصندوق الخارجة بفئة SUPPLIER_PAYMENT ومرجعها المورد. */
    @Query(
        "SELECT id AS paymentId, timestamp AS createdAt, amount, reason FROM cash_transactions " +
            "WHERE category = 'SUPPLIER_PAYMENT' AND type = 'OUT' AND refId = :supplierId " +
            "AND deletedAt IS NULL AND timestamp <= :to ORDER BY timestamp, id",
    )
    suspend fun getSupplierLedgerPayments(
        supplierId: Long,
        to: Long,
    ): List<SupplierPaymentRow>

    /** ما رُدّ نقدًا من المورد عند إلغاء فواتير مدفوعة نقدًا (حتى [to])؛ لا يمس رصيده لأن الفاتورة كلها تُستبعد. */
    @Query(
        "SELECT id AS invoiceId, invoiceNumber, COALESCE(cancelledAt, createdAt) AS refundedAt, paidAmount AS amount " +
            "FROM purchase_invoices WHERE supplierId = :supplierId AND paymentStatus = 'CANCELLED' AND deletedAt IS NULL " +
            "AND paidAmount > 0 AND paymentType COLLATE NOCASE IN " + REPORT_CASH_METHODS + " " +
            "AND COALESCE(cancelledAt, createdAt) <= :to ORDER BY COALESCE(cancelledAt, createdAt), id",
    )
    suspend fun getSupplierCancelRefunds(
        supplierId: Long,
        to: Long,
    ): List<SupplierCancelRefundRow>

    /** بنود فواتير مورد غير الملغاة في الفترة فقط. */
    @Query(
        "SELECT p.id AS invoiceId, pi.stockItemId AS stockItemId, pi.itemName AS itemName, pi.unit AS unit, " +
            "pi.quantity AS quantity, pi.totalCost AS totalCost " +
            "FROM purchase_invoices p JOIN purchase_items pi ON pi.purchaseInvoiceId = p.id " +
            "WHERE p.supplierId = :supplierId AND p.createdAt BETWEEN :from AND :to " +
            "AND p.paymentStatus != 'CANCELLED' AND p.deletedAt IS NULL AND pi.deletedAt IS NULL " +
            "ORDER BY p.createdAt, p.id, pi.id",
    )
    suspend fun getSupplierLedgerItems(
        supplierId: Long,
        from: Long,
        to: Long,
    ): List<SupplierItemRow>

    /** لقطة قراءة واحدة متسقة لكل تقارير «مورد محدد» (الفترة [from, to]). */
    @Transaction
    suspend fun loadSupplierLedger(
        supplierId: Long,
        from: Long,
        to: Long,
    ): SupplierLedgerRaw =
        SupplierLedgerRaw(
            supplier = getSupplierInfoRow(supplierId),
            invoices = getSupplierLedgerInvoices(supplierId, to),
            returns = getSupplierLedgerReturns(supplierId, to),
            payments = getSupplierLedgerPayments(supplierId, to),
            cancelRefunds = getSupplierCancelRefunds(supplierId, to),
            items = getSupplierLedgerItems(supplierId, from, to),
        )

    /** دفعات سداد كل الموردين في الفترة، من الأقدم (حركة السداد). */
    @Query(
        "SELECT ct.id AS paymentId, ct.timestamp AS createdAt, ct.refId AS supplierId, COALESCE(s.name, '') AS supplierName, " +
            "ct.amount AS amount, ct.reason AS reason " +
            "FROM cash_transactions ct LEFT JOIN suppliers s ON s.id = ct.refId " +
            "WHERE ct.category = 'SUPPLIER_PAYMENT' AND ct.type = 'OUT' AND ct.deletedAt IS NULL " +
            "AND ct.timestamp BETWEEN :from AND :to ORDER BY ct.timestamp, ct.id",
    )
    suspend fun getSupplierPaymentRowsInRange(
        from: Long,
        to: Long,
    ): List<SupplierPaymentMovementRow>

    // ------------------------------------------------------------------
    // المخازن (المرحلة 5): كله قراءة فقط. الجرد بالأرصدة الحالية، والصفوف المحذوفة منطقيًا مستبعدة.
    // ------------------------------------------------------------------

    /** كل مواد المخزون غير المحذوفة بأرصدتها الحالية (أساس الجرد بأنواعه). */
    @Query(
        "SELECT id AS itemId, name, unit, category, stockQuantity AS quantity, costPerUnitMilli AS unitCostMilli, " +
            "minStockAlert FROM stock_items WHERE deletedAt IS NULL ORDER BY name COLLATE NOCASE, id",
    )
    suspend fun getStocktakeRows(): List<StocktakeRow>

    /**
     * دفعات المواد ذات تتبع الدفعات (`trackingMode = 'BATCH'`) التي بقي منها رصيد، الأقرب انتهاءً أولًا؛
     * وبلا تاريخ انتهاء في الآخر (يعدّها المُنشئ ولا يعرضها).
     */
    @Query(
        "SELECT b.id AS batchId, b.itemId AS itemId, i.name AS itemName, i.unit AS unit, b.batchNumber AS batchNumber, " +
            "b.expiryDate AS expiryDate, b.qtyRemaining AS quantity, b.unitCostMilli AS unitCostMilli " +
            "FROM stock_batches b INNER JOIN stock_items i ON i.id = b.itemId " +
            "WHERE b.deletedAt IS NULL AND i.deletedAt IS NULL AND i.trackingMode = 'BATCH' AND b.qtyRemaining > 0 " +
            "ORDER BY CASE WHEN b.expiryDate = '' THEN 1 ELSE 0 END, b.expiryDate, i.name COLLATE NOCASE, b.id",
    )
    suspend fun getExpiryBatchRows(): List<ExpiryBatchRow>

    @Query(
        "SELECT id AS itemId, name, unit, category, stockQuantity AS quantity, costPerUnitMilli AS unitCostMilli " +
            "FROM stock_items WHERE id = :itemId AND deletedAt IS NULL LIMIT 1",
    )
    suspend fun getStockItemInfoRow(itemId: Long): StockItemInfoRow?

    /** رصيد المادة قبل [before] = مجموع كل حركاتها السابقة (لا رصيد افتتاحي مخزَّن غير حركة OPENING). */
    @Query(
        "SELECT COALESCE(SUM(qtyDelta), 0) FROM stock_movements " +
            "WHERE itemId = :itemId AND deletedAt IS NULL AND createdAt < :before",
    )
    suspend fun getStockQuantityBefore(
        itemId: Long,
        before: Long,
    ): Long

    @Query(
        "SELECT m.id AS movementId, m.createdAt AS createdAt, m.type AS type, m.qtyDelta AS qtyDelta, " +
            "m.unitCostMilli AS unitCostMilli, m.balanceAfter AS balanceAfter, m.note AS note, u.displayName AS userName " +
            "FROM stock_movements m LEFT JOIN users u ON u.id = m.userId " +
            "WHERE m.itemId = :itemId AND m.deletedAt IS NULL AND m.createdAt BETWEEN :from AND :to " +
            "ORDER BY m.createdAt, m.id",
    )
    suspend fun getStockMovementRows(
        itemId: Long,
        from: Long,
        to: Long,
    ): List<StockMovementReportRow>

    /** لقطة قراءة واحدة متسقة لتقرير «حركة منتج». */
    @Transaction
    suspend fun loadProductMovement(
        itemId: Long,
        from: Long,
        to: Long,
    ): ProductMovementRaw =
        ProductMovementRaw(
            item = getStockItemInfoRow(itemId),
            openingQty = getStockQuantityBefore(itemId, from),
            movements = getStockMovementRows(itemId, from, to),
        )

    /** حركات التالف (`WASTE`) في الفترة، من الأقدم إلى الأحدث. */
    @Query(
        "SELECT m.id AS movementId, m.createdAt AS createdAt, i.name AS itemName, i.unit AS unit, " +
            "m.qtyDelta AS qtyDelta, m.unitCostMilli AS unitCostMilli, m.note AS note, u.displayName AS userName " +
            "FROM stock_movements m INNER JOIN stock_items i ON i.id = m.itemId LEFT JOIN users u ON u.id = m.userId " +
            "WHERE m.type = 'WASTE' AND m.deletedAt IS NULL AND m.createdAt BETWEEN :from AND :to " +
            "ORDER BY m.createdAt, m.id",
    )
    suspend fun getDamagedRows(
        from: Long,
        to: Long,
    ): List<DamagedReportRow>

    // ------------------------------------------------------------------
    // الصندوق والمصروفات (المرحلة 6): كله قراءة فقط، والصفوف المحذوفة منطقيًا مستبعدة.
    // ------------------------------------------------------------------

    /** حركات الدرج النقدي في الفترة (كل أنواعها)، من الأقدم إلى الأحدث. */
    @Query(
        "SELECT ct.id AS txId, ct.timestamp AS timestamp, ct.type AS type, ct.category AS category, ct.amount AS amount, " +
            "ct.reason AS reason, u.displayName AS userName " +
            "FROM cash_transactions ct LEFT JOIN users u ON u.id = ct.userId " +
            "WHERE ct.deletedAt IS NULL AND ct.timestamp BETWEEN :from AND :to ORDER BY ct.timestamp, ct.id",
    )
    suspend fun getCashMovementRows(
        from: Long,
        to: Long,
    ): List<CashMovementRow>

    /** صافي حركات الدرج قبل [before]: الوارد (IN وSALE) ناقص الصادر (OUT). */
    @Query(
        "SELECT COALESCE(SUM(CASE WHEN type = 'OUT' THEN -amount ELSE amount END), 0) FROM cash_transactions " +
            "WHERE deletedAt IS NULL AND timestamp < :before",
    )
    suspend fun getCashBalanceBefore(before: Long): Long

    /** لقطة قراءة واحدة متسقة لتقرير «حركة الصندوق» (نقدًا). */
    @Transaction
    suspend fun loadCashMovement(
        from: Long,
        to: Long,
    ): CashMovementRaw =
        CashMovementRaw(
            openingBalance = getCashBalanceBefore(from),
            movements = getCashMovementRows(from, to),
        )

    /**
     * حركة البطاقة المشتقة في الفترة: الجزء المدفوع بالبطاقة من الفواتير (بتاريخ إنشائها، وتشمل الملغاة كما يبقى
     * بيعها النقدي في الدرج)، وإلغاؤها (بتاريخ الإلغاء)، ودفعات سداد العملاء بالبطاقة، والمرتجعات المردودة على البطاقة.
     */
    @Query(
        "SELECT * FROM (" +
            "SELECT 'SALE' AS kind, id AS refId, orderNumber AS number, customerName AS party, createdAt AS timestamp, " +
            "(" + REPORT_CARD_EXPR + ") AS amount FROM orders " +
            "WHERE deletedAt IS NULL AND createdAt BETWEEN :from AND :to " +
            "UNION ALL " +
            "SELECT 'SALE_CANCEL', id, orderNumber, customerName, COALESCE(cancelledAt, createdAt), " +
            "(" + REPORT_CARD_EXPR + ") FROM orders " +
            "WHERE deletedAt IS NULL AND status = 'CANCELLED' AND COALESCE(cancelledAt, createdAt) BETWEEN :from AND :to " +
            "UNION ALL " +
            "SELECT 'CUSTOMER_PAYMENT', cp.id, '', COALESCE(c.name, ''), cp.createdAt, cp.amount " +
            "FROM customer_payments cp LEFT JOIN customers c ON c.id = cp.customerId " +
            "WHERE cp.deletedAt IS NULL AND cp.method COLLATE NOCASE IN " + REPORT_CARD_METHODS + " " +
            "AND cp.createdAt BETWEEN :from AND :to " +
            "UNION ALL " +
            "SELECT 'RETURN_REFUND', id, returnNumber, customerName, createdAt, settledAmount FROM return_transactions " +
            "WHERE deletedAt IS NULL AND refundMethod COLLATE NOCASE IN " + REPORT_CARD_REFUND_METHODS + " " +
            "AND createdAt BETWEEN :from AND :to" +
            ") WHERE amount > 0 ORDER BY timestamp, kind, refId",
    )
    suspend fun getCardMovementRows(
        from: Long,
        to: Long,
    ): List<CardMovementRow>

    /** صافي حركة البطاقة المشتقة قبل [before] (بنفس تعريف [getCardMovementRows]: الوارد موجب والصادر سالب). */
    @Query(
        "SELECT COALESCE(SUM(delta), 0) FROM (" +
            "SELECT (" + REPORT_CARD_EXPR + ") AS delta FROM orders " +
            "WHERE deletedAt IS NULL AND createdAt < :before " +
            "UNION ALL " +
            "SELECT -(" + REPORT_CARD_EXPR + ") FROM orders " +
            "WHERE deletedAt IS NULL AND status = 'CANCELLED' AND COALESCE(cancelledAt, createdAt) < :before " +
            "UNION ALL " +
            "SELECT cp.amount FROM customer_payments cp " +
            "WHERE cp.deletedAt IS NULL AND cp.method COLLATE NOCASE IN " + REPORT_CARD_METHODS + " AND cp.createdAt < :before " +
            "UNION ALL " +
            "SELECT -settledAmount FROM return_transactions " +
            "WHERE deletedAt IS NULL AND settledAmount > 0 AND refundMethod COLLATE NOCASE IN " + REPORT_CARD_REFUND_METHODS + " " +
            "AND createdAt < :before)",
    )
    suspend fun getCardBalanceBefore(before: Long): Long

    /** لقطة قراءة واحدة متسقة لتقرير «حركة الصندوق» (بطاقة). */
    @Transaction
    suspend fun loadCardMovement(
        from: Long,
        to: Long,
    ): CardMovementRaw =
        CardMovementRaw(
            openingBalance = getCardBalanceBefore(from),
            movements = getCardMovementRows(from, to),
        )

    /** مصروفات الفترة غير المحذوفة، من الأقدم؛ مجموعها = expensesTotal في ملخص الأرباح. أساس تقارير المصروفات الخمسة. */
    @Query(
        "SELECT e.id AS expenseId, e.date AS date, e.title AS title, e.category AS category, e.amount AS amount, " +
            "e.notes AS notes, u.displayName AS userName, s.name AS supplierName FROM expenses e " +
            "LEFT JOIN users u ON u.id = e.userId LEFT JOIN suppliers s ON s.id = e.supplierId " +
            "WHERE e.date BETWEEN :from AND :to AND e.deletedAt IS NULL ORDER BY e.date, e.id",
    )
    suspend fun getExpenseReportRows(
        from: Long,
        to: Long,
    ): List<ExpenseReportRow>

    // ------------------------------------------------------------------
    // الإقرار الضريبي (المرحلة 7): قراءة فقط. الأرقام نفسها التي يبني عليها ملخص الأرباح (getSalesTotals وgetSalesReturnRows).
    // ------------------------------------------------------------------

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
