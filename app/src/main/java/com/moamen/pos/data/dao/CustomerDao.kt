package com.moamen.pos.data.dao

import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.moamen.pos.data.OrderPaymentSplit
import com.moamen.pos.data.model.AuditAction
import com.moamen.pos.data.model.AuditEntity
import com.moamen.pos.data.model.CashCategory
import com.moamen.pos.data.model.CashTransaction
import com.moamen.pos.data.model.CashTxType
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.CustomerAddress
import com.moamen.pos.data.model.CustomerPayment
import com.moamen.pos.data.model.CustomerPhone
import com.moamen.pos.data.model.RemovalOutcome
import kotlinx.coroutines.flow.Flow

/** العملاء والهواتف والعناوين ودفعات الآجل. جزء من PosDao (خطة التقسيم، المرحلة 3.1). */
interface CustomerDao :
    ShiftDao,
    CreditLedgerDao {
    @Query("UPDATE customers SET creditBalance = creditBalance + :amount WHERE id = :customerId")
    suspend fun updateCustomerCreditBalance(
        customerId: Long,
        amount: Long,
    )

    // --- Customers ---

    /** العملاء الفعّالون فقط (قوائم الاختيار والشاشات). الموقوف والمحذوف منطقياً مستثنى (المرحلة 5-ج). */
    @Query("SELECT * FROM customers WHERE isActive = 1 AND deletedAt IS NULL ORDER BY name ASC")
    fun getAllCustomers(): Flow<List<Customer>>

    /** **كل** الصفوف بما فيها الموقوف (النسخ الاحتياطي والبحث بالمعرّف في التاريخ). لا تُفلتر. */
    @Query("SELECT * FROM customers ORDER BY name ASC")
    suspend fun getAllCustomersSync(): List<Customer>

    @Query("UPDATE customers SET isActive = :active, deletedAt = :deletedAt WHERE id = :id")
    suspend fun setCustomerState(
        id: Long,
        active: Boolean,
        deletedAt: Long?,
    )

    @Query("SELECT * FROM customers WHERE id = :id LIMIT 1")
    suspend fun getCustomerById(id: Long): Customer?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomer(customer: Customer): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomers(customers: List<Customer>): List<Long>

    @Query("DELETE FROM customers WHERE id = :id")
    suspend fun deleteCustomer(id: Long)

    @Query("SELECT COUNT(*) FROM orders WHERE customerId = :customerId")
    suspend fun countOrdersForCustomer(customerId: Long): Int

    @Query("SELECT COUNT(*) FROM customer_payments WHERE customerId = :customerId")
    suspend fun countPaymentsForCustomer(customerId: Long): Int

    /**
     * حذف عميل بلا أثر مالي فقط: يُرفض إن كانت له طلبات أو دفعات أو رصيد آجل.
     * للتطبيق استعمل [removeOrDeactivateCustomer] (يوقف بدل الرفض عند وجود تاريخ).
     */
    @Transaction
    suspend fun deleteCustomerIfUnlinked(id: Long): Boolean {
        val customer = getCustomerById(id) ?: return false
        if (customer.creditBalance != 0L || countOrdersForCustomer(id) > 0 || countPaymentsForCustomer(id) > 0) {
            return false
        }
        deleteCustomer(id)
        return true
    }

    /**
     * "حذف" عميل (المرحلة 5-ج): رصيد غير مسدد → [RemovalOutcome.REFUSED]؛ بلا تاريخ → حذف فعلي؛
     * له طلبات/دفعات → إيقاف (isActive=false + deletedAt) يخفيه من القوائم ويبقي تاريخه. يُسجَّل في التدقيق.
     */
    @Transaction
    suspend fun removeOrDeactivateCustomer(
        id: Long,
        userId: Long? = null,
    ): RemovalOutcome {
        val customer = getCustomerById(id) ?: return RemovalOutcome.NOT_FOUND
        if (customer.creditBalance != 0L) return RemovalOutcome.REFUSED
        return if (countOrdersForCustomer(id) == 0 && countPaymentsForCustomer(id) == 0) {
            deleteCustomer(id)
            logAudit(AuditAction.DELETE, AuditEntity.CUSTOMER, id, userId, before = customer.name)
            RemovalOutcome.DELETED
        } else {
            setCustomerState(id, active = false, deletedAt = System.currentTimeMillis())
            logAudit(AuditAction.DEACTIVATE, AuditEntity.CUSTOMER, id, userId, before = customer.name, details = "له سجل طلبات/دفعات")
            RemovalOutcome.DEACTIVATED
        }
    }

    @Transaction
    suspend fun reactivateCustomer(
        id: Long,
        userId: Long? = null,
    ): Boolean {
        val customer = getCustomerById(id) ?: return false
        setCustomerState(id, active = true, deletedAt = null)
        logAudit(AuditAction.REACTIVATE, AuditEntity.CUSTOMER, id, userId, after = customer.name)
        return true
    }

    // --- Customer credit payments (B4) ---
    @Query("SELECT * FROM customer_payments ORDER BY createdAt DESC, id DESC")
    fun getAllCustomerPayments(): Flow<List<CustomerPayment>>

    @Query("SELECT * FROM customer_payments ORDER BY id ASC")
    suspend fun getAllCustomerPaymentsSync(): List<CustomerPayment>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomerPayment(payment: CustomerPayment): Long

    // RESTORE ONLY — إدراج خام بعد مسح الجداول. ممنوع استخدامه خارج restoreFullDatabase.
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomerPayments(payments: List<CustomerPayment>): List<Long>

    @Query("DELETE FROM customer_payments")
    suspend fun deleteAllCustomerPayments()

    /**
     * سداد دين عميل ذرياً: يسجّل الدفعة، ينقص creditBalance، وإن كان السداد نقدياً يسجّل حركة خزينة داخلة.
     * يرجع id الدفعة، أو -1 عند: مبلغ <= 0 · عميل غير موجود · مبلغ أكبر من الدين · لا وردية مفتوحة.
     */
    @Transaction
    suspend fun executeCustomerPaymentTransaction(
        customerId: Long,
        amount: Long,
        method: String,
        note: String,
        userId: Long?,
        now: Long = System.currentTimeMillis(),
        chosenInvoices: Set<Long> = emptySet(),
    ): Long {
        if (amount <= 0L) return -1L
        val customer = getCustomerById(customerId) ?: return -1L
        if (amount > customer.creditBalance) return -1L
        val shift = getActiveShiftSync() ?: return -1L

        val shares = planAllocation(customerId, amount, chosenInvoices, now) ?: return -1L
        val origin = currentOrigin()
        val paymentId =
            insertCustomerPayment(
                CustomerPayment(
                    customerId = customerId,
                    amount = amount,
                    method = method,
                    note = note,
                    createdAt = now,
                    shiftId = shift.id,
                    userId = userId,
                    deviceId = origin.deviceId,
                    branchId = origin.branchId,
                ),
            )
        updateCustomerCreditBalance(customerId, -amount)
        saveAllocation(customerId, paymentId, shares, now)
        if (OrderPaymentSplit.isCashMethod(method)) {
            insertCashTransaction(
                CashTransaction(
                    type = CashTxType.IN,
                    amount = amount,
                    reason = "سداد دين العميل ${customer.name}",
                    timestamp = now,
                    category = CashCategory.CUSTOMER_PAYMENT,
                    refId = paymentId,
                    shiftId = shift.id,
                    userId = userId,
                ),
            )
        }
        logAudit(
            action = AuditAction.CUSTOMER_PAYMENT,
            entityType = AuditEntity.CUSTOMER_PAYMENT,
            entityId = paymentId,
            userId = userId,
            before = "${customer.creditBalance}",
            after = "${customer.creditBalance - amount}",
            details = "سداد ${customer.name} ($method)",
            shiftId = shift.id,
        )
        return paymentId
    }

    @Query("DELETE FROM customers")
    suspend fun deleteAllCustomers()

    @Query("SELECT * FROM customer_phones")
    abstract fun getAllCustomerPhonesSync(): List<CustomerPhone>

    @Query("SELECT * FROM customer_addresses")
    abstract fun getAllCustomerAddressesSync(): List<CustomerAddress>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertCustomerPhones(phones: List<CustomerPhone>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertCustomerAddresses(addresses: List<CustomerAddress>)

    @Query("DELETE FROM customer_phones")
    abstract suspend fun deleteAllCustomerPhones()

    @Query("DELETE FROM customer_addresses")
    abstract suspend fun deleteAllCustomerAddresses()

    @Update
    suspend fun updateCustomer(customer: Customer)

    /**
     * تعديل عميل مع تسجيل أي تغيير مباشر في رصيده الآجل (المرحلة 5-ج). تغييرات الرصيد الناتجة عن
     * البيع والسداد والمرتجع تُوثَّق في عملياتها؛ هذه الدالة تلتقط التعديل اليدوي من شاشة العميل.
     */
    @Transaction
    suspend fun updateCustomerAudited(
        customer: Customer,
        userId: Long? = null,
    ) {
        val old = getCustomerById(customer.id)
        updateCustomer(customer)
        if (old != null && old.creditBalance != customer.creditBalance) {
            logAudit(
                action = AuditAction.CUSTOMER_BALANCE_ADJUST,
                entityType = AuditEntity.CUSTOMER,
                entityId = customer.id,
                userId = userId,
                before = "${old.creditBalance}",
                after = "${customer.creditBalance}",
                details = customer.name,
            )
        }
    }
}
