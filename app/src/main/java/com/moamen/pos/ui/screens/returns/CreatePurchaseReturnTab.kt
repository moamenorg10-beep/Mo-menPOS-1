package com.moamen.pos.ui.screens.returns

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.DocumentNumbers
import com.moamen.pos.data.PurchaseReturnReport
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchaseItem
import com.moamen.pos.data.model.PurchasePaymentType
import com.moamen.pos.data.model.PurchaseReturnWithItems
import com.moamen.pos.ui.components.LazyKeys
import com.moamen.pos.ui.icons.Search
import com.moamen.pos.ui.screens.CancelInvoiceCardFrame
import com.moamen.pos.ui.screens.CancelStatusChip
import com.moamen.pos.ui.screens.INVOICE_FILTER_ACTIVE
import com.moamen.pos.ui.screens.INVOICE_FILTER_RETURNED
import com.moamen.pos.ui.screens.InvoicePreviewHost
import com.moamen.pos.ui.screens.InvoiceStatusFilterChips
import com.moamen.pos.ui.screens.barcode.InvoiceScanButton
import com.moamen.pos.ui.screens.rememberInvoicePreviewState
import com.moamen.pos.ui.screens.showPurchase
import com.moamen.pos.ui.theme.Orange600
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.theme.Rose600
import com.moamen.pos.ui.toInputDouble
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.SuppliersViewModel
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.AppSettingsManager
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty
import com.moamen.pos.util.asLtr
import com.moamen.pos.util.formatQty
import com.moamen.pos.util.invoiceNumberLtr
import org.koin.androidx.compose.koinViewModel
import java.util.Date
import java.util.Locale

@Composable
fun CreatePurchaseReturnTab(
    viewModel: PosViewModel,
    purchaseInvoices: List<PurchaseInvoice>,
    currency: String,
) {
    val suppliersViewModel: SuppliersViewModel = koinViewModel()
    val context = LocalContext.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    // نفس فلاتر صفحة الإلغاء: قابلة للإرجاع (الافتراضي) / الكل / مرتجعة
    var selectedFilter by rememberSaveable { mutableStateOf(INVOICE_FILTER_ACTIVE) }
    val invoicePreview = rememberInvoicePreviewState()
    val sdf = remember { AppDateFormatter("yyyy/MM/dd HH:mm", Locale.forLanguageTag("ar")) }
    var selectedInvoice by remember { mutableStateOf<PurchaseInvoice?>(null) }
    var invoiceItems by remember { mutableStateOf<List<PurchaseItem>>(emptyList()) }
    var isLoadingInvoiceItems by rememberSaveable { mutableStateOf(false) }
    var invoiceItemsLoadError by remember { mutableStateOf<String?>(null) }
    val returnQuantities = remember { mutableStateMapOf<Long, Double>() }
    var previouslyReturned by remember { mutableStateOf<Map<Long, Long>>(emptyMap()) }
    var refundMethod by rememberSaveable { mutableStateOf("CASH") }
    var reason by rememberSaveable { mutableStateOf("") }
    var showConfirmation by rememberSaveable { mutableStateOf(false) }
    var processing by rememberSaveable { mutableStateOf(false) }
    // إيصال المرتجع اللي لسه متسأل عن طباعته (المرحلة 8)
    var printPrompt by remember { mutableStateOf<PurchaseReturnWithItems?>(null) }

    val filteredInvoices =
        purchaseInvoices.filter { invoice ->
            val query = searchQuery.trim()
            val matchesQuery =
                query.isBlank() || DocumentNumbers.matches(invoice.invoiceNumber, query) ||
                    invoice.supplierName.contains(query, true) || invoice.notes.contains(query, true)
            val matchesFilter =
                when (selectedFilter) {
                    INVOICE_FILTER_ACTIVE -> !PurchaseReturnReport.isCancelled(invoice)
                    INVOICE_FILTER_RETURNED -> PurchaseReturnReport.hasReturns(invoice)
                    else -> true
                }
            matchesQuery && matchesFilter
        }

    fun selectInvoice(invoice: PurchaseInvoice) {
        selectedInvoice = invoice
        invoiceItems = emptyList()
        isLoadingInvoiceItems = true
        invoiceItemsLoadError = null
        returnQuantities.clear()
        previouslyReturned = emptyMap()
        suppliersViewModel.loadPurchaseItemsSync(
            invoice.id,
            onLoaded = {
                invoiceItems = it
                isLoadingInvoiceItems = false
            },
            onFailure = {
                invoiceItemsLoadError = it
                isLoadingInvoiceItems = false
            },
        )
        suppliersViewModel.loadPurchaseReturnQuantities(invoice.id) { previouslyReturned = it }
    }

    fun maxReturnQuantity(item: PurchaseItem): Double {
        val sameStockRows = invoiceItems.filter { it.stockItemId == item.stockItemId }
        val totalPurchased = sameStockRows.sumOf { it.quantity }
        val alreadyReturned = previouslyReturned[item.stockItemId] ?: 0L
        val totalRemainingMilli = (totalPurchased - alreadyReturned).coerceAtLeast(0L)
        val selectedOnOtherRowsMilli =
            sameStockRows
                .filter { it.id != item.id }
                .sumOf { Qty.fromDouble(returnQuantities[it.id] ?: 0.0) }
        val availableMilli = (totalRemainingMilli - selectedOnOtherRowsMilli).coerceAtLeast(0L)
        val maxForThisRowMilli = minOf(item.quantity, availableMilli)
        return Qty.toDouble(maxForThisRowMilli)
    }

    val refundTotal =
        invoiceItems.sumOf { item ->
            val qtyMilli = Qty.fromDouble(returnQuantities[item.id] ?: 0.0)
            Money.costForQty(qtyMilli, item.unitCostMilli)
        }

    val invoiceForReturn = selectedInvoice
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (invoiceForReturn == null) {
            item {
                Column {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth().testTag("purchase_return_search"),
                        placeholder = { Text(stringResource(R.string.common_24), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = stringResource(R.string.returns_create_purchase_3),
                                tint = Color.Gray,
                            )
                        },
                        trailingIcon = {
                            InvoiceScanButton(onScanned = { searchQuery = it }, testTag = "purchase_return_scan_button")
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    // نفس فلاتر صفحة الإلغاء
                    InvoiceStatusFilterChips(
                        selectedFilter = selectedFilter,
                        onFilterSelected = { selectedFilter = it },
                        activeLabel = stringResource(R.string.returns_create_purchase_1),
                        doneLabel = stringResource(R.string.common_5),
                        accent = Rose600,
                        doneKey = INVOICE_FILTER_RETURNED,
                    )
                }
            }
            if (filteredInvoices.isEmpty()) {
                item { Text(stringResource(R.string.cancel_invoice_dialog_7), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else {
                items(filteredInvoices, key = { LazyKeys.purchase(it.id) }) { invoice ->
                    ReturnPurchaseInvoiceCard(
                        invoice = invoice,
                        currency = currency,
                        dateText = sdf.format(Date(invoice.createdAt)),
                        onPreviewClick = { invoicePreview.showPurchase(suppliersViewModel, invoice) },
                        onReturnClick = { selectInvoice(invoice) },
                    )
                }
            }
        } else {
            val invoice = invoiceForReturn
            item {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable { invoicePreview.showPurchase(suppliersViewModel, invoice) },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.common_13, invoiceNumberLtr(invoice.invoiceNumber).toString()),
                            fontWeight = FontWeight.Bold,
                            color = PosPrimary,
                        )
                        Text(
                            stringResource(R.string.common_4, invoice.supplierName.toString()),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = {
                        selectedInvoice = null
                        invoiceItems = emptyList()
                        isLoadingInvoiceItems = false
                        invoiceItemsLoadError = null
                        returnQuantities.clear()
                    }) { Text(stringResource(R.string.common_27), maxLines = 1, softWrap = false) }
                }
            }
            if (isLoadingInvoiceItems) {
                item { Text(stringResource(R.string.returns_create_purchase_8), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else if (invoiceItemsLoadError != null) {
                item {
                    Text(
                        invoiceItemsLoadError.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            } else if (invoiceItems.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.returns_create_purchase_14),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                items(invoiceItems, key = { LazyKeys.purchaseItem(it.id) }) { item ->
                    val maxQty = maxReturnQuantity(item)
                    val selectedQty = returnQuantities[item.id] ?: 0.0
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.itemName, fontWeight = FontWeight.Bold)
                                Text(
                                    stringResource(
                                        R.string.returns_create_purchase_2,
                                        item.quantity.formatQty().toString(),
                                        item.unit.toString(),
                                        maxQty.formatQty().toString(),
                                    ),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    stringResource(
                                        R.string.returns_create_purchase_6,
                                        Money.formatCost(item.unitCostMilli).toString(),
                                        currency.toString(),
                                    ),
                                    fontSize = 11.sp,
                                )
                            }
                            OutlinedTextField(
                                value = if (selectedQty == 0.0) "" else formatReturnQuantity(selectedQty),
                                onValueChange = { input ->
                                    if (input.isBlank()) {
                                        returnQuantities.remove(item.id)
                                    } else {
                                        val value = input.toInputDouble()
                                        if (value != null && value.isFinite() && value >= 0.0) {
                                            returnQuantities[item.id] = value.coerceAtMost(maxReturnQuantity(item))
                                        }
                                    }
                                },
                                label = { Text(stringResource(R.string.recipe_engine_screen_4)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.width(104.dp),
                            )
                        }
                    }
                }
            }
            item {
                Text(stringResource(R.string.returns_create_purchase_13), fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = refundMethod == "CASH",
                        onClick = { refundMethod = "CASH" },
                        label = { Text(stringResource(R.string.returns_create_purchase_10)) },
                    )
                    FilterChip(
                        selected = refundMethod != "CASH",
                        onClick = { refundMethod = "SUPPLIER_BALANCE" },
                        label = { Text(stringResource(R.string.returns_create_purchase_9)) },
                    )
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text(stringResource(R.string.returns_create_purchase_11)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.returns_create_purchase_15),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Text("${Money.format(refundTotal)} $currency", fontWeight = FontWeight.ExtraBold, color = PosDanger)
                    }
                }
                Button(
                    onClick = { showConfirmation = true },
                    enabled = refundTotal > 0L && !processing && invoiceItems.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp).testTag("btn_process_purchase_return"),
                    colors = ButtonDefaults.buttonColors(containerColor = PosDanger),
                ) {
                    Text(stringResource(R.string.returns_create_purchase_7), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    val invoiceForConfirmation = selectedInvoice
    if (showConfirmation && invoiceForConfirmation != null) {
        val invoice = invoiceForConfirmation
        AlertDialog(
            onDismissRequest = { showConfirmation = false },
            title = { Text(stringResource(R.string.returns_create_purchase_5)) },
            text = { Text(stringResource(R.string.returns_create_purchase_12, Money.format(refundTotal).toString(), currency.toString())) },
            confirmButton = {
                Button(onClick = {
                    showConfirmation = false
                    processing = true
                    val selected =
                        returnQuantities
                            .filterValues { it > 0.0 }
                            .mapValues { (_, qty) -> Qty.fromDouble(qty) }
                    suppliersViewModel.processPurchaseReturn(
                        invoice = invoice,
                        returnedQuantities = selected,
                        refundMethod = refundMethod,
                        reason = reason.ifBlank { "مرتجع مورد" },
                    ) { success, message, amount ->
                        processing = false
                        Toast.makeText(context, if (success) "$message (${Money.format(amount)} $currency)" else message, Toast.LENGTH_LONG).show()
                        if (success) {
                            if (AppSettingsManager.isWarehousePrintingEnabled(context)) {
                                suppliersViewModel.loadPurchaseReturnsWithItems(invoice.id) { printPrompt = it.firstOrNull() }
                            }
                            selectedInvoice = null
                            invoiceItems = emptyList()
                            returnQuantities.clear()
                            previouslyReturned = emptyMap()
                            reason = ""
                        }
                    }
                }) { Text(stringResource(R.string.cash_drawer_screen_2)) }
            },
            dismissButton = { TextButton(onClick = { showConfirmation = false }) { Text(stringResource(R.string.common_back)) } },
        )
    }

    printPrompt?.let { returned ->
        PurchaseReturnPrintPrompt(returned = returned, currency = currency, onDismiss = { printPrompt = null })
    }

    InvoicePreviewHost(state = invoicePreview, viewModel = viewModel)
}

/** بطاقة فاتورة توريد في صفحة الإرجاع: نفس تصميم بطاقات صفحة الإلغاء (الضغط = معاينة، الزر = بدء المرتجع). */
@Composable
internal fun ReturnPurchaseInvoiceCard(
    invoice: PurchaseInvoice,
    currency: String,
    dateText: String,
    onPreviewClick: () -> Unit,
    onReturnClick: () -> Unit,
) {
    val isCancelled = PurchaseReturnReport.isCancelled(invoice)
    val hasReturns = PurchaseReturnReport.hasReturns(invoice)
    val paymentTypeLabel =
        when (invoice.paymentType) {
            PurchasePaymentType.CREDIT -> stringResource(R.string.common_credit)
            PurchasePaymentType.BANK -> stringResource(R.string.common_25)
            else -> stringResource(R.string.common_cash)
        }

    CancelInvoiceCardFrame(isCancelled = isCancelled, onClick = onPreviewClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.common_13, invoiceNumberLtr(invoice.invoiceNumber).toString()),
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = if (isCancelled) PosDanger else PosPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            CancelStatusChip(
                label =
                    when {
                        isCancelled -> stringResource(R.string.common_2)
                        hasReturns -> stringResource(R.string.returns_create_purchase_4)
                        else -> stringResource(R.string.common_33)
                    },
                color =
                    when {
                        isCancelled -> PosDanger
                        hasReturns -> Orange600
                        else -> PosSuccess
                    },
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = stringResource(R.string.common_10, invoice.supplierName.toString(), dateText.asLtr().toString()),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text =
                stringResource(
                    R.string.cancel_invoice_cards_2,
                    paymentTypeLabel.toString(),
                    Money.format(invoice.paidAmount).toString(),
                    currency.toString(),
                ),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(modifier = Modifier.height(10.dp))

        ReturnCardFooter(
            amountText = "${Money.format(invoice.totalAmount)} $currency",
            isCancelled = isCancelled,
            canReturn = !isCancelled,
            stateLabel = stringResource(R.string.common_2),
            previewTag = "preview_purchase_return_${invoice.id}",
            returnTag = "select_purchase_return_${invoice.id}",
            onPreviewClick = onPreviewClick,
            onReturnClick = onReturnClick,
        )
    }
}
