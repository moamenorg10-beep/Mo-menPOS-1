package com.moamen.pos.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moamen.pos.data.model.CashTransaction
import com.moamen.pos.data.model.Expense
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.ShiftLiveStats
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.sync.SyncManager
import com.moamen.pos.util.AppSettingsManager
import com.moamen.pos.util.Money
import com.moamen.pos.util.PrinterConfigManager
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val WHILE_SUBSCRIBED_TIMEOUT_MILLIS = 5_000L

/** الورديات والمصروفات وحركات الدرج. المنطق في [ShiftOperations] و[FinanceOperations]. */
class ShiftsViewModel(
    application: Application,
    private val posRepository: PosRepository,
    sessionState: SessionState = SessionState(),
    settingsState: SettingsState =
        SettingsState(
            AppSettingsManager.getSettings(application),
            PrinterConfigManager.getSettings(application),
        ),
) : AndroidViewModel(application) {
    val shifts: StateFlow<List<Shift>> =
        posRepository.allShifts.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS),
            emptyList(),
        )

    val activeShift: StateFlow<Shift?> =
        posRepository.activeShift.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS),
            null,
        )

    val expenses: StateFlow<List<Expense>> =
        posRepository.allExpenses.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS),
            emptyList(),
        )

    val cashTransactions: StateFlow<List<CashTransaction>> =
        posRepository.allCashTransactions.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS),
            emptyList(),
        )

    val returnTransactions: StateFlow<List<ReturnTransaction>> =
        posRepository.allReturnTransactions.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS),
            emptyList(),
        )

    private val permissions = PermissionGate { sessionState.currentUser.value }

    private val settingsStore =
        AppSettingsStore(viewModelScope, application, settingsState, permissions) { sessionState.currentUser.value }

    // نافذة الطلبات تبقى مشتركة بها دائماً: حسابات الوردية تقرأ `.value` وقت الاستدعاء، والتدفق WhileSubscribed.
    private val ordersWindow = OrdersWindow(viewModelScope, posRepository, activeShift)

    init {
        viewModelScope.launch { ordersWindow.orders.collect { } }
    }

    private val syncManager by lazy { SyncManager.get(application) }

    private val shiftOps =
        ShiftOperations(
            scope = viewModelScope,
            repository = posRepository,
            permissions = permissions,
            orders = { ordersWindow.orders.value },
            returns = { returnTransactions.value },
            expenses = { expenses.value },
            cashTransactions = { cashTransactions.value },
            appSettings = { settingsState.appSettings.value },
            onCashierChanged = { name -> settingsStore.setCurrentCashierName(name) },
            currentUserId = { sessionState.currentUser.value?.id },
            onShiftClosed = { viewModelScope.launch { syncManager.pullAfterShiftClosed() } },
        )

    private val finance =
        FinanceOperations(
            scope = viewModelScope,
            repository = posRepository,
            permissions = permissions,
            currentUserId = { sessionState.currentUser.value?.id },
        )

    val shiftActionInProgress: StateFlow<Boolean> = shiftOps.actionInProgress

    fun calculateShiftLiveStats(shift: Shift): ShiftLiveStats = shiftOps.calculateShiftLiveStats(shift)

    fun startShift(
        openingCash: Long,
        cashierName: String,
        notes: String,
        onResult: (Shift?, String?) -> Unit,
    ) = shiftOps.startShift(openingCash, cashierName, notes, onResult)

    fun startShift(
        openingCash: Double,
        cashierName: String,
        notes: String,
        onResult: (Shift?, String?) -> Unit,
    ) = startShift(Money.fromPounds(openingCash), cashierName, notes, onResult)

    fun closeShift(
        shift: Shift,
        actualCash: Long,
        closingNotes: String,
        onResult: (Shift?, String?, String?) -> Unit,
    ) = shiftOps.closeShift(shift, actualCash, closingNotes, onResult)

    fun closeShift(
        shift: Shift,
        actualCash: Double,
        closingNotes: String,
        onResult: (Shift?, String?, String?) -> Unit,
    ) = closeShift(shift, Money.fromPounds(actualCash), closingNotes, onResult)

    fun deleteShift(
        shiftId: Long,
        onResult: (Boolean, String) -> Unit = { _, _ -> },
    ) = shiftOps.deleteShift(shiftId, onResult)

    fun updateCurrentCashierName(name: String) = settingsStore.updateCurrentCashierName(name)

    fun generateZReportText(
        shift: Shift,
        stats: ShiftLiveStats? = null,
    ): String = shiftOps.generateZReportText(shift, stats)

    fun generateXReportText(shift: Shift): String = shiftOps.generateXReportText(shift)

    fun addExpense(
        title: String,
        amount: Long,
        category: String,
        notes: String = "",
        onComplete: (Boolean, String) -> Unit = { _, _ -> },
    ) = finance.addExpense(title, amount, category, notes, onComplete)

    fun addExpense(
        title: String,
        amount: Double,
        category: String,
        notes: String = "",
        onComplete: (Boolean, String) -> Unit = { _, _ -> },
    ) = addExpense(title, Money.fromPounds(amount), category, notes, onComplete)

    fun addCashAdjustment(
        type: String,
        amount: Long,
        reason: String,
        onComplete: (Boolean, String) -> Unit = { _, _ -> },
    ) = finance.addCashAdjustment(type, amount, reason, onComplete)

    fun addCashAdjustment(
        type: String,
        amount: Double,
        reason: String,
        onComplete: (Boolean, String) -> Unit = { _, _ -> },
    ) = addCashAdjustment(type, Money.fromPounds(amount), reason, onComplete)

    fun deleteExpense(
        expenseId: Long,
        onComplete: (Boolean) -> Unit = {},
    ) = finance.deleteExpense(expenseId, onComplete)
}
