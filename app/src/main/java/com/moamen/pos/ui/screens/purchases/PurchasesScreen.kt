package com.moamen.pos.ui.screens.purchases

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.model.PurchasePaymentType
import com.moamen.pos.data.model.UnitConversion
import com.moamen.pos.ui.icons.AddShoppingCart
import com.moamen.pos.ui.icons.ArrowBack
import com.moamen.pos.ui.icons.History
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.viewmodel.InventoryViewModel
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.ProductsViewModel
import com.moamen.pos.ui.viewmodel.SuppliersViewModel
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty
import com.moamen.pos.util.invoiceNumberLtr
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchasesScreen(
    viewModel: PosViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val inventoryViewModel: InventoryViewModel = koinViewModel()
    val productsViewModel: ProductsViewModel = koinViewModel()
    val suppliersViewModel: SuppliersViewModel = koinViewModel()
    val stockItems by inventoryViewModel.stockItems.collectAsStateWithLifecycle()
    val productViews by productsViewModel.productViews.collectAsStateWithLifecycle()
    val suppliers by suppliersViewModel.suppliers.collectAsStateWithLifecycle()
    val purchaseInvoices by suppliersViewModel.purchaseInvoices.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val editingPurchaseInvoice by suppliersViewModel.editingPurchaseInvoice.collectAsStateWithLifecycle()
    val editingPurchaseItems by suppliersViewModel.editingPurchaseItems.collectAsStateWithLifecycle()

    val uiState = remember { PurchasesScreenState() }

    // Draft Purchase Invoice state

    // Add item form state
    val purchaseUnitConversionsEnabled = appSettings.enableUnitConversion && appSettings.enablePurchaseUnitConversion
    val addItemConversionsFlow =
        remember(uiState.selectedStockItemForAdd?.id) {
            val addItemId = uiState.selectedStockItemForAdd?.id
            if (addItemId == null) {
                kotlinx.coroutines.flow.flowOf(emptyList<UnitConversion>())
            } else {
                inventoryViewModel.getUnitConversions(addItemId)
            }
        }
    val addItemConversions by addItemConversionsFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    // Modals

    // Supplier Dropdown menu expanded

    val invoiceSubtotal = uiState.draftItems.sumOf { it.totalCost }

    LaunchedEffect(editingPurchaseInvoice?.id, editingPurchaseItems, stockItems, suppliers) {
        val invoice = editingPurchaseInvoice ?: return@LaunchedEffect
        if (editingPurchaseItems.isEmpty()) return@LaunchedEffect
        uiState.selectedSupplier = suppliers.firstOrNull { it.id == invoice.supplierId }
        uiState.draftItems.clear()
        uiState.draftItems.addAll(
            editingPurchaseItems.mapNotNull { item ->
                stockItems.firstOrNull { it.id == item.stockItemId }?.let { stockItem ->
                    DraftPurchaseItem(stockItem, Qty.toDouble(item.quantity), Money.costToPounds(item.unitCostMilli), item.batchNumber, item.expiryDate)
                }
            },
        )
        uiState.selectedPaymentType = invoice.paymentType
        uiState.paidAmountInput = Money.toPounds(invoice.paidAmount).toString()
        uiState.notesInput = invoice.notes
        uiState.selectedTabIndex = 0
    }

    // Auto-fill paid amount when payment type is CASH and total changes
    LaunchedEffect(invoiceSubtotal, uiState.selectedPaymentType, editingPurchaseInvoice?.id) {
        if (editingPurchaseInvoice != null) return@LaunchedEffect
        if (uiState.selectedPaymentType == PurchasePaymentType.CASH || uiState.selectedPaymentType == PurchasePaymentType.BANK) {
            uiState.paidAmountInput = if (invoiceSubtotal > 0) invoiceSubtotal.toString() else ""
        } else if (uiState.selectedPaymentType == PurchasePaymentType.CREDIT) {
            uiState.paidAmountInput = "0"
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.purchases_screen_1),
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 18.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("purchases_back_button")) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.common_back),
                            tint = Color.White,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PosPrimary),
            )
        },
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
        ) {
            editingPurchaseInvoice?.let { invoice ->
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.tertiaryContainer)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        stringResource(R.string.purchases_screen_2, invoiceNumberLtr(invoice.invoiceNumber).toString()),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = {
                        suppliersViewModel.clearEditingPurchaseInvoice()
                        uiState.draftItems.clear()
                        uiState.selectedSupplier = null
                        uiState.notesInput = ""
                        uiState.paidAmountInput = ""
                    }) {
                        Text(stringResource(R.string.pos_cart_sheet_sections_1))
                    }
                }
            }

            TabRow(
                selectedTabIndex = uiState.selectedTabIndex,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = PosPrimary,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[uiState.selectedTabIndex]),
                        color = PosPrimary,
                    )
                },
            ) {
                Tab(
                    selected = uiState.selectedTabIndex == 0,
                    onClick = { uiState.selectedTabIndex = 0 },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                stringResource(R.string.purchases_screen_4),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                )
                Tab(
                    selected = uiState.selectedTabIndex == 1,
                    onClick = { uiState.selectedTabIndex = 1 },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                stringResource(R.string.purchases_screen_3, purchaseInvoices.size),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                )
            }

            if (uiState.selectedTabIndex == 0) {
                NewPurchaseTab(uiState = uiState, suppliers = suppliers, stockItems = stockItems, addItemConversions = addItemConversions, purchaseUnitConversionsEnabled = purchaseUnitConversionsEnabled, context = context, viewModel = viewModel, editingPurchaseInvoice = editingPurchaseInvoice, invoiceSubtotal = invoiceSubtotal)
            } else {
                PurchaseHistoryTab(uiState = uiState, viewModel = suppliersViewModel, purchaseInvoices = purchaseInvoices, appSettings = appSettings)
            }
        }
    }

    PurchasesDialogs(
        uiState = uiState,
        inventoryViewModel = inventoryViewModel,
        suppliersViewModel = suppliersViewModel,
        stockItems = stockItems,
        productViews = productViews,
        context = context,
        purchaseUnitConversionsEnabled = purchaseUnitConversionsEnabled,
    )
}
