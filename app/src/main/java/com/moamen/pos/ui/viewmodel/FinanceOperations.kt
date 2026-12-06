package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.model.CashTransaction
import com.moamen.pos.data.model.CashTxType
import com.moamen.pos.data.model.Expense
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.domain.permission.ActionPermission
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * منطق المصروفات وحركات الخزينة: تسجيل مصروف (يُصرف من الصندوق)، قيد حركة دخول أو خروج يدوية،
 * وحذف مصروف مع عكس أثره على الصندوق.
 *
 * لا يعرف شيئاً عن الـViewModel: كل ما يحتاجه يصله عبر الـconstructor.
 * [PosViewModel] يحتفظ بنفس الدوال العامة ويفوّض إليه، فلا تتغير أي شاشة.
 */
internal class FinanceOperations(
    private val scope: CoroutineScope,
    private val repository: PosRepository,
    private val permissions: PermissionGate,
    private val currentUserId: () -> Long? = { null },
) {
    fun addExpense(
        title: String,
        amount: Long,
        category: String,
        notes: String = "",
        onComplete: (Boolean, String) -> Unit = { _, _ -> },
    ) {
        if (!permissions.has(Permission.EXPENSES)) {
            onComplete(false, PERMISSION_DENIED_MESSAGE)
            return
        }
        if (title.isBlank() || category.isBlank() || amount <= 0L) {
            onComplete(false, "أدخل بندًا وتصنيفًا ومبلغًا موجبًا وصالحًا للمصروف.")
            return
        }
        scope.launch {
            try {
                val expenseId =
                    repository.insertExpenseWithCashTransaction(
                        Expense(
                            title = title.trim(),
                            amount = amount,
                            category = category.trim(),
                            notes = notes.trim(),
                            userId = currentUserId(),
                        ),
                    )
                onComplete(
                    expenseId > 0,
                    if (expenseId > 0) "تم تسجيل المصروف وصرفه من الصندوق." else "تعذر تسجيل المصروف.",
                )
            } catch (e: android.database.sqlite.SQLiteException) {
                onComplete(false, "فشل تسجيل المصروف: ${e.localizedMessage ?: "حاول مرة أخرى"}")
            }
        }
    }

    fun addCashAdjustment(
        type: String,
        amount: Long,
        reason: String,
        onComplete: (Boolean, String) -> Unit = { _, _ -> },
    ) {
        if (!permissions.has(Permission.CASH_SAFE) || !permissions.authorize(ActionPermission.CASH_MOVEMENT)) {
            onComplete(false, PERMISSION_DENIED_MESSAGE)
            return
        }
        if (type !in setOf(CashTxType.IN, CashTxType.OUT) || amount <= 0L || reason.isBlank()) {
            onComplete(false, "أدخل نوع حركة وسببًا ومبلغًا موجبًا وصالحًا.")
            return
        }
        scope.launch {
            try {
                val transactionId =
                    repository.insertCashTransaction(
                        CashTransaction(
                            type = type,
                            amount = amount,
                            reason = reason.trim(),
                            userId = currentUserId(),
                        ),
                    )
                onComplete(
                    transactionId > 0,
                    if (transactionId > 0) "تم قيد حركة الصندوق بنجاح." else "تعذر تسجيل حركة الصندوق.",
                )
            } catch (e: android.database.sqlite.SQLiteException) {
                onComplete(false, "فشل تسجيل حركة الصندوق: ${e.localizedMessage ?: "حاول مرة أخرى"}")
            }
        }
    }

    fun deleteExpense(
        expenseId: Long,
        onComplete: (Boolean) -> Unit = {},
    ) {
        if (!permissions.has(Permission.EXPENSES)) {
            onComplete(false)
            return
        }
        scope.launch {
            val success = repository.deleteExpenseWithCashReversal(expenseId, currentUserId())
            onComplete(success)
        }
    }
}
