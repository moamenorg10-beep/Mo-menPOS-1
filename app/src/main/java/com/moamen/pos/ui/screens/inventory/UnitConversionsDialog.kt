package com.moamen.pos.ui.screens.inventory

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.model.Ingredient
import com.moamen.pos.data.model.UnitConversion
import com.moamen.pos.ui.icons.Delete
import com.moamen.pos.ui.screens.barcode.BarcodeInputField
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.viewmodel.InventoryViewModel
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty

@Composable
fun UnitConversionsDialog(
    ingredient: Ingredient,
    viewModel: InventoryViewModel,
    currencySymbol: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val conversionsFlow = remember(ingredient.id) { viewModel.getUnitConversions(ingredient.id) }
    val conversions by conversionsFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    var editingId by rememberSaveable { mutableLongStateOf(0L) }
    var nameText by rememberSaveable { mutableStateOf("") }
    var factorText by rememberSaveable { mutableStateOf("") }
    var barcodeText by rememberSaveable { mutableStateOf("") }
    var costText by rememberSaveable { mutableStateOf("") }
    var saleText by rememberSaveable { mutableStateOf("") }

    fun resetForm() {
        editingId = 0L
        nameText = ""
        factorText = ""
        barcodeText = ""
        costText = ""
        saleText = ""
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier =
                    Modifier
                        .fillMaxWidth(0.95f)
                        .widthIn(max = 540.dp)
                        .heightIn(max = 640.dp)
                        .padding(horizontal = 16.dp, vertical = 24.dp)
                        .imePadding(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.inventory_unit_conversions_11, ingredient.name.toString()),
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.inventory_unit_conversions_3, ingredient.unit.toString()),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    LazyColumn(
                        modifier = Modifier.heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(conversions, key = { it.id }) { conv ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${conv.unitName} = ${Qty.format(conv.conversionFactor, ingredient.unit)}",
                                    fontSize = 13.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = {
                                    editingId = conv.id
                                    nameText = conv.unitName
                                    factorText = Qty.toDouble(conv.conversionFactor).toString()
                                    barcodeText = conv.barcode.orEmpty()
                                    costText = if (conv.defaultPurchaseCost > 0L) Money.toPounds(conv.defaultPurchaseCost).toString() else ""
                                    saleText = if (conv.defaultSalePrice > 0L) Money.toPounds(conv.defaultSalePrice).toString() else ""
                                }) {
                                    Text(stringResource(R.string.common_edit), fontSize = 12.sp)
                                }
                                IconButton(
                                    onClick = {
                                        viewModel.deleteUnitConversion(conv.id) { ok ->
                                            if (!ok) Toast.makeText(context, "تعذر حذف الوحدة", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = stringResource(R.string.common_delete),
                                        tint = PosDanger,
                                    )
                                }
                            }
                        }
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text =
                                        if (editingId == 0L) {
                                            stringResource(
                                                R.string.inventory_unit_conversions_1,
                                            )
                                        } else {
                                            stringResource(R.string.inventory_unit_conversions_5)
                                        },
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                )
                                OutlinedTextField(
                                    value = nameText,
                                    onValueChange = { nameText = it },
                                    label = { Text(stringResource(R.string.inventory_unit_conversions_2)) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedTextField(
                                    value = factorText,
                                    onValueChange = { factorText = it },
                                    label = { Text(stringResource(R.string.inventory_unit_conversions_10)) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                BarcodeInputField(
                                    value = barcodeText,
                                    onValueChange = { barcodeText = it },
                                    label = stringResource(R.string.inventory_unit_conversions_4),
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "unit_conversion_barcode_input",
                                    onGenerate = { viewModel.generateStockBarcode { barcodeText = it } },
                                )
                                OutlinedTextField(
                                    value = costText,
                                    onValueChange = { costText = it },
                                    label = { Text(stringResource(R.string.inventory_unit_conversions_9, currencySymbol.toString())) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedTextField(
                                    value = saleText,
                                    onValueChange = { saleText = it },
                                    label = { Text(stringResource(R.string.inventory_unit_conversions_8, currencySymbol.toString())) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                viewModel.saveUnitConversion(
                                    UnitConversion(
                                        id = editingId,
                                        stockItemId = ingredient.id,
                                        unitName = nameText,
                                        conversionFactor = Qty.fromString(factorText),
                                        barcode = barcodeText,
                                        defaultSalePrice = Money.fromPounds(saleText),
                                        defaultPurchaseCost = Money.fromPounds(costText),
                                        isActive = true,
                                    ),
                                ) { ok, msg ->
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    if (ok) resetForm()
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                if (editingId == 0L) {
                                    stringResource(
                                        R.string.inventory_unit_conversions_7,
                                    )
                                } else {
                                    stringResource(R.string.inventory_unit_conversions_6)
                                },
                            )
                        }
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.common_close))
                        }
                    }
                }
            }
        }
    }
}
