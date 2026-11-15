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
import com.moamen.pos.data.model.DocType
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.ShiftStatus
import kotlinx.coroutines.flow.Flow

/** الورديات وتقرير Z. جزء من PosDao (خطة التقسيم، المرحلة 3.1). */
interface ShiftDao :
    ExpenseCashDao,
    NumberingDao {
    // --- Shifts & Z-Report ---
    @Query("SELECT * FROM shifts ORDER BY startTime DESC")
    fun getAllShifts(): Flow<List<Shift>>

    @Query("SELECT * FROM shifts ORDER BY startTime DESC")
    suspend fun getAllShiftsSync(): List<Shift>

    @Query("SELECT * FROM shifts WHERE status = 'OPEN' ORDER BY startTime DESC LIMIT 1")
    fun getActiveShift(): Flow<Shift?>

    @Query("SELECT * FROM shifts WHERE status = 'OPEN' ORDER BY startTime DESC LIMIT 1")
    suspend fun getActiveShiftSync(): Shift?

    @Query("SELECT * FROM shifts WHERE id = :id")
    suspend fun getShiftById(id: Long): Shift?

    // ABORT (لا REPLACE): مع الفهارس الفريدة على رقم الوردية، REPLACE كان سيحذف وردية أخرى بصمت.
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertShift(shift: Shift): Long

    /**
     * يفتح وردية جديدة. رقم الوردية وdeviceId وseq تُسند هنا من NumberingDao.nextNumber داخل
     * نفس المعاملة (أي قيمة في [shift] لهذه الحقول تُتجاهل). الصف المُدرج يُقرأ بـ [getShiftById].
     * وردية واحدة مفتوحة فقط: فحص بالكود هنا + مشغّلات SQLite كطبقة ثانية (AppDatabase.installTriggers).
     */
    @Transaction
    suspend fun startShiftTransaction(
        shift: Shift,
        userId: Long? = null,
    ): Long {
        if (shift.id != 0L || shift.status != ShiftStatus.OPEN ||
            shift.openingCash < 0L ||
            getActiveShiftSync() != null
        ) {
            return -1L
        }

        val issued = nextNumber(DocType.SHIFT)
        val numbered =
            shift.copy(
                shiftNumber = issued.number,
                deviceId = issued.deviceId,
                seq = issued.seq,
                branchId = issued.branchId,
            )
        val shiftId = insertShift(numbered)
        if (numbered.openingCash > 0L) {
            insertCashTransaction(
                CashTransaction(
                    type = CashTxType.IN,
                    amount = numbered.openingCash,
                    reason = "رصيد عهدة افتتاحي لوردية الكاشير ${numbered.shiftNumber} (${numbered.cashierName})",
                    timestamp = numbered.startTime,
                    category = CashCategory.OPENING_FLOAT,
                    refId = shiftId,
                    shiftId = shiftId,
                    userId = userId,
                ),
            )
        }
        logAudit(
            action = AuditAction.SHIFT_OPEN,
            entityType = AuditEntity.SHIFT,
            entityId = shiftId,
            userId = userId,
            after = "${numbered.openingCash}",
            details = "وردية ${numbered.shiftNumber} - الكاشير ${numbered.cashierName}",
            shiftId = shiftId,
        )
        return shiftId
    }

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertShifts(shifts: List<Shift>): List<Long>

    @Update
    suspend fun updateShift(shift: Shift)

    @Transaction
    suspend fun closeShiftTransaction(
        closedShift: Shift,
        cashTransaction: CashTransaction?,
        userId: Long? = null,
    ): Boolean {
        val actualCash = closedShift.actualCash ?: return false
        if (closedShift.status != ShiftStatus.CLOSED || actualCash < 0L) return false

        val currentShift = getShiftById(closedShift.id) ?: return false
        if (currentShift.status != ShiftStatus.OPEN) return false

        if (cashTransaction != null &&
            (
                cashTransaction.type != CashTxType.OUT || cashTransaction.category != CashCategory.SHIFT_CLOSE ||
                    cashTransaction.refId != closedShift.id || cashTransaction.amount != actualCash
            )
        ) {
            return false
        }

        // أعمدة الترقيم لا تتغير بعد الإنشاء: نثبّتها من الصف المخزَّن حتى لو وصل closedShift
        // من نسخة قديمة في الواجهة (بلا deviceId/seq).
        updateShift(
            closedShift.copy(
                shiftNumber = currentShift.shiftNumber,
                deviceId = currentShift.deviceId,
                seq = currentShift.seq,
                branchId = currentShift.branchId,
                uuid = currentShift.uuid,
            ),
        )
        // حركة توريد النقدية تخص الوردية التي أُغلقت للتو (لا توجد وردية مفتوحة بعد التحديث أعلاه).
        cashTransaction?.let { insertCashTransaction(it.copy(shiftId = closedShift.id, userId = it.userId ?: userId)) }
        logAudit(
            action = AuditAction.SHIFT_CLOSE,
            entityType = AuditEntity.SHIFT,
            entityId = closedShift.id,
            userId = userId,
            before = "${closedShift.expectedCash}",
            after = "$actualCash",
            details = "وردية ${currentShift.shiftNumber} - الفرق ${closedShift.cashDifference}",
            shiftId = closedShift.id,
        )
        return true
    }

    @Query("DELETE FROM shifts WHERE id = :id")
    suspend fun deleteShift(id: Long)

    @Query("SELECT COUNT(*) FROM orders WHERE shiftId = :shiftId")
    suspend fun countOrdersForShift(shiftId: Long): Int

    @Query("SELECT COUNT(*) FROM return_transactions WHERE shiftId = :shiftId")
    suspend fun countReturnsForShift(shiftId: Long): Int

    @Query("SELECT COUNT(*) FROM customer_payments WHERE shiftId = :shiftId")
    suspend fun countCustomerPaymentsForShift(shiftId: Long): Int

    /**
     * حذف وردية من السجل بشرط ألا ترتبط بأي طلب/مرتجع/دفعة عميل (الروابط SET_NULL فكانت
     * ستفقد انتماءها للوردية بصمت وتخرج من تقاريرها). يرجع false إن رُفض الحذف.
     */
    @Query("SELECT COUNT(*) FROM cash_transactions WHERE shiftId = :shiftId")
    suspend fun countCashTransactionsForShift(shiftId: Long): Int

    @Query("SELECT COUNT(*) FROM expenses WHERE shiftId = :shiftId")
    suspend fun countExpensesForShift(shiftId: Long): Int

    @Query("SELECT COUNT(*) FROM purchase_return_transactions WHERE shiftId = :shiftId")
    suspend fun countPurchaseReturnsForShift(shiftId: Long): Int

    /**
     * حذف وردية من السجل بشرط ألا ترتبط بأي طلب/مرتجع/دفعة/حركة كاش/مصروف (الروابط SET_NULL فكانت
     * ستفقد انتماءها للوردية بصمت وتخرج من تقاريرها ومن مطابقة درجها). يرجع false إن رُفض الحذف.
     * يُسجَّل الحذف في سجل التدقيق.
     */
    @Transaction
    suspend fun deleteShiftIfUnlinked(
        id: Long,
        userId: Long? = null,
    ): Boolean {
        if (countOrdersForShift(id) > 0 || countReturnsForShift(id) > 0 || countCustomerPaymentsForShift(id) > 0 ||
            countCashTransactionsForShift(id) > 0 || countExpensesForShift(id) > 0 ||
            countPurchaseReturnsForShift(id) > 0
        ) {
            return false
        }
        val shift = getShiftById(id)
        deleteShift(id)
        logAudit(
            action = AuditAction.SHIFT_DELETE,
            entityType = AuditEntity.SHIFT,
            entityId = id,
            userId = userId,
            details = "وردية ${shift?.shiftNumber.orEmpty()}",
            shiftId = null,
        )
        return true
    }

    @Query("DELETE FROM shifts")
    suspend fun deleteAllShifts()
}
