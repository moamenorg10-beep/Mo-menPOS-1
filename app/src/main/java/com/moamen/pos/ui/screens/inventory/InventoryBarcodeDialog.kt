package com.moamen.pos.ui.screens.inventory

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.moamen.pos.R
import com.moamen.pos.data.model.Ingredient
import com.moamen.pos.ui.screens.barcode.BarcodeInputField
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.viewmodel.InventoryViewModel

private const val DIALOG_WIDTH_FRACTION = 0.95f

/** تعيين باركود لمادة قائمة بالمسح أو الكتابة أو التوليد. ترك الحقل فارغاً = إزالة الباركود. */
@Composable
fun InventoryBarcodeDialog(
    ing: Ingredient,
    uiState: InventoryScreenState,
    viewModel: InventoryViewModel,
) {
    Dialog(
        onDismissRequest = { uiState.barcodeEditIngredient = null },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier =
                    Modifier
                        .fillMaxWidth(DIALOG_WIDTH_FRACTION)
                        .widthIn(max = 500.dp)
                        .padding(horizontal = 16.dp, vertical = 24.dp)
                        .imePadding(),
            ) {
                Column(
                    modifier =
                        Modifier
                            .padding(16.dp)
                            .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = stringResource(R.string.inventory_barcode_dialog_title, ing.name),
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.inventory_barcode_dialog_hint),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    BarcodeInputField(
                        value = uiState.barcodeEditText,
                        onValueChange = { uiState.barcodeEditText = it },
                        label = stringResource(R.string.inventory_barcode_dialog_field),
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "inventory_barcode_edit_input",
                        onGenerate = { viewModel.generateStockBarcode { uiState.barcodeEditText = it } },
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    BarcodeDialogActions(ing, uiState, viewModel)
                }
            }
        }
    }
}

@Composable
private fun BarcodeDialogActions(
    ing: Ingredient,
    uiState: InventoryScreenState,
    viewModel: InventoryViewModel,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        TextButton(onClick = { uiState.barcodeEditIngredient = null }) {
            Text(stringResource(R.string.common_cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Button(
            onClick = {
                viewModel.setStockItemBarcode(ing.id, uiState.barcodeEditText) { result ->
                    Toast.makeText(context, resources.getString(result.messageRes()), Toast.LENGTH_SHORT).show()
                    if (result.isSuccess) uiState.barcodeEditIngredient = null
                }
            },
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
            modifier = Modifier.testTag("save_inventory_barcode_button"),
        ) {
            Text(stringResource(R.string.common_save), color = Color.White)
        }
    }
}
