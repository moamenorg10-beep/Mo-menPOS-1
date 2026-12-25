package com.moamen.pos.ui.screens.purchases

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.UnitConversion
import com.moamen.pos.domain.stock.UnitConversionCalculator
import com.moamen.pos.ui.components.SearchableDropdown
import com.moamen.pos.ui.icons.Add
import com.moamen.pos.ui.icons.QrCodeScanner
import com.moamen.pos.ui.isInvalidNumber
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.toInputDouble
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty
import com.moamen.pos.util.formatQty

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseAddItemCard(
    uiState: PurchasesScreenState,
    stockItems: List<StockItem>,
    addItemConversions: List<UnitConversion>,
    purchaseUnitConversionsEnabled: Boolean,
    context: android.content.Context,
    appSettings: AppSettings,
) {
    val selectedStockItemForAdd = uiState.selectedStockItemForAdd
    val selectedPurchaseUnit = uiState.selectedPurchaseUnit
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = PosPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.purchases_purchase_add_item_2),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { uiState.showBarcodeScannerForPurchase = true },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = PosPrimary),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(34.dp),
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            stringResource(R.string.common_clear),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    OutlinedButton(
                        onClick = { uiState.showQuickAddIngredientDialog = true },
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(34.dp),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            stringResource(R.string.purchases_purchase_add_item_1),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            SearchableDropdown(
                label = stringResource(R.string.purchases_purchase_add_item_7),
                options = stockItems,
                selectedOption = uiState.selectedStockItemForAdd,
                onOptionSelected = { ing ->
                    uiState.selectedStockItemForAdd = ing
                    uiState.selectedPurchaseUnit = null
                    uiState.itemCostInput = if (ing.costPerUnitMilli > 0) Money.formatCost(ing.costPerUnitMilli) else ""
                },
                optionToString = { "${it.name} (${it.unit}) - ${Money.format(Money.milliQirshToQirsh(it.costPerUnitMilli), true, appSettings.currencySymbol)}" },
                itemSecondaryText = { "${it.stockQuantity.formatQty(it.unit)} • ${Money.format(Money.milliQirshToQirsh(it.costPerUnitMilli), true, appSettings.currencySymbol)}" },
                placeholder = stringResource(R.string.purchases_purchase_add_item_4),
                searchPlaceholder = stringResource(R.string.purchases_purchase_add_item_8),
                modifier = Modifier.fillMaxWidth(),
            )

            val addItemForUnits = uiState.selectedStockItemForAdd
            if (purchaseUnitConversionsEnabled && addItemForUnits != null) {
                val activeConversions = addItemConversions.filter { it.isActive }
                if (activeConversions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    val baseUnitOption =
                        UnitConversion(
                            id = 0L,
                            stockItemId = addItemForUnits.id,
                            unitName = addItemForUnits.unit,
                            conversionFactor = 1000L,
                        )
                    SearchableDropdown(
                        label = stringResource(R.string.purchases_purchase_add_item_12),
                        options = listOf(baseUnitOption) + activeConversions,
                        selectedOption = uiState.selectedPurchaseUnit ?: baseUnitOption,
                        onOptionSelected = { chosenUnit ->
                            uiState.selectedPurchaseUnit = if (chosenUnit.id == 0L) null else chosenUnit
                            uiState.itemCostInput =
                                if (chosenUnit.id != 0L && chosenUnit.defaultPurchaseCost > 0L) {
                                    Money.toPounds(chosenUnit.defaultPurchaseCost).toString()
                                } else if (chosenUnit.id == 0L && addItemForUnits.costPerUnitMilli > 0) {
                                    Money.formatCost(addItemForUnits.costPerUnitMilli)
                                } else {
                                    ""
                                }
                        },
                        optionToString = {
                            if (it.id == 0L) {
                                "${it.unitName} (الوحدة الأساسية)"
                            } else {
                                "${it.unitName} = ${Qty.format(it.conversionFactor, addItemForUnits.unit)}"
                            }
                        },
                        placeholder = stringResource(R.string.purchases_purchase_add_item_5),
                        searchPlaceholder = stringResource(R.string.purchases_purchase_add_item_9),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = uiState.itemQuantityInput,
                    onValueChange = { uiState.itemQuantityInput = it },
                    label = {
                        Text(
                            stringResource(
                                R.string.purchases_purchase_add_item_6,
                                (
                                    selectedPurchaseUnit?.unitName ?: selectedStockItemForAdd?.unit ?: stringResource(
                                        R.string.purchases_purchase_add_item_11,
                                    )
                                ).toString(),
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )

                OutlinedTextField(
                    value = uiState.itemCostInput,
                    onValueChange = { uiState.itemCostInput = it },
                    label = {
                        Text(
                            stringResource(
                                R.string.purchases_purchase_add_item_10,
                                (
                                    selectedPurchaseUnit?.let {
                                        stringResource(
                                            R.string.purchases_purchase_add_item_13,
                                            it.unitName.toString(),
                                        )
                                    } ?: ""
                                ).toString(),
                                appSettings.currencySymbol.toString(),
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            PurchaseBatchFields(uiState)

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = {
                    val ing = uiState.selectedStockItemForAdd
                    if (uiState.itemQuantityInput.isInvalidNumber() || uiState.itemCostInput.toInputDouble() == null) {
                        Toast.makeText(context, R.string.input_invalid_number, Toast.LENGTH_LONG).show()
                        return@Button
                    }
                    val qty = uiState.itemQuantityInput.toInputDouble() ?: 0.0
                    val cost = uiState.itemCostInput.toInputDouble() ?: 0.0
                    val purchaseUnit = uiState.selectedPurchaseUnit
                    val batch = uiState.itemBatchInput.trim()
                    val expiry = normalizeExpiry(uiState.itemExpiryInput)
                    if (expiry == null) {
                        Toast.makeText(context, R.string.purchase_expiry_invalid, Toast.LENGTH_LONG).show()
                        return@Button
                    }
                    if (ing != null && qty > 0 && cost >= 0) {
                        if (purchaseUnitConversionsEnabled && purchaseUnit != null && purchaseUnit.conversionFactor > 0L) {
                            val converted =
                                UnitConversionCalculator.calculatePurchase(
                                    packageQty = Qty.fromDouble(qty),
                                    conversionFactor = purchaseUnit.conversionFactor,
                                    packageCostQirsh = Money.fromPounds(cost),
                                )
                            uiState.draftItems.add(
                                DraftPurchaseItem(
                                    ing,
                                    Qty.toDouble(converted.totalStockMilliUnits),
                                    Money.costToPounds(converted.baseUnitCostMilliQirsh),
                                    batch,
                                    expiry,
                                ),
                            )
                        } else {
                            uiState.draftItems.add(DraftPurchaseItem(ing, qty, cost, batch, expiry))
                        }
                        uiState.itemQuantityInput = ""
                        uiState.itemCostInput = ""
                        uiState.itemBatchInput = ""
                        uiState.itemExpiryInput = ""
                        uiState.selectedStockItemForAdd = null
                        uiState.selectedPurchaseUnit = null
                        Toast.makeText(context, "تمت إضافة ${ing.name} إلى الفاتورة", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "يرجى اختيار مادة وتحديد الكمية وسعر الوحدة", Toast.LENGTH_SHORT).show()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.fillMaxWidth().height(44.dp),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    stringResource(R.string.purchases_purchase_add_item_3),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
