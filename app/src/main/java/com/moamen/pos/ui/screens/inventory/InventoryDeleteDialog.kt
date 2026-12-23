@file:OptIn(ExperimentalLayoutApi::class)

package com.moamen.pos.ui.screens.inventory

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.moamen.pos.R
import com.moamen.pos.data.model.Ingredient
import com.moamen.pos.ui.icons.Delete
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.viewmodel.InventoryViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryDeleteDialog(
    ing: Ingredient,
    uiState: InventoryScreenState,
    viewModel: InventoryViewModel,
) {
    val context = LocalContext.current

    Dialog(
        onDismissRequest = {
            uiState.ingredientToDelete = null
            uiState.showForceDeleteOption = false
        },
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = PosDanger)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            stringResource(R.string.inventory_delete_dialog_4),
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.inventory_delete_dialog_5, ing.name.toString()),
                        fontSize = 13.5.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    if (uiState.showForceDeleteOption) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = PosDanger.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, PosDanger.copy(alpha = 0.3f)),
                        ) {
                            Text(
                                text = stringResource(R.string.inventory_delete_dialog_1),
                                fontSize = 11.5.sp,
                                color = PosDanger,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = {
                                uiState.ingredientToDelete = null
                                uiState.showForceDeleteOption = false
                            },
                        ) {
                            Text(stringResource(R.string.common_cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        if (uiState.showForceDeleteOption) {
                            Button(
                                onClick = {
                                    viewModel.forceDeleteIngredient(ing.id) { success ->
                                        if (success) {
                                            Toast.makeText(context, "تم حذف المادة الخام وإلغاء جميع ارتباطاتها بنجاح", Toast.LENGTH_SHORT).show()
                                        } else {
                                            Toast.makeText(context, "تعذر حذف المادة لوجود فواتير مبيعات أو مشتريات تاريخية مرتبطة بها", Toast.LENGTH_LONG).show()
                                        }
                                        uiState.ingredientToDelete = null
                                        uiState.showForceDeleteOption = false
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = PosDanger),
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Text(stringResource(R.string.inventory_delete_dialog_2), color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Button(
                                onClick = {
                                    viewModel.deleteIngredient(ing.id) { deleted ->
                                        if (deleted) {
                                            Toast.makeText(context, "تم حذف المادة (${ing.name}) بنجاح", Toast.LENGTH_SHORT).show()
                                            uiState.ingredientToDelete = null
                                        } else {
                                            uiState.showForceDeleteOption = true
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = PosDanger),
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Text(stringResource(R.string.inventory_delete_dialog_3), color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
