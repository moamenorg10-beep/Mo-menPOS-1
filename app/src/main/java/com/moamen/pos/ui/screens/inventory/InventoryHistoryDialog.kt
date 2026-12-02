package com.moamen.pos.ui.screens.inventory

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.moamen.pos.domain.feature.FeatureGate
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.ui.icons.Print
import com.moamen.pos.ui.screens.reports.ReportPrinting
import com.moamen.pos.ui.screens.reports.StockDocuments
import com.moamen.pos.ui.screens.reports.WarehouseDocText
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.Qty
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryHistoryDialog(
    ing: Ingredient,
    uiState: InventoryScreenState,
    appSettings: AppSettings,
    features: FeatureGate,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Dialog(
        onDismissRequest = { uiState.historyIngredient = null },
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
                        .heightIn(max = 580.dp)
                        .padding(horizontal = 16.dp, vertical = 24.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        stringResource(R.string.inventory_history_dialog_5, ing.name.toString()),
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = PosPrimary,
                    )
                    Text(
                        stringResource(R.string.inventory_history_dialog_1, (Qty.format(ing.stockQuantity, ing.unit)).toString()),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (uiState.itemMovements.isEmpty()) {
                        Text(
                            stringResource(R.string.inventory_history_dialog_7),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        LazyColumn(modifier = Modifier.height(320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(uiState.itemMovements, key = { it.id }) { mov ->
                                val typeLabel =
                                    when (mov.type) {
                                        "OPENING" -> stringResource(R.string.inventory_history_dialog_2)
                                        "PURCHASE" -> stringResource(R.string.inventory_history_dialog_6)
                                        "SALE" -> stringResource(R.string.inventory_history_dialog_8)
                                        "RETURN" -> stringResource(R.string.inventory_history_dialog_9)
                                        "CANCEL" -> stringResource(R.string.dashboard_drawer_sections_1)
                                        "ADJUSTMENT" -> stringResource(R.string.inventory_history_dialog_4)
                                        "WASTE" -> stringResource(R.string.inventory_history_dialog_10)
                                        "PURCHASE_RETURN" -> stringResource(R.string.inventory_history_dialog_3)
                                        else -> mov.type
                                    }
                                val isPlus = mov.qtyDelta > 0
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(typeLabel, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                            Text(
                                                "${AppDateFormatter(
                                                    "yyyy-MM-dd HH:mm",
                                                    Locale.US,
                                                ).format(Date(mov.createdAt))}${if (mov.note.isNotBlank()) " • ${mov.note}" else ""}",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Text(
                                            "${if (isPlus) "+" else ""}${Qty.format(mov.qtyDelta, ing.unit)}",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = if (isPlus) PosSuccess else PosDanger,
                                        )
                                        // إذن الحركة كمستند مخزن (المرحلة 8)
                                        if (features.isOn(FeatureId.WAREHOUSE_PRINTING, appSettings)) {
                                            IconButton(
                                                onClick = {
                                                    val table =
                                                        StockDocuments.stockVoucher(
                                                            mov,
                                                            ing.name,
                                                            ing.unit,
                                                            WarehouseDocText.of(context),
                                                            appSettings.currencySymbol,
                                                        )
                                                    ReportPrinting.launch(context, scope, ReportPrinting.warehouseJob(context, table))
                                                },
                                                modifier = Modifier.testTag("inventory_print_voucher_" + mov.id),
                                            ) {
                                                Icon(Icons.Default.Print, contentDescription = stringResource(R.string.wh_print_voucher_cd))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { uiState.historyIngredient = null }) { Text(stringResource(R.string.common_close)) }
                    }
                }
            }
        }
    }
}
