package com.moamen.pos.ui.screens.products

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.moamen.pos.R
import com.moamen.pos.ui.screens.barcode.BarcodeInputField

@Composable
internal fun ProductVariantDraftCard(
    title: String,
    row: VariantEditorValues,
    onRowChange: (VariantEditorValues) -> Unit,
    onGenerateBarcode: () -> String,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, fontWeight = FontWeight.Bold)
            BarcodeInputField(
                value = row.barcode,
                onValueChange = { onRowChange(row.copy(barcode = it)) },
                label = stringResource(R.string.products_add_edit_product_13),
                modifier = Modifier.fillMaxWidth(),
                testTag = "product_variant_barcode_input",
                onGenerate = { onRowChange(row.copy(barcode = onGenerateBarcode())) },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VariantDecimalField(
                    value = row.price,
                    labelRes = R.string.products_add_edit_product_10,
                    modifier = Modifier.weight(1f),
                    onValueChange = { onRowChange(row.copy(price = it)) },
                )
                VariantDecimalField(
                    value = row.cost,
                    labelRes = R.string.products_add_edit_product_2,
                    modifier = Modifier.weight(1f),
                    onValueChange = { onRowChange(row.copy(cost = it)) },
                )
            }
            VariantDecimalField(
                value = row.wholesale,
                labelRes = R.string.products_add_edit_product_variant_wholesale,
                modifier = Modifier.fillMaxWidth(),
                onValueChange = { onRowChange(row.copy(wholesale = it)) },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VariantDecimalField(
                    value = row.quantity,
                    labelRes = R.string.products_add_edit_product_9,
                    modifier = Modifier.weight(1f),
                    onValueChange = { onRowChange(row.copy(quantity = it)) },
                )
                VariantDecimalField(
                    value = row.minStock,
                    labelRes = R.string.products_add_edit_product_3,
                    modifier = Modifier.weight(1f),
                    onValueChange = { onRowChange(row.copy(minStock = it)) },
                )
            }
        }
    }
}

@Composable
private fun VariantDecimalField(
    value: String,
    labelRes: Int,
    modifier: Modifier = Modifier,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(stringResource(labelRes)) },
        modifier = modifier,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
    )
}
