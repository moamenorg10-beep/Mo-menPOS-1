package com.moamen.pos.data.dao

import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.moamen.pos.data.model.AuditAction
import com.moamen.pos.data.model.AuditEntity
import com.moamen.pos.data.model.CashCategory
import com.moamen.pos.data.model.CashTransaction
import com.moamen.pos.data.model.CashTxType
import com.moamen.pos.data.model.Expense
import kotlinx.coroutines.flow.Flow

/** المصروفات وحركات الخزينة. جزء من PosDao (خطة التقسيم، المرحلة 3.1). */
interface ExpenseCashDao : AuditDao {
    // --- Expenses ---
    @Query("SELECT * FROM expenses ORDER BY date DESC")
    fun getAllExpenses(): Flow<List<Expense>>

    @Query("SELECT * FROM expenses ORDER BY date DESC")
    suspend fun getAllExpensesSync(): List<Expense>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: Expense): Long

    /**
     * يسجّل المصروف وحركة الخزينة الخارجة معه ذرياً. المصروف يُنسب للوردية المفتوحة (إن وُجدت) وللجهاز
     * والفرع (المرحلة 5-أ/5-د)، وحركة الكاش تحمل نفس الوردية والمستخدم.
     */
    @Transaction
    suspend fun insertExpenseWithCashTransaction(expense: Expense): Long {
        if (expense.title.isBlank() || expense.category.isBlank() ||
            expense.amount <= 0L
        ) {
            return -1L
        }

        val origin = currentOrigin()
        val shiftId = expense.shiftId ?: currentOpenShiftId()
        val stamped =
            expense.copy(
                shiftId = shiftId,
                deviceId = expense.deviceId ?: origin.deviceId,
                branchId = expense.branchId ?: origin.branchId,
            )
        val expenseId = insertExpense(stamped)
        insertCashTransaction(
            CashTransaction(
                type = CashTxType.OUT,
                amount = expense.amount,
                reason = "سحب مصروف: ${expense.title}",
                timestamp = expense.date,
                category = CashCategory.EXPENSE,
                refId = expenseId,
                shiftId = shiftId,
                userId = expense.userId,
            ),
        )
        return expenseId
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpenses(expenses: List<Expense>): List<Long>

    @Query("SELECT * FROM expenses WHERE id = :id LIMIT 1")
    suspend fun getExpenseById(id: Long): Expense?

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteExpense(id: Long)

    /**
     * حذف مصروف مع عكس أثره على الدرج. يُسجَّل في سجل التدقيق (المرحلة 5-ج).
     * حركة العكس تُنسب للوردية المفتوحة وقت الحذف (الدرج الذي استلم المبلغ فعلاً).
     */
    @Transaction
    suspend fun deleteExpenseWithCashReversal(
        id: Long,
        userId: Long? = null,
    ): Boolean {
        val expense = getExpenseById(id) ?: return false
        deleteExpense(id)
        val sameShift = expense.shiftId == currentOpenShiftId()
        insertCashTransaction(
            CashTransaction(
                type = CashTxType.IN,
                amount = expense.amount,
                reason = "إلغاء مصروف: ${expense.title}",
                timestamp = System.currentTimeMillis(),
                category = if (sameShift) CashCategory.EXPENSE_VOID else CashCategory.MANUAL,
                userId = userId,
            ),
        )
        logAudit(
            action = AuditAction.EXPENSE_DELETE,
            entityType = AuditEntity.EXPENSE,
            entityId = id,
            userId = userId,
            before = "${expense.title}: ${expense.amount}",
            details = "قيمة المصروف أُعيدت للدرج",
        )
        return true
    }

    @Query("DELETE FROM expenses")
    suspend fun deleteAllExpenses()

    // --- Cash Drawer Transactions ---
    @Query("SELECT * FROM cash_transactions ORDER BY timestamp DESC")
    fun getAllCashTransactions(): Flow<List<CashTransaction>>

    @Query("SELECT * FROM cash_transactions ORDER BY timestamp DESC")
    suspend fun getAllCashTransactionsSync(): List<CashTransaction>

    /** كل حركات درج وردية بعينها (المرحلة 5-أ): أساس مطابقة الدرج بدل التخمين بالتوقيت. */
    @Query("SELECT * FROM cash_transactions WHERE shiftId = :shiftId ORDER BY timestamp ASC, id ASC")
    suspend fun getCashTransactionsForShift(shiftId: Long): List<CashTransaction>

    // إدراج خام. استعمل [insertCashTransaction] (يختم الوردية والجهاز).
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCashTransactionRow(tx: CashTransaction): Long

    /**
     * يدرج حركة خزينة ويختمها بـ: الوردية المفتوحة وقت الحركة، وهوية الجهاز والفرع (ما لم تحملها أصلاً).
     * الحركات التي تخص وردية أُغلقت للتو (SHIFT_CLOSE) تمرر `shiftId` صراحةً.
     */
    @Transaction
    suspend fun insertCashTransaction(tx: CashTransaction): Long {
        val origin = currentOrigin()
        return insertCashTransactionRow(
            tx.copy(
                shiftId = tx.shiftId ?: currentOpenShiftId(),
                deviceId = tx.deviceId ?: origin.deviceId,
                branchId = tx.branchId ?: origin.branchId,
            ),
        )
    }

    // RESTORE ONLY — إدراج خام بعد مسح الجداول (لا ختم).
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCashTransactions(txs: List<CashTransaction>): List<Long>

    @Query("DELETE FROM cash_transactions")
    suspend fun deleteAllCashTransactions()
}
