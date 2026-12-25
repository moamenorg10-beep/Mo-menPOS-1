package com.moamen.pos.ui.screens.purchases

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchaseItem
import com.moamen.pos.data.model.PurchasePaymentType
import com.moamen.pos.ui.icons.CheckCircle
import com.moamen.pos.ui.isInvalidNumber
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.toInputDouble
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.SuppliersViewModel
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseSummaryCard(
    uiState: PurchasesScreenState,
    viewModel: PosViewModel,
    editingPurchaseInvoice: PurchaseInvoice?,
    invoiceSubtotal: Double,
    context: android.content.Context,
) {
    val suppliersViewModel: SuppliersViewModel = koinViewModel()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = stringResource(R.string.purchases_purchase_summary_1),
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    Triple(PurchasePaymentType.CASH, stringResource(R.string.purchases_purchase_summary_11), PosSuccess),
                    Triple(PurchasePaymentType.CREDIT, stringResource(R.string.purchases_purchase_summary_2), PosDanger),
                    Triple(PurchasePaymentType.BANK, stringResource(R.string.purchases_purchase_summary_5), PosPrimary),
                ).forEach { (typeKey, label, color) ->
                    val isSelected = uiState.selectedPaymentType == typeKey
                    FilterChip(
                        selected = isSelected,
                        onClick = { uiState.selectedPaymentType = typeKey },
                        label = { Text(label, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        colors =
                            FilterChipDefaults.filterChipColors(
                                selectedContainerColor = color.copy(alpha = 0.15f),
                                selectedLabelColor = color,
                            ),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = uiState.paidAmountInput,
                    onValueChange = { uiState.paidAmountInput = it },
                    label = {
                        Text(
                            stringResource(R.string.customers_customer_debt_1, appSettings.currencySymbol.toString()),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )

                val paidNum = uiState.paidAmountInput.toInputDouble() ?: 0.0
                val remainingDebt = (invoiceSubtotal - paidNum).coerceAtLeast(0.0)

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (remainingDebt > 0) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f) else PosSuccess.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, if (remainingDebt > 0) MaterialTheme.colorScheme.error else PosSuccess),
                    modifier = Modifier.weight(1f),
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            if (remainingDebt > 0) {
                                stringResource(
                                    R.string.purchases_purchase_summary_4,
                                )
                            } else {
                                stringResource(R.string.purchases_purchase_summary_9)
                            },
                            fontSize = 10.sp,
                            color = if (remainingDebt > 0) MaterialTheme.colorScheme.error else PosSuccess,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "${Money.format(remainingDebt)} ${appSettings.currencySymbol}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = if (remainingDebt > 0) MaterialTheme.colorScheme.error else PosSuccess,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = uiState.notesInput,
                onValueChange = { uiState.notesInput = it },
                label = { Text(stringResource(R.string.purchases_purchase_summary_10), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(10.dp))

            // Summary
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.purchases_purchase_summary_3),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Text(
                    "${Money.format(invoiceSubtotal)} ${appSettings.currencySymbol}",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    color = PosPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = {
                    if (uiState.purchaseSaveInProgress) return@Button
                    val supp = uiState.selectedSupplier
                    if (supp == null) {
                        Toast.makeText(context, "يرجى تحديد المورد أولاً!", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    if (uiState.draftItems.isEmpty()) {
                        Toast.makeText(context, "يرجى إضافة صنف واحد على الأقل!", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    if (uiState.paidAmountInput.isInvalidNumber()) {
                        Toast.makeText(context, R.string.input_invalid_number, Toast.LENGTH_LONG).show()
                        return@Button
                    }
                    val paid = uiState.paidAmountInput.toInputDouble() ?: 0.0

                    val purchaseItems =
                        uiState.draftItems.map { draft ->
                            PurchaseItem(
                                purchaseInvoiceId = 0,
                                stockItemId = draft.stockItem.id,
                                itemName = draft.stockItem.name,
                                unit = draft.stockItem.unit,
                                quantity = Qty.fromDouble(draft.quantity),
                                unitCostMilli = Money.costFromPounds(draft.unitCost),
                                totalCost = Money.fromPounds(draft.totalCost),
                                batchNumber = draft.batchNumber,
                                expiryDate = draft.expiryDate,
                            )
                        }

                    uiState.purchaseSaveInProgress = true
                    suppliersViewModel.createPurchaseInvoice(
                        supplierId = supp.id,
                        supplierName = supp.name,
                        items = purchaseItems,
                        paidAmount = Money.fromPounds(paid),
                        paymentType = uiState.selectedPaymentType,
                        notes = uiState.notesInput,
                    ) { success, msg ->
                        uiState.purchaseSaveInProgress = false
                        if (success) {
                            uiState.draftItems.clear()
                            uiState.notesInput = ""
                            uiState.paidAmountInput = ""
                            uiState.selectedSupplier = null
                            suppliersViewModel.clearEditingPurchaseInvoice()
                            uiState.selectedTabIndex = 1 // Switch to history tab
                        }
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                },
                enabled = uiState.draftItems.isNotEmpty() && uiState.selectedSupplier != null && !uiState.purchaseSaveInProgress,
                colors = ButtonDefaults.buttonColors(containerColor = PosSuccess),
                shape = RoundedCornerShape(10.dp),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(50.dp),
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    if (uiState.purchaseSaveInProgress) {
                        stringResource(R.string.purchases_purchase_summary_6)
                    } else if (editingPurchaseInvoice == null) {
                        stringResource(R.string.purchases_purchase_summary_8)
                    } else {
                        stringResource(R.string.purchases_purchase_summary_7)
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
