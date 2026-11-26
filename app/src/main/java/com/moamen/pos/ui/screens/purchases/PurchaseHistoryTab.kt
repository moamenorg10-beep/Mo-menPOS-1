package com.moamen.pos.ui.screens.purchases

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.DocumentNumbers
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.ui.components.LazyKeys
import com.moamen.pos.ui.icons.Close
import com.moamen.pos.ui.icons.ReceiptLong
import com.moamen.pos.ui.icons.Search
import com.moamen.pos.ui.screens.barcode.InvoiceScanButton
import com.moamen.pos.ui.viewmodel.SuppliersViewModel
import com.moamen.pos.util.AppSettings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseHistoryTab(
    uiState: PurchasesScreenState,
    viewModel: SuppliersViewModel,
    purchaseInvoices: List<PurchaseInvoice>,
    appSettings: AppSettings,
) {
    // Tab 2: Purchase Invoices History
    var historySearchQuery by rememberSaveable { mutableStateOf("") }
    val filteredInvoices =
        remember(purchaseInvoices, historySearchQuery) {
            if (historySearchQuery.isBlank()) {
                purchaseInvoices
            } else {
                purchaseInvoices.filter {
                    DocumentNumbers.matches(it.invoiceNumber, historySearchQuery) ||
                        it.supplierName.contains(historySearchQuery, ignoreCase = true) ||
                        it.notes.contains(historySearchQuery, ignoreCase = true)
                }
            }
        }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        OutlinedTextField(
            value = historySearchQuery,
            onValueChange = { historySearchQuery = it },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
            placeholder = { Text(stringResource(R.string.purchases_purchase_history_tab_1), fontSize = 12.sp) },
            leadingIcon = {
                Icon(Icons.Default.Search, contentDescription = stringResource(R.string.common_search), modifier = Modifier.size(18.dp))
            },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (historySearchQuery.isNotEmpty()) {
                        IconButton(onClick = { historySearchQuery = "" }) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = stringResource(R.string.common_clear),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    InvoiceScanButton(onScanned = { historySearchQuery = it }, testTag = "purchase_history_scan_button")
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
        )

        if (filteredInvoices.isEmpty()) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(56.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        if (historySearchQuery.isBlank()) {
                            stringResource(R.string.purchases_purchase_history_tab_3)
                        } else {
                            stringResource(R.string.purchases_purchase_history_tab_2)
                        },
                        color = Color.Gray,
                        fontSize = 13.sp,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
            ) {
                items(filteredInvoices, key = { LazyKeys.purchase(it.id) }) { inv ->
                    PurchaseInvoiceCard(
                        invoice = inv,
                        currencySymbol = appSettings.currencySymbol,
                        onClick = {
                            viewModel.reprintPurchaseInvoice(inv) { receiptText ->
                                uiState.receiptToView = receiptText
                            }
                        },
                    )
                }
            }
        }
    }
}
