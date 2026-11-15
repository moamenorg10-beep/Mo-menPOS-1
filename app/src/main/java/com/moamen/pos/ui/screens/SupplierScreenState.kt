package com.moamen.pos.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.ui.viewmodel.SuppliersViewModel
import org.koin.androidx.compose.koinViewModel

@Composable
fun rememberSupplierPurchaseInvoices(): List<PurchaseInvoice> {
    val viewModel: SuppliersViewModel = koinViewModel()
    val invoices by viewModel.purchaseInvoices.collectAsStateWithLifecycle()
    return invoices
}
