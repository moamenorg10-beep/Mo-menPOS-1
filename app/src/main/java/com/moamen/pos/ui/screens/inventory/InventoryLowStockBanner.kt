package com.moamen.pos.ui.screens.inventory

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.Ingredient
import com.moamen.pos.ui.icons.NotificationsActive
import com.moamen.pos.ui.theme.PosDanger

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryLowStockBanner(
    lowStockItems: List<Ingredient>,
    uiState: InventoryScreenState,
) {
    // نظام التنبيه البصري الآلي للنقص الحرج
    if (lowStockItems.isNotEmpty()) {
        Surface(
            color = PosDanger.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, PosDanger),
            shape = RoundedCornerShape(12.dp),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .testTag("low_stock_notification_banner"),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.NotificationsActive,
                        contentDescription = stringResource(R.string.inventory_low_stock_banner_2),
                        tint = PosDanger,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.inventory_low_stock_banner_3, lowStockItems.size),
                            fontWeight = FontWeight.ExtraBold,
                            color = PosDanger,
                            fontSize = 14.sp,
                        )
                        Text(
                            text = stringResource(R.string.inventory_low_stock_banner_1),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(
                        onClick = { uiState.selectedFilter = "LOW_STOCK" },
                        colors = ButtonDefaults.buttonColors(containerColor = PosDanger),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(34.dp),
                    ) {
                        Text(
                            stringResource(R.string.inventory_low_stock_banner_4),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}
