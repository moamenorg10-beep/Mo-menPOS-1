package com.moamen.pos.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moamen.pos.data.model.CashTransaction
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchaseItem
import com.moamen.pos.data.model.PurchaseReturnWithItems
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.data.repository.LookupRepository
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.util.AppSettingsManager
import com.moamen.pos.util.PrinterConfigManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

private const val WHILE_SUBSCRIBED_TIMEOUT_MILLIS = 5_000L

/**
 * الموردون وفواتير الشراء (خطة 3.2): قوائم القراءة وعمليات الكتابة (إنشاء الفاتورة وتعديلها وحذفها وإلغاؤها،
 * سداد رصيد المورد، مرتجع المشتريات، إعادة الطباعة). كانت عمليات الكتابة في [PosViewModel]؛ نُقلت حرفياً مع
 * [PurchaseOperations]. المستخدم الحالي وإعدادات التطبيق من [SessionState] و[SettingsState] المشتركَين.
 * إدارة بيانات المورد (إضافة/تعديل/حذف) بقيت مع [PartiesOperations] في [PosViewModel].
 */
class SuppliersViewModel(
    application: Application,
    private val repository: PosRepository,
    lookups: LookupRepository,
    sessionState: SessionState = SessionState(),
    settingsState: SettingsState =
        SettingsState(
            AppSettingsManager.getSettings(application),
            PrinterConfigManager.getSettings(application),
        ),
) : AndroidViewModel(application) {
    private val permissions = PermissionGate { sessionState.currentUser.value }

    val suppliers: StateFlow<List<Supplier>> =
        repository.allSuppliers.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS),
            emptyList(),
        )

    val purchaseInvoices: StateFlow<List<PurchaseInvoice>> =
        repository.allPurchaseInvoices.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS),
            emptyList(),
        )

    val cashTransactions: StateFlow<List<CashTransaction>> =
        repository.allCashTransactions.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS),
            emptyList(),
        )

    fun purchaseInvoicesForSupplier(supplierId: Long) = repository.getPurchaseInvoicesForSupplier(supplierId)

    suspend fun getPurchaseInvoiceById(id: Long): PurchaseInvoice? = repository.getPurchaseInvoiceById(id)

    // --- Purchases & Supply Invoices Management ---
    // المنطق كله في PurchaseOperations؛ هنا واجهة عامة ثابتة تفوّض إليه.
    private val purchases =
        PurchaseOperations(
            scope = viewModelScope,
            context = application,
            repository = repository,
            lookups = lookups,
            hasPurchasesPermission = { permissions.has(Permission.PURCHASES) },
            appSettings = { settingsState.appSettings.value },
            logFailure = ::logFailure,
            currentUserId = { sessionState.currentUser.value?.id },
        )

    val editingPurchaseInvoice: StateFlow<PurchaseInvoice?> = purchases.editingInvoice

    val editingPurchaseItems: StateFlow<List<PurchaseItem>> = purchases.editingItems

    fun getPurchaseInvoicesForSupplier(supplierId: Long): Flow<List<PurchaseInvoice>> = repository.getPurchaseInvoicesForSupplier(supplierId)

    fun getPurchaseItems(invoiceId: Long): Flow<List<PurchaseItem>> = repository.getPurchaseItemsForInvoice(invoiceId)

    fun createPurchaseInvoice(
        supplierId: Long,
        supplierName: String,
        items: List<PurchaseItem>,
        paidAmount: Long,
        paymentType: String,
        notes: String,
        onComplete: (Boolean, String) -> Unit = { _, _ -> },
    ) = purchases.createInvoice(supplierId, supplierName, items, paidAmount, paymentType, notes, onComplete)

    fun createPurchaseInvoice(
        supplierId: Long,
        supplierName: String,
        items: List<PurchaseItem>,
        paidAmount: Double,
        paymentType: String,
        notes: String,
        onComplete: (Boolean, String) -> Unit = { _, _ -> },
    ) = purchases.createInvoice(supplierId, supplierName, items, paidAmount, paymentType, notes, onComplete)

    fun paySupplierBalance(
        supplierId: Long,
        amount: Long,
        notes: String = "",
        onComplete: (Boolean, String) -> Unit = { _, _ -> },
    ) = purchases.paySupplierBalance(supplierId, amount, notes, onComplete)

    fun paySupplierBalance(
        supplierId: Long,
        amount: Double,
        notes: String = "",
        onComplete: (Boolean, String) -> Unit = { _, _ -> },
    ) = purchases.paySupplierBalance(supplierId, amount, notes, onComplete)

    fun deletePurchaseInvoice(
        invoiceId: Long,
        onComplete: (Boolean, String) -> Unit = { _, _ -> },
    ) = purchases.deleteInvoice(invoiceId, onComplete)

    fun loadPurchaseInvoiceForEdit(
        invoice: PurchaseInvoice,
        onLoaded: () -> Unit = {},
    ) = purchases.loadInvoiceForEdit(invoice, onLoaded)

    fun clearEditingPurchaseInvoice() = purchases.clearEditingInvoice()

    fun reprintPurchaseInvoice(
        invoice: PurchaseInvoice,
        onReady: (String) -> Unit,
    ) = purchases.reprintInvoice(invoice, onReady)

    fun loadPurchaseItemsSync(
        invoiceId: Long,
        onLoaded: (List<PurchaseItem>) -> Unit,
        onFailure: (String) -> Unit = {},
    ) = purchases.loadItemsSync(invoiceId, onLoaded, onFailure)

    fun loadPurchaseReturnsWithItems(
        invoiceId: Long,
        onLoaded: (List<PurchaseReturnWithItems>) -> Unit,
    ) = purchases.loadReturnsWithItems(invoiceId, onLoaded)

    fun loadPurchaseReturnQuantities(
        invoiceId: Long,
        onLoaded: (Map<Long, Long>) -> Unit,
    ) = purchases.loadReturnQuantities(invoiceId, onLoaded)

    fun cancelPurchaseInvoice(
        invoiceId: Long,
        reason: String,
        onResult: (Boolean, String) -> Unit = { _, _ -> },
    ) = purchases.cancelInvoice(invoiceId, reason, onResult)

    fun processPurchaseReturn(
        invoice: PurchaseInvoice,
        returnedQuantities: Map<Long, Long>,
        refundMethod: String,
        reason: String,
        onResult: (Boolean, String, Long) -> Unit = { _, _, _ -> },
    ) = purchases.processReturn(invoice, returnedQuantities, refundMethod, reason, onResult)
}
