package com.moamen.pos.ui.screens.pos

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.HeldInvoiceWithDetails
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.ui.components.ResponsiveDialog
import com.moamen.pos.ui.icons.Warning
import com.moamen.pos.ui.screens.PaymentSplitDialog
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.UiSpacing
import com.moamen.pos.ui.viewmodel.PaymentsViewModel
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.invoiceNumberLtr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

/** حوار الدفع المجزّأ والآجل، وحوار عدم وجود وردية. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosCheckoutDialogs(
    uiState: PosScreenState,
    currentOrderTotal: () -> Long,
    appSettings: AppSettings,
    selectedCustomer: Customer?,
    viewModel: PosViewModel,
    context: Context,
    scope: CoroutineScope,
    sheetState: SheetState,
    onNavigateToShifts: (() -> Unit)?,
) {
    // --- Payment Split Dialog ---
    if (uiState.showPaymentSplitDialog) {
        val orderTotal = currentOrderTotal()
        val creditEnabled = viewModel.features.isOn(FeatureId.CREDIT_SALES, appSettings)
        val canUseCredit = creditEnabled && selectedCustomer != null
        val paymentsViewModel: PaymentsViewModel = koinViewModel()
        val customTypes by paymentsViewModel.customTypes.collectAsStateWithLifecycle()

        PaymentSplitDialog(
            totalAmount = orderTotal,
            currencySymbol = appSettings.currencySymbol,
            allowSplit = appSettings.enableSplitPayment,
            allowCredit = canUseCredit,
            creditHint =
                if (creditEnabled && selectedCustomer == null) {
                    stringResource(
                        R.string.pos_payment_dialogs_host_1,
                    )
                } else {
                    null
                },
            defaultMethod = uiState.selectedPaymentMethod,
            customTypes = customTypes.filter { it.isActive },
            onDismiss = { uiState.showPaymentSplitDialog = false },
            onConfirm = { cash, card, qr, credit, custom ->
                uiState.showPaymentSplitDialog = false
                viewModel.checkout(
                    paymentMethod = uiState.selectedPaymentMethod,
                    cashPaid = cash,
                    cardPaid = card,
                    qrPaid = qr,
                    creditAmount = credit,
                    customerName = uiState.customerNameInput,
                    customerPhone = uiState.customerPhoneInput,
                    customerAddress = uiState.customerAddressInput,
                    customPayments = custom,
                    onFailure = { message ->
                        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                    },
                ) { order, _ ->
                    scope.launch {
                        if (sheetState.isVisible) sheetState.hide()
                        uiState.showCartSheet = false
                    }
                    Toast.makeText(context, "تم إتمام الفاتورة ${invoiceNumberLtr(order.orderNumber)} بنجاح!", Toast.LENGTH_LONG).show()
                }
            },
        )
    }

    if (uiState.showNoShiftDialog) {
        ResponsiveDialog(onDismissRequest = { uiState.showNoShiftDialog = false }) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(UiSpacing.medium)
                            .verticalScroll(rememberScrollState()),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = PosDanger)
                        Spacer(modifier = Modifier.width(UiSpacing.small))
                        Text(stringResource(R.string.pos_payment_dialogs_host_6), fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(UiSpacing.small))
                    Text(stringResource(R.string.pos_payment_dialogs_host_5))
                    Spacer(modifier = Modifier.height(UiSpacing.medium))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(UiSpacing.small),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = {
                                uiState.showNoShiftDialog = false
                                onNavigateToShifts?.invoke()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.pos_payment_dialogs_host_2), color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = { uiState.showNoShiftDialog = false }) {
                            Text(stringResource(R.string.common_cancel))
                        }
                    }
                }
            }
        }
    }
}

/** حوارات العميل والفواتير المعلقة وتفريغ السلة. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosCustomerHeldDialogs(
    uiState: PosScreenState,
    allCustomers: List<Customer>,
    selectedCustomer: Customer?,
    viewModel: PosViewModel,
    context: Context,
    cart: List<CartItem>,
    cartCount: Int,
    appSettings: AppSettings,
    scope: CoroutineScope,
    sheetState: SheetState,
    heldInvoices: List<HeldInvoiceWithDetails>,
) {
    if (uiState.showCustomerPickerSheet) {
        CustomerPickerModal(
            customers = allCustomers,
            selectedCustomer = selectedCustomer,
            onSelectCustomer = { cust ->
                viewModel.selectCustomer(cust)
                uiState.showCustomerPickerSheet = false
            },
            onAddNewCustomerClick = {
                uiState.showCustomerPickerSheet = false
                uiState.showQuickAddCustomerDialog = true
            },
            onDismiss = { uiState.showCustomerPickerSheet = false },
        )
    }

    if (uiState.showQuickAddCustomerDialog) {
        QuickAddCustomerDialog(
            onSave = { name, phone, address ->
                viewModel.createAndSaveCustomer(name, phone, address) { saved ->
                    viewModel.selectCustomer(saved)
                }
                uiState.showQuickAddCustomerDialog = false
                Toast.makeText(context, "تم حفظ وربط العميل $name بالفاتورة!", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { uiState.showQuickAddCustomerDialog = false },
        )
    }

    if (uiState.showHoldNoteDialog) {
        val itemsSubtotal = cart.sumOf { it.subtotal }
        HoldInvoiceNoteDialog(
            cartCount = cartCount,
            cartTotal = itemsSubtotal,
            currencySymbol = appSettings.currencySymbol,
            onConfirmHold = { note ->
                viewModel.holdCurrentCart(
                    referenceNote = note,
                    onSuccess = {
                        uiState.showHoldNoteDialog = false
                        scope.launch {
                            if (sheetState.isVisible) sheetState.hide()
                            uiState.showCartSheet = false
                        }
                        Toast.makeText(context, "تم تعليق الفاتورة بنجاح! جاهز لكتابة فاتورة جديدة.", Toast.LENGTH_LONG).show()
                    },
                    onFailure = { message ->
                        uiState.showHoldNoteDialog = false
                        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                    },
                )
            },
            onDismiss = { uiState.showHoldNoteDialog = false },
        )
    }

    if (uiState.showHeldInvoicesSheet) {
        HeldInvoicesModalSheet(
            heldInvoices = heldInvoices,
            currencySymbol = appSettings.currencySymbol,
            onRestore = { heldDetails ->
                viewModel.restoreHeldInvoice(heldDetails, autoHoldCurrentCartFirst = true) {
                    uiState.showHeldInvoicesSheet = false
                    uiState.showCartSheet = true
                    Toast.makeText(context, "تم استرجاع الفاتورة المعلقة بنجاح!", Toast.LENGTH_SHORT).show()
                }
            },
            onDelete = { heldId ->
                viewModel.deleteHeldInvoice(heldId)
                Toast.makeText(context, "تم حذف الفاتورة المعلقة", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { uiState.showHeldInvoicesSheet = false },
            showTableNumbers = viewModel.features.isVisible(FeatureId.TABLE_NUMBERS, appSettings),
        )
    }

    if (uiState.showTableMap && viewModel.features.isOn(FeatureId.TABLE_MAP, appSettings)) {
        TableMapDialog(
            viewModel = viewModel,
            heldInvoices = heldInvoices,
            currencySymbol = appSettings.currencySymbol,
            onOpenCart = { uiState.showCartSheet = true },
            onDismiss = { uiState.showTableMap = false },
        )
    }

    if (uiState.showClearCartConfirmation) {
        AlertDialog(
            onDismissRequest = { uiState.showClearCartConfirmation = false },
            title = { Text(stringResource(R.string.pos_payment_dialogs_host_3)) },
            text = { Text(stringResource(R.string.pos_payment_dialogs_host_4)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearCart()
                        uiState.showClearCartConfirmation = false
                    },
                ) { Text(stringResource(R.string.pos_cart_sheet_sections_2)) }
            },
            dismissButton = {
                TextButton(onClick = { uiState.showClearCartConfirmation = false }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }
}

/** حوارات شاشة نقطة البيع التي تُعرض بعد شيت السلة: الدفع والعملاء والفواتير المعلقة والسلة. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosPaymentDialogsHost(
    uiState: PosScreenState,
    currentOrderTotal: () -> Long,
    appSettings: AppSettings,
    selectedCustomer: Customer?,
    viewModel: PosViewModel,
    context: Context,
    scope: CoroutineScope,
    sheetState: SheetState,
    onNavigateToShifts: (() -> Unit)?,
    allCustomers: List<Customer>,
    cart: List<CartItem>,
    cartCount: Int,
    heldInvoices: List<HeldInvoiceWithDetails>,
) {
    PosCheckoutDialogs(
        uiState = uiState,
        currentOrderTotal = currentOrderTotal,
        appSettings = appSettings,
        selectedCustomer = selectedCustomer,
        viewModel = viewModel,
        context = context,
        scope = scope,
        sheetState = sheetState,
        onNavigateToShifts = onNavigateToShifts,
    )
    PosCustomerHeldDialogs(
        uiState = uiState,
        allCustomers = allCustomers,
        selectedCustomer = selectedCustomer,
        viewModel = viewModel,
        context = context,
        cart = cart,
        cartCount = cartCount,
        appSettings = appSettings,
        scope = scope,
        sheetState = sheetState,
        heldInvoices = heldInvoices,
    )
}
