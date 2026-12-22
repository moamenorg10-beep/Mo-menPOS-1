package com.moamen.pos.data.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import com.moamen.pos.data.CreditReturnRow
import com.moamen.pos.data.CustomerAmount
import com.moamen.pos.data.CustomerBalanceCheck
import com.moamen.pos.data.CustomerBalanceRow
import com.moamen.pos.data.OrderPaymentSplit
import com.moamen.pos.data.SupplierAmount
import com.moamen.pos.data.SupplierBalanceCheck
import com.moamen.pos.data.SupplierBalanceRow

/**
 * المرحلة 7-ج: مطابقة الأرصدة مع دفتر الحركات (قراءة فقط). الرصيد المخزَّن في `customers.creditBalance` يجب أن يساوي
 * ما تقوله الحركات نفسها؛ أي فرق دليل خلل أو تعديل يدوي ويظهر للمدير.
 *
 * رصيد العميل موقَّع: موجب = عليه (دين)، سالب = له.
 * المتوقَّع = آجل الفواتير غير الملغاة
 *           − ما عُكس من الآجل بالمرتجعات (تناسبياً مع نسبة المرتجع من الفاتورة)
 *           − دفعات السداد
 *           − الاسترداد الفعلي للمرتجعات المردودة على حساب العميل (`settledAmount`، أي بعد خصم الدين الملغي).
 */
@Dao
interface ReconciliationDao {
    @Query("SELECT id AS customerId, name, creditBalance AS storedBalance FROM customers WHERE deletedAt IS NULL")
    suspend fun getCustomerBalanceRows(): List<CustomerBalanceRow>

    @Query(
        "SELECT customerId AS customerId, COALESCE(SUM(creditAmount), 0) AS amount FROM orders " +
            "WHERE customerId IS NOT NULL AND status != 'CANCELLED' AND deletedAt IS NULL GROUP BY customerId",
    )
    suspend fun getCreditSalesByCustomer(): List<CustomerAmount>

    @Query(
        "SELECT customerId AS customerId, COALESCE(SUM(amount), 0) AS amount FROM customer_payments " +
            "WHERE deletedAt IS NULL GROUP BY customerId",
    )
    suspend fun getPaymentsByCustomer(): List<CustomerAmount>

    @Query(
        "SELECT o.customerId AS customerId, COALESCE(SUM(rt.settledAmount), 0) AS amount " +
            "FROM return_transactions rt JOIN orders o ON o.id = rt.orderId " +
            "WHERE o.customerId IS NOT NULL AND rt.deletedAt IS NULL " +
            "AND rt.refundMethod COLLATE NOCASE IN ('رصيد عميل','CUSTOMER_CREDIT') GROUP BY o.customerId",
    )
    suspend fun getCreditRefundsByCustomer(): List<CustomerAmount>

    @Query(
        "SELECT o.customerId AS customerId, o.creditAmount AS creditAmount, " +
            "o.totalAmount - MAX(o.roundingAdjustment, 0) AS totalAmount, " +
            "COALESCE(SUM(rt.totalRefundAmount), 0) AS refunded " +
            "FROM orders o JOIN return_transactions rt ON rt.orderId = o.id " +
            "WHERE o.customerId IS NOT NULL AND o.creditAmount > 0 AND o.status != 'CANCELLED' " +
            "AND o.deletedAt IS NULL AND rt.deletedAt IS NULL GROUP BY o.id",
    )
    suspend fun getCreditOrderReturns(): List<CreditReturnRow>

    /** كل العملاء مع المخزَّن والمتوقَّع والفرق (لقطة قراءة واحدة). الفرق الصفري = مطابق. */
    @Transaction
    suspend fun reconcileCustomerBalances(): List<CustomerBalanceCheck> {
        val sales = getCreditSalesByCustomer().associate { it.customerId to it.amount }
        val payments = getPaymentsByCustomer().associate { it.customerId to it.amount }
        val creditRefunds = getCreditRefundsByCustomer().associate { it.customerId to it.amount }
        val reversed = HashMap<Long, Long>()
        for (row in getCreditOrderReturns()) {
            val part =
                OrderPaymentSplit
                    .proportion(row.creditAmount, row.refunded, row.totalAmount)
                    .coerceIn(0L, row.creditAmount)
            reversed[row.customerId] = (reversed[row.customerId] ?: 0L) + part
        }
        return getCustomerBalanceRows().map { c ->
            val expected =
                (sales[c.customerId] ?: 0L) - (reversed[c.customerId] ?: 0L) -
                    (payments[c.customerId] ?: 0L) - (creditRefunds[c.customerId] ?: 0L)
            CustomerBalanceCheck(c.customerId, c.name, c.stored, expected)
        }
    }

    // ---- مطابقة أرصدة الموردين (المرحلة 0) ----

    @Query("SELECT id AS supplierId, name, balance AS storedBalance FROM suppliers WHERE deletedAt IS NULL")
    suspend fun getSupplierBalanceRows(): List<SupplierBalanceRow>

    @Query(
        "SELECT supplierId AS supplierId, COALESCE(SUM(totalAmount - paidAmount), 0) AS amount " +
            "FROM purchase_invoices WHERE supplierId > 0 AND paymentStatus != 'CANCELLED' " +
            "AND deletedAt IS NULL GROUP BY supplierId",
    )
    suspend fun getUnpaidPurchasesBySupplier(): List<SupplierAmount>

    @Query(
        "SELECT refId AS supplierId, COALESCE(SUM(amount), 0) AS amount " +
            "FROM cash_transactions WHERE category = 'SUPPLIER_PAYMENT' AND type = 'OUT' GROUP BY refId",
    )
    suspend fun getPaymentsBySupplier(): List<SupplierAmount>

    @Query(
        "SELECT supplierId AS supplierId, COALESCE(SUM(totalAmount), 0) AS amount " +
            "FROM purchase_return_transactions " +
            "WHERE supplierId > 0 AND deletedAt IS NULL AND refundMethod COLLATE NOCASE NOT IN ('نقدي', 'CASH') " +
            "GROUP BY supplierId",
    )
    suspend fun getPurchaseReturnDeductionsBySupplier(): List<SupplierAmount>

    /** مطابقة رصيد الموردين مع دفتر الحركات: رصيد المورد المتوقع = الآجل − السداد − المرتجع إلى الحساب */
    @Transaction
    suspend fun reconcileSupplierBalances(): List<SupplierBalanceCheck> {
        val unpaidPurchases = getUnpaidPurchasesBySupplier().associate { it.supplierId to it.amount }
        val payments = getPaymentsBySupplier().associate { it.supplierId to it.amount }
        val returns = getPurchaseReturnDeductionsBySupplier().associate { it.supplierId to it.amount }
        return getSupplierBalanceRows().map { s ->
            val expected = (unpaidPurchases[s.supplierId] ?: 0L) - (payments[s.supplierId] ?: 0L) - (returns[s.supplierId] ?: 0L)
            SupplierBalanceCheck(s.supplierId, s.name, s.stored, expected)
        }
    }
}
