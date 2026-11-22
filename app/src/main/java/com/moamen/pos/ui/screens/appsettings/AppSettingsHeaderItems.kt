package com.moamen.pos.ui.screens.appsettings

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.ui.icons.CheckCircle
import com.moamen.pos.ui.icons.Refresh
import com.moamen.pos.ui.icons.Search
import com.moamen.pos.ui.icons.Tune
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.theme.Slate100
import com.moamen.pos.ui.theme.Slate300
import com.moamen.pos.ui.theme.Slate500
import com.moamen.pos.ui.theme.Slate600
import com.moamen.pos.util.AppSettings

@OptIn(ExperimentalMaterial3Api::class)
fun LazyListScope.AppSettingsQuickCardItem(
    uiState: AppSettingsScreenState,
    context: Context,
    applyAndSave: (AppSettings) -> Boolean,
) {
    var settings by uiState.settings
    item {
        // بطاقة الإحصائيات والإجراءات السريعة
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = PosPrimary.copy(alpha = 0.12f),
                            modifier = Modifier.size(44.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.Tune,
                                    contentDescription = null,
                                    tint = PosPrimary,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.appsettings_app_settings_43),
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.appsettings_app_settings_22),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    // شارة الحالة
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = PosSuccess.copy(alpha = 0.15f),
                    ) {
                        Text(
                            text = stringResource(R.string.appsettings_app_settings_33),
                            color = PosSuccess,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = Slate100)
                Spacer(modifier = Modifier.height(12.dp))

                // أزرار التحكم السريع
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = {
                            val allEnabled =
                                settings.copy(
                                    showProductsCard = true,
                                    showProductsDrawer = true,
                                    showShiftsDrawer = true,
                                    showPurchasesCard = true,
                                    showCustomersCard = true,
                                    showSuppliersCard = true,
                                    showCashDrawerCard = true,
                                    showExpensesCard = true,
                                    showInventoryCard = true,
                                    showReportsCard = true,
                                    showReturnsCard = true,
                                    showRecipeBomCard = true,
                                    showRecipeBomDrawer = true,
                                    showReturnsDrawer = true,
                                    showBackupRestoreDrawer = true,
                                    showPrinterDrawer = true,
                                    enableVatTax = true,
                                    enableManualDiscount = true,
                                    enableCustomerTableInput = true,
                                    enableQuickCashCheckout = true,
                                    enableBarcodeScanner = true,
                                    enableAutoBomDeduction = true,
                                    enableRecipes = true,
                                    enableBatchTracking = true,
                                    enableWeightSales = true,
                                    enableUnitConversion = true,
                                    enablePurchaseUnitConversion = true,
                                    enableSoundEffects = true,
                                    enableBarcodeBeep = true,
                                    enableAddToCartBeep = true,
                                    showFoodCostAndMargins = true,
                                    enableLowStockBadge = true,
                                    autoShowReceiptDialog = true,
                                    enableSplitPayment = true,
                                    enableCreditSales = true,
                                    enableLoyaltyPoints = true,
                                    enableHoldOrders = true,
                                    enableDeliveryOrder = true,
                                    enableTakeawayOrder = true,
                                )
                            if (applyAndSave(allEnabled)) {
                                Toast.makeText(context, "تم تفعيل جميع ميزات التطبيق!", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier =
                            Modifier
                                .weight(1f)
                                .testTag("enable_all_features_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            stringResource(R.string.appsettings_app_settings_23),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            softWrap = false,
                        )
                    }

                    OutlinedButton(
                        onClick = { uiState.showResetConfirm.value = true },
                        modifier =
                            Modifier
                                .weight(1f)
                                .testTag("reset_settings_btn"),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Slate300),
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = Slate600)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            stringResource(R.string.appsettings_app_settings_12),
                            fontSize = 12.sp,
                            color = Slate600,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
fun LazyListScope.AppSettingsSearchItem(
    uiState: AppSettingsScreenState,
) {
    var searchQuery by uiState.searchQuery
    // حقل البحث السريع بين الميزات
    item {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = {
                Text(
                    stringResource(R.string.appsettings_app_settings_16),
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    softWrap = false,
                )
            },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Slate500) },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .testTag("search_features_input"),
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
        )
    }
}
