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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.moamen.pos.data.model.Ingredient
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.Qty
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryHistoryDialog(
    ing: Ingredient,
    uiState: InventoryScreenState,
) {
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
                    Text("سجل حركات: ${ing.name}", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = PosPrimary)
                    Text(
                        "الرصيد الحالي: ${Qty.format(ing.stockQuantity, ing.unit)}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (uiState.itemMovements.isEmpty()) {
                        Text("لا توجد حركات مسجلة لهذا الصنف.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        LazyColumn(modifier = Modifier.height(320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(uiState.itemMovements, key = { it.id }) { mov ->
                                val typeLabel =
                                    when (mov.type) {
                                        "OPENING" -> "رصيد افتتاحي"
                                        "PURCHASE" -> "شراء وتوريد"
                                        "SALE" -> "مبيعات"
                                        "RETURN" -> "مرتجع مبيعات"
                                        "CANCEL" -> "إلغاء فاتورة"
                                        "ADJUSTMENT" -> "تسوية وجرد"
                                        "WASTE" -> "هالك"
                                        "PURCHASE_RETURN" -> "مرتجع مشتريات"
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
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { uiState.historyIngredient = null }) { Text("إغلاق") }
                    }
                }
            }
        }
    }
}
