package com.moamen.pos.data.dao

import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.moamen.pos.data.model.AuditAction
import com.moamen.pos.data.model.AuditEntity
import com.moamen.pos.data.model.CashCategory
import com.moamen.pos.data.model.CashTransaction
import com.moamen.pos.data.model.CashTxType
import com.moamen.pos.data.model.RemovalOutcome
import com.moamen.pos.data.model.Supplier
import kotlinx.coroutines.flow.Flow

/** الموردون وسداد ديونهم. جزء من PosDao (خطة التقسيم، المرحلة 3.1). */
interface SupplierDao : ExpenseCashDao {
    // --- Suppliers ---
    /** الموردون الفعّالون فقط (قوائم الاختيار والشاشات). الموقوف والمحذوف منطقياً مستثنى (المرحلة 5-ج). */
    @Query("SELECT * FROM suppliers WHERE isActive = 1 AND deletedAt IS NULL ORDER BY name ASC")
    fun getAllSuppliers(): Flow<List<Supplier>>

    /** الموردون الموقوفون (لإعادة التفعيل). */
    @Query("SELECT * FROM suppliers WHERE isActive = 0 AND deletedAt IS NULL ORDER BY name ASC")
    fun getInactiveSuppliers(): Flow<List<Supplier>>

    /** **كل** الصفوف بما فيها الموقوف (النسخ الاحتياطي والبحث بالمعرّف في التاريخ). لا تُفلتر. */
    @Query("SELECT * FROM suppliers ORDER BY name ASC")
    suspend fun getAllSuppliersSync(): List<Supplier>

    @Query("UPDATE suppliers SET isActive = :active, deletedAt = :deletedAt WHERE id = :id")
    suspend fun setSupplierState(
        id: Long,
        active: Boolean,
        deletedAt: Long?,
    )

    @Query("SELECT COUNT(*) FROM expenses WHERE supplierId = :id")
    suspend fun countExpensesForSupplier(id: Long): Int

    @Query("SELECT * FROM suppliers WHERE id = :id LIMIT 1")
    suspend fun getSupplierById(id: Long): Supplier?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSupplier(supplier: Supplier): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSuppliers(suppliers: List<Supplier>): List<Long>

    @Update
    suspend fun updateSupplier(supplier: Supplier)

    @Query("SELECT COUNT(*) FROM purchase_invoices WHERE supplierId = :id")
    suspend fun countPurchaseInvoicesForSupplier(id: Long): Int

    @Query("DELETE FROM suppliers WHERE id = :id")
    suspend fun deleteSupplierRow(id: Long)

    @Transaction
    suspend fun deleteSupplierIfUnused(id: Long): Boolean {
        val supplier = getSupplierById(id) ?: return false
        if (supplier.balance != 0L ||
            countPurchaseInvoicesForSupplier(id) > 0 ||
            countExpensesForSupplier(id) > 0
        ) {
            return false
        }

        deleteSupplierRow(id)
        return true
    }

    /**
     * "حذف" مورد (المرحلة 5-ج): رصيد غير مسدد → [RemovalOutcome.REFUSED]؛ بلا فواتير ولا مصروفات → حذف فعلي؛
     * له فواتير/مصروفات → إيقاف (isActive=false + deletedAt) يخفيه من القوائم ويبقي تاريخه. يُسجَّل في التدقيق.
     */
    @Transaction
    suspend fun removeOrDeactivateSupplier(
        id: Long,
        userId: Long? = null,
    ): RemovalOutcome {
        val supplier = getSupplierById(id) ?: return RemovalOutcome.NOT_FOUND
        if (supplier.balance != 0L) return RemovalOutcome.REFUSED
        return if (countPurchaseInvoicesForSupplier(id) == 0 && countExpensesForSupplier(id) == 0) {
            deleteSupplierRow(id)
            logAudit(AuditAction.DELETE, AuditEntity.SUPPLIER, id, userId, before = supplier.name)
            RemovalOutcome.DELETED
        } else {
            setSupplierState(id, active = false, deletedAt = System.currentTimeMillis())
            logAudit(AuditAction.DEACTIVATE, AuditEntity.SUPPLIER, id, userId, before = supplier.name, details = "له فواتير/مصروفات")
            RemovalOutcome.DEACTIVATED
        }
    }

    @Transaction
    suspend fun reactivateSupplier(
        id: Long,
        userId: Long? = null,
    ): Boolean {
        val supplier = getSupplierById(id) ?: return false
        setSupplierState(id, active = true, deletedAt = null)
        logAudit(AuditAction.REACTIVATE, AuditEntity.SUPPLIER, id, userId, after = supplier.name)
        return true
    }

    @Query("DELETE FROM suppliers")
    suspend fun deleteAllSuppliers()

    /**
     * Settle or pay a supplier's balance (سداد دفعة للمورد)
     */
    @Transaction
    suspend fun paySupplierDebt(
        supplierId: Long,
        paymentAmount: Long,
        notes: String = "",
    ): Boolean {
        val supplier = getSupplierById(supplierId) ?: return false
        if (paymentAmount <= 0L) return false

        val newBalance = supplier.balance - paymentAmount
        updateSupplier(supplier.copy(balance = newBalance))

        insertCashTransaction(
            CashTransaction(
                type = CashTxType.OUT,
                amount = paymentAmount,
                reason = "سداد مستحقات للمورد: ${supplier.name} ${if (notes.isNotBlank()) "($notes)" else ""}",
                timestamp = System.currentTimeMillis(),
                category = CashCategory.SUPPLIER_PAYMENT,
                refId = supplierId,
            ),
        )
        logAudit(
            action = AuditAction.SUPPLIER_PAYMENT,
            entityType = AuditEntity.SUPPLIER,
            entityId = supplierId,
            before = "${supplier.balance}",
            after = "$newBalance",
            details = "سداد مستحقات للمورد ${supplier.name}: $paymentAmount",
        )
        return true
    }
}
