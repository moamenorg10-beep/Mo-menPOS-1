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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryWasteLogDialog(
    uiState: InventoryScreenState,
    appSettings: AppSettings,
) {
    Dialog(
        onDismissRequest = { uiState.showWasteLog = false },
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
                        .heightIn(max = 560.dp)
                        .padding(horizontal = 16.dp, vertical = 24.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    val totalCost = uiState.wasteRows.sumOf { it.costQirsh }
                    Text("سجل الهالك - آخر 30 يوماً", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = PosDanger)
                    Text(
                        "إجمالي تكلفة الهالك: ${Money.format(totalCost, true, appSettings.currencySymbol)}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (uiState.wasteRows.isEmpty()) {
                        Text("لا يوجد هالك مسجل.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        LazyColumn(modifier = Modifier.height(320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(uiState.wasteRows, key = { it.id }) { row ->
                                Column {
                                    Text(
                                        "${row.itemName}: ${Qty.format(row.qty, row.unit)}",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                    )
                                    Text(
                                        "${AppDateFormatter("yyyy-MM-dd HH:mm", Locale.US).format(Date(row.createdAt))} • ${row.note}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { uiState.showWasteLog = false }) { Text("إغلاق") }
                    }
                }
            }
        }
    }
}
