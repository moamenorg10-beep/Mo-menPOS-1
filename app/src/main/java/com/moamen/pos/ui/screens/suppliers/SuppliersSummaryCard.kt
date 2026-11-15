package com.moamen.pos.ui.screens.suppliers

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.Money

/** بطاقة ملخص الموردين: عددهم وإجمالي المستحقات. */
@Composable
fun SuppliersSummaryCard(
    suppliers: List<Supplier>,
    totalSupplierDebt: Long,
    appSettings: AppSettings,
) {
    // Stats summary Card
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("إجمالي الموردين المعتمدين", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "${suppliers.size} مورد",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = PosPrimary,
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text("إجمالي المستحقات والديون للموردين", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "${Money.format(totalSupplierDebt)} ${appSettings.currencySymbol}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = if (totalSupplierDebt > 0) PosDanger else PosSuccess,
                    )
                }
            }
        }
    }
}
