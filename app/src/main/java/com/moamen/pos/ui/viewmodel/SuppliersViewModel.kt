package com.moamen.pos.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moamen.pos.data.model.CashTransaction
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.data.repository.PosRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

private const val WHILE_SUBSCRIBED_TIMEOUT_MILLIS = 5_000L

class SuppliersViewModel(
    private val repository: PosRepository,
) : ViewModel() {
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
}
