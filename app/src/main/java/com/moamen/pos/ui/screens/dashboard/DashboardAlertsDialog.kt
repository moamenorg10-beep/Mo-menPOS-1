package com.moamen.pos.ui.screens.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.Ingredient
import com.moamen.pos.data.model.ProductView
import com.moamen.pos.ui.components.FullScreenWindow
import com.moamen.pos.ui.icons.CheckCircle
import com.moamen.pos.ui.icons.Close
import com.moamen.pos.ui.icons.Inventory
import com.moamen.pos.ui.icons.Notifications
import com.moamen.pos.ui.icons.NotificationsActive
import com.moamen.pos.ui.icons.Storefront
import com.moamen.pos.ui.icons.Warning
import com.moamen.pos.ui.theme.Blue0051C7
import com.moamen.pos.ui.theme.Gray800
import com.moamen.pos.ui.theme.Green200
import com.moamen.pos.ui.theme.Green50
import com.moamen.pos.ui.theme.Green500
import com.moamen.pos.ui.theme.Green600
import com.moamen.pos.ui.theme.Green700
import com.moamen.pos.ui.theme.Green800
import com.moamen.pos.ui.theme.Orange100
import com.moamen.pos.ui.theme.Orange400
import com.moamen.pos.ui.theme.Orange50
import com.moamen.pos.ui.theme.Orange600
import com.moamen.pos.ui.theme.Orange800
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.Red200
import com.moamen.pos.ui.theme.Red400
import com.moamen.pos.ui.theme.Red50
import com.moamen.pos.ui.theme.Red600
import com.moamen.pos.ui.theme.Red800
import com.moamen.pos.util.formatQty

/**
 * مركز الإشعارات والتنبيهات الذكي لنظام Mo'menPOS
 */
@Composable
fun DashboardAlertsDialog(
    lowStockIngredients: List<Ingredient>,
    lowStockProducts: List<ProductView>,
    nearExpiryProducts: List<ProductView>,
    onNavigate: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val totalAlerts = lowStockIngredients.size + nearExpiryProducts.size

    FullScreenWindow(onDismissRequest = onDismiss) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Card(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.systemBars)
                        .padding(vertical = 16.dp),
                shape = RoundedCornerShape(22.dp),
                colors =
                    CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    // 1. هيدر الحوار المميز
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        colors =
                                            if (totalAlerts > 0) {
                                                listOf(Red600, PosPrimary)
                                            } else {
                                                listOf(PosPrimary, Blue0051C7)
                                            },
                                    ),
                                ).padding(horizontal = 18.dp, vertical = 14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.2f),
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (totalAlerts > 0) Icons.Default.NotificationsActive else Icons.Default.Notifications,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = stringResource(R.string.dashboard_alerts_dialog_1),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = Color.White,
                                    )
                                    Text(
                                        text = if (totalAlerts > 0) "لديك $totalAlerts تنبيهات تتطلب المتابعة" else "جميع الأنظمة والمخزون في حالة ممتازة",
                                        fontSize = 11.5.sp,
                                        color = Color.White.copy(alpha = 0.88f),
                                    )
                                }
                            }

                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = stringResource(R.string.common_close),
                                    tint = Color.White,
                                )
                            }
                        }
                    }

                    // 2. محتوى التنبيهات
                    LazyColumn(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // تنبيهات انتهاء الصلاحية
                        if (nearExpiryProducts.isNotEmpty()) {
                            item {
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors =
                                        CardDefaults.cardColors(
                                            containerColor = Red50,
                                        ),
                                    border = BorderStroke(1.dp, Red200),
                                ) {
                                    Column(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    Icons.Default.Warning,
                                                    contentDescription = null,
                                                    tint = Red600,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = stringResource(R.string.dashboard_alerts_dialog_9, nearExpiryProducts.size),
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp,
                                                    color = Red800,
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = Red400.copy(alpha = 0.2f),
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.dashboard_alerts_dialog_14),
                                                    color = Red600,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(8.dp))

                                        nearExpiryProducts.take(5).forEach { prod ->
                                            Row(
                                                modifier =
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 3.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = "• ${prod.product.name}",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = Gray800,
                                                    modifier = Modifier.weight(1f, fill = false),
                                                )
                                                Text(
                                                    text = stringResource(R.string.dashboard_alerts_dialog_13),
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Red600,
                                                )
                                            }
                                        }

                                        if (nearExpiryProducts.size > 5) {
                                            Text(
                                                text =
                                                    stringResource(
                                                        R.string.dashboard_alerts_dialog_2,
                                                        (nearExpiryProducts.size - 5).toString(),
                                                    ),
                                                fontSize = 10.5.sp,
                                                color = Color.Gray,
                                                modifier = Modifier.padding(top = 4.dp),
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(8.dp))

                                        OutlinedButton(
                                            onClick = { onNavigate("products") },
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.fillMaxWidth().height(36.dp),
                                        ) {
                                            Text("الانتقال لدليل المنتجات والأصناف", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        // تنبيهات نقص المواد الخام
                        if (lowStockIngredients.isNotEmpty()) {
                            item {
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors =
                                        CardDefaults.cardColors(
                                            containerColor = Red50,
                                        ),
                                    border = BorderStroke(1.dp, Red200),
                                ) {
                                    Column(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    Icons.Default.Inventory,
                                                    contentDescription = null,
                                                    tint = Red600,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = stringResource(R.string.dashboard_alerts_dialog_18, lowStockIngredients.size),
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp,
                                                    color = Red800,
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = Red400.copy(alpha = 0.2f),
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.dashboard_alerts_dialog_10),
                                                    color = Red600,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(8.dp))

                                        lowStockIngredients.take(5).forEach { ing ->
                                            Row(
                                                modifier =
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 3.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = "• ${ing.name}",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = Gray800,
                                                    modifier = Modifier.weight(1f, fill = false),
                                                )
                                                Text(
                                                    text = "المتبقي: ${ing.stockQuantity.formatQty()} ${ing.unit} (الحد: ${ing.minStockAlert.formatQty()})",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Red600,
                                                )
                                            }
                                        }

                                        if (lowStockIngredients.size > 5) {
                                            Text(
                                                text =
                                                    stringResource(
                                                        R.string.dashboard_alerts_dialog_4,
                                                        (lowStockIngredients.size - 5).toString(),
                                                    ),
                                                fontSize = 10.5.sp,
                                                color = Color.Gray,
                                                modifier = Modifier.padding(top = 4.dp),
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(8.dp))

                                        OutlinedButton(
                                            onClick = { onNavigate("inventory") },
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.fillMaxWidth().height(36.dp),
                                        ) {
                                            Text("الانتقال لمخزون المواد الخام والتوريد", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        // تنبيهات نقص المنتجات التجارية
                        if (lowStockProducts.isNotEmpty()) {
                            item {
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors =
                                        CardDefaults.cardColors(
                                            containerColor = Orange50,
                                        ),
                                    border = BorderStroke(1.dp, Orange100),
                                ) {
                                    Column(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    Icons.Default.Storefront,
                                                    contentDescription = null,
                                                    tint = Orange600,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = stringResource(R.string.dashboard_alerts_dialog_17, lowStockProducts.size),
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp,
                                                    color = Orange800,
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = Orange400.copy(alpha = 0.2f),
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.dashboard_alerts_dialog_11),
                                                    color = Orange600,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(8.dp))

                                        lowStockProducts.take(5).forEach { prod ->
                                            Row(
                                                modifier =
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 3.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = "• ${prod.product.name}",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = Gray800,
                                                    modifier = Modifier.weight(1f, fill = false),
                                                )
                                                Text(
                                                    text = "المتبقي: ${prod.stockQuantity.formatQty()} ${prod.product.unit} (الحد: ${prod.minStockAlert.formatQty()})",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Orange600,
                                                )
                                            }
                                        }

                                        if (lowStockProducts.size > 5) {
                                            Text(
                                                text =
                                                    stringResource(
                                                        R.string.dashboard_alerts_dialog_3,
                                                        (lowStockProducts.size - 5).toString(),
                                                    ),
                                                fontSize = 10.5.sp,
                                                color = Color.Gray,
                                                modifier = Modifier.padding(top = 4.dp),
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(8.dp))

                                        OutlinedButton(
                                            onClick = { onNavigate("products") },
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.fillMaxWidth().height(36.dp),
                                        ) {
                                            Text("الانتقال لدليل المنتجات والأصناف", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        // حالة عدم وجود أي تنبيهات
                        if (totalAlerts == 0) {
                            item {
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors =
                                        CardDefaults.cardColors(
                                            containerColor = Green50,
                                        ),
                                    border = BorderStroke(1.dp, Green200),
                                ) {
                                    Column(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = Green500.copy(alpha = 0.15f),
                                            modifier = Modifier.size(54.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    Icons.Default.CheckCircle,
                                                    contentDescription = null,
                                                    tint = Green600,
                                                    modifier = Modifier.size(34.dp),
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(12.dp))

                                        Text(
                                            text = stringResource(R.string.dashboard_alerts_dialog_8),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = Green700,
                                            textAlign = TextAlign.Center,
                                        )

                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = stringResource(R.string.dashboard_alerts_dialog_15),
                                            fontSize = 12.sp,
                                            color = Green800,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    // 3. أزرار الفوتر
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(stringResource(R.string.common_close), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}
