package com.moamen.pos.ui.screens.inventory

import android.widget.Toast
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.Ingredient
import com.moamen.pos.domain.permission.ActionPermission
import com.moamen.pos.ui.components.FullScreenWindow
import com.moamen.pos.ui.screens.Host
import com.moamen.pos.ui.screens.rememberOverrideGate
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.viewmodel.InventoryViewModel
import com.moamen.pos.util.Qty

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryWasteDialog(
    ing: Ingredient,
    uiState: InventoryScreenState,
    viewModel: InventoryViewModel,
) {
    var saving by remember { mutableStateOf(false) }
    val overrideGate = rememberOverrideGate()
    overrideGate.Host()
    val context = LocalContext.current

    FullScreenWindow(
        onDismissRequest = { uiState.wasteIngredient = null },
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier =
                    Modifier
                        .fillMaxWidth(0.95f)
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
                        stringResource(R.string.inventory_waste_dialog_3, ing.name.toString()),
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = PosDanger,
                    )
                    Text(
                        stringResource(R.string.inventory_history_dialog_1, (Qty.format(ing.stockQuantity, ing.unit)).toString()),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = uiState.wasteAmountText,
                        onValueChange = { uiState.wasteAmountText = it },
                        label = { Text(stringResource(R.string.inventory_waste_dialog_4, ing.unit.toString())) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("waste_quantity_input"),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = uiState.wasteReasonText,
                        onValueChange = { uiState.wasteReasonText = it },
                        label = { Text(stringResource(R.string.inventory_waste_dialog_1)) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("waste_reason_input"),
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { uiState.wasteIngredient = null }) {
                            Text(stringResource(R.string.common_cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val qty = runCatching { Qty.fromString(uiState.wasteAmountText) }.getOrDefault(0L)
                                when {
                                    qty <= 0L -> {
                                        Toast.makeText(context, "اكتب كمية هالك صحيحة أكبر من صفر.", Toast.LENGTH_SHORT).show()
                                    }

                                    qty > ing.stockQuantity -> {
                                        Toast.makeText(context, "كمية الهالك أكبر من الرصيد المتوفر.", Toast.LENGTH_SHORT).show()
                                    }

                                    uiState.wasteReasonText.isBlank() -> {
                                        Toast.makeText(context, "اكتب سبب الهالك.", Toast.LENGTH_SHORT).show()
                                    }

                                    !saving -> {
                                        overrideGate.run(setOf(ActionPermission.STOCK_ADJUST)) {
                                            saving = true
                                            viewModel.recordWaste(ing.id, qty, uiState.wasteReasonText) { success ->
                                                saving = false
                                                Toast
                                                    .makeText(
                                                        context,
                                                        if (success) "تم تسجيل الهالك وخصمه من المخزون." else "تعذر تسجيل الهالك؛ راجع الكمية والصلاحية.",
                                                        Toast.LENGTH_LONG,
                                                    ).show()
                                                if (success) uiState.wasteIngredient = null
                                            }
                                        }
                                    }
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PosDanger),
                        ) {
                            Text(stringResource(R.string.inventory_waste_dialog_2), color = Color.White)
                        }
                    }
                }
            }
        }
    }
}
