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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.moamen.pos.R
import com.moamen.pos.data.model.Ingredient
import com.moamen.pos.domain.permission.ActionPermission
import com.moamen.pos.ui.screens.Host
import com.moamen.pos.ui.screens.rememberOverrideGate
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.viewmodel.InventoryViewModel
import com.moamen.pos.util.Qty

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryReconcileDialog(
    ing: Ingredient,
    uiState: InventoryScreenState,
    viewModel: InventoryViewModel,
) {
    val overrideGate = rememberOverrideGate()
    overrideGate.Host()
    val context = LocalContext.current

    Dialog(
        onDismissRequest = { uiState.reconcileIngredient = null },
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
                        .widthIn(max = 520.dp)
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
                        stringResource(R.string.inventory_reconcile_dialog_4, ing.name.toString()),
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = PosPrimary,
                    )
                    Text(
                        stringResource(R.string.inventory_reconcile_dialog_1, (Qty.format(ing.stockQuantity, ing.unit)).toString()),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = uiState.reconcileActualQtyText,
                        onValueChange = { uiState.reconcileActualQtyText = it },
                        label = { Text(stringResource(R.string.inventory_reconcile_dialog_2, ing.unit.toString())) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("reconcile_quantity_input"),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = uiState.reconcileReasonText,
                        onValueChange = { uiState.reconcileReasonText = it },
                        label = { Text(stringResource(R.string.inventory_reconcile_dialog_5)) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("reconcile_reason_input"),
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { uiState.reconcileIngredient = null }) {
                            Text(stringResource(R.string.common_cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val actualQty = runCatching { Qty.fromString(uiState.reconcileActualQtyText) }.getOrNull()
                                when {
                                    actualQty == null || actualQty < 0L -> {
                                        Toast.makeText(context, "اكتب كمية جرد فعلية صحيحة (صفر أو أكثر).", Toast.LENGTH_SHORT).show()
                                    }

                                    else -> {
                                        overrideGate.run(setOf(ActionPermission.STOCK_ADJUST)) {
                                            viewModel.reconcileStock(ing.id, actualQty, uiState.reconcileReasonText) { success ->
                                                Toast
                                                    .makeText(
                                                        context,
                                                        if (success) {
                                                            "تمت تسوية رصيد المخزون بنجاح!"
                                                        } else {
                                                            "تعذر تسوية المخزون؛ راجع الصلاحيات."
                                                        },
                                                        Toast.LENGTH_LONG,
                                                    ).show()
                                                if (success) uiState.reconcileIngredient = null
                                            }
                                        }
                                    }
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                        ) {
                            Text(stringResource(R.string.inventory_reconcile_dialog_3), color = Color.White)
                        }
                    }
                }
            }
        }
    }
}
