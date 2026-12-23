package com.moamen.pos.ui.screens.products

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.model.ProductBarcode
import com.moamen.pos.domain.catalog.AddBarcodeResult
import com.moamen.pos.ui.icons.Delete
import com.moamen.pos.ui.viewmodel.ProductsViewModel

@StringRes
private fun addBarcodeError(result: AddBarcodeResult?): Int? =
    when (result) {
        AddBarcodeResult.ADDED -> null
        AddBarcodeResult.EMPTY -> R.string.product_extra_barcode_err_empty
        AddBarcodeResult.TAKEN -> R.string.product_extra_barcode_err_taken
        AddBarcodeResult.PRODUCT_MISSING -> R.string.product_extra_barcode_err_missing
        null -> R.string.product_extra_barcode_err_denied
    }

/**
 * قسم «باركودات إضافية» في حوار تعديل منتج محفوظ (وحدة MULTI_BARCODES). الإضافة تمرّ بالفحص المركزي لتفرد الباركود
 * في DAO، فيظهر هنا سبب الرفض فقط. المنتج الجديد (بلا معرّف بعد) لا يعرض القسم: يُحفظ أولاً ثم يُعدَّل.
 */
@Composable
internal fun ProductExtraBarcodesSection(
    viewModel: ProductsViewModel,
    productId: Long,
) {
    val rows by remember(productId) { viewModel.productBarcodes(productId) }
        .collectAsStateWithLifecycle(initialValue = emptyList<ProductBarcode>())
    var input by remember(productId) { mutableStateOf("") }
    var errorRes by remember(productId) { mutableStateOf<Int?>(null) }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = stringResource(R.string.product_extra_barcodes_title),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.product_extra_barcodes_hint),
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(row.barcode, modifier = Modifier.weight(1f, fill = false).padding(start = 4.dp))
                IconButton(onClick = { viewModel.deleteProductBarcode(row.id) }) {
                    Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.product_extra_barcode_delete))
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input,
                onValueChange = {
                    input = it
                    errorRes = null
                },
                label = { Text(stringResource(R.string.product_extra_barcode_label)) },
                singleLine = true,
                isError = errorRes != null,
                supportingText = { errorRes?.let { Text(stringResource(it)) } },
                modifier = Modifier.weight(1f).testTag("product_extra_barcode_input"),
            )
            TextButton(
                onClick = {
                    viewModel.addProductBarcode(productId, input) { result ->
                        errorRes = addBarcodeError(result)
                        if (errorRes == null) input = ""
                    }
                },
                modifier = Modifier.testTag("product_extra_barcode_add"),
            ) {
                Text(stringResource(R.string.product_extra_barcode_add))
            }
        }
    }
}
