package com.moamen.pos.ui.screens.pos

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.ui.icons.Delete
import com.moamen.pos.ui.icons.LocalShipping
import com.moamen.pos.ui.icons.RemoveShoppingCart
import com.moamen.pos.ui.icons.Restaurant
import com.moamen.pos.ui.theme.Amber100
import com.moamen.pos.ui.theme.Amber500
import com.moamen.pos.ui.theme.Amber800
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.Slate800
import com.moamen.pos.ui.toInputDouble
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.util.AppSettings

/** رأس شيت السلة: عنوان السلة وزر تفريغها، وشريط تعديل الفاتورة المحفوظة، والفاصل. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartSheetHeader(
    uiState: PosScreenState,
    cart: List<CartItem>,
    editingOrderId: Long?,
    viewModel: PosViewModel,
) {
    val requestClearCart = rememberClearCartAction(cart, editingOrderId, uiState)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.pos_cart_sheet_sections_9),
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f, fill = false),
        )
        IconButton(
            onClick = requestClearCart,
            enabled = cart.isNotEmpty(),
        ) {
            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.pos_cart_sheet_sections_2), tint = Color.Gray)
        }
    }

    if (editingOrderId != null) {
        Spacer(modifier = Modifier.height(6.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Amber100,
            shape = RoundedCornerShape(8.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, Amber500),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.pos_cart_sheet_sections_5),
                    fontSize = 12.sp,
                    color = Amber800,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f, fill = false),
                )
                TextButton(onClick = { viewModel.cancelOrderEdit() }) {
                    Text(stringResource(R.string.pos_cart_sheet_sections_1), fontSize = 11.sp, color = PosDanger)
                }
            }
        }
    }

    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
}

/** اختيار نوع الطلب (صالة / سفري / دليفري) داخل شيت السلة. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartOrderTypeSelector(
    appSettings: AppSettings,
    orderType: String,
    viewModel: PosViewModel,
) {
    // 1. اختيار نوع الطلب (صالة / سفري / دليفري)
    Text(stringResource(R.string.pos_cart_sheet_sections_15), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Slate800)
    Spacer(modifier = Modifier.height(6.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val types =
            listOf(
                Triple(OrderType.DINE_IN, stringResource(R.string.pos_cart_sheet_sections_10), Icons.Default.Restaurant),
                Triple(OrderType.TAKEAWAY, stringResource(R.string.pos_cart_sheet_sections_8), Icons.Default.Restaurant),
                Triple(OrderType.DELIVERY, stringResource(R.string.pos_cart_sheet_sections_6), Icons.Default.LocalShipping),
            )
        types
            .filter { (typeKey, _, _) ->
                (typeKey != OrderType.TAKEAWAY || appSettings.enableTakeawayOrder) &&
                    (typeKey != OrderType.DELIVERY || appSettings.enableDeliveryOrder)
            }.forEach { (typeKey, label, icon) ->
                val isSelected = orderType == typeKey
                Card(
                    modifier =
                        Modifier
                            .weight(1f)
                            .clickable { viewModel.setOrderType(typeKey) },
                    shape = RoundedCornerShape(8.dp),
                    colors =
                        CardDefaults.cardColors(
                            containerColor = if (isSelected) PosPrimary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surface,
                        ),
                    border =
                        androidx.compose.foundation.BorderStroke(
                            1.5.dp,
                            if (isSelected) PosPrimary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                ) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            icon,
                            contentDescription = label,
                            tint = if (isSelected) PosPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) PosPrimary else MaterialTheme.colorScheme.onSurface,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                }
            }
    }
}

/** بطاقة رسوم التوصيل وخياراتها السريعة، وتظهر عند اختيار الدليفري. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartDeliveryFeeCard(
    orderType: String,
    uiState: PosScreenState,
    viewModel: PosViewModel,
    appSettings: AppSettings,
) {
    // إذا كان نوع الطلب دليفري: إدخال رسوم التوصيل
    if (orderType == OrderType.DELIVERY) {
        Spacer(modifier = Modifier.height(10.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.LocalShipping,
                            contentDescription = null,
                            tint = PosPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.pos_cart_sheet_sections_7),
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = PosPrimary.copy(alpha = 0.12f),
                    ) {
                        Text(
                            text = "${uiState.deliveryFeeInput.ifBlank { "0" }} ${appSettings.currencySymbol}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = PosPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = uiState.deliveryFeeInput,
                    onValueChange = { input ->
                        uiState.deliveryFeeInput = input
                        val fee = input.toInputDouble() ?: 0.0
                        viewModel.setDeliveryFee(fee)
                    },
                    label = { Text(stringResource(R.string.pos_cart_sheet_sections_12)) },
                    suffix = { Text(appSettings.currencySymbol, fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                    keyboardOptions =
                        androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                        ),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(8.dp))

                // خيارات سريعة مسبقة
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.pos_cart_sheet_sections_13),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    listOf("0", "10", "15", "20", "25", "30").forEach { presetFee ->
                        val isSelected = uiState.deliveryFeeInput == presetFee
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                uiState.deliveryFeeInput = presetFee
                                viewModel.setDeliveryFee(presetFee.toDouble())
                            },
                            label = {
                                Text(
                                    if (presetFee == "0") {
                                        stringResource(
                                            R.string.pos_cart_sheet_sections_14,
                                        )
                                    } else {
                                        "$presetFee ${appSettings.currencySymbol}"
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                )
                            },
                            colors =
                                FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PosPrimary,
                                    selectedLabelColor = Color.White,
                                ),
                        )
                    }
                }
            }
        }
    }
}

/** قائمة أصناف السلة، أو رسالة السلة الفارغة. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartItemsList(
    cart: List<CartItem>,
    appSettings: AppSettings,
    viewModel: PosViewModel,
    uiState: PosScreenState,
    editingOrderId: Long? = null,
) {
    // قائمة أصناف السلة
    Text(
        stringResource(R.string.pos_cart_sheet_sections_11),
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(modifier = Modifier.height(6.dp))

    if (cart.isEmpty()) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                Icons.Default.RemoveShoppingCart,
                contentDescription = null,
                modifier = Modifier.size(44.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.pos_cart_sheet_sections_3),
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.pos_cart_sheet_sections_4),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        cart.forEach { item ->
            // المفتاح بهوية السطر: حالة الحوارات والتمرير تفضل مع سطرها لما سطر تاني يتحذف
            key(item.lineId) {
                CartLine(item, appSettings, viewModel, uiState, editingOrderId)
            }
        }
    }
}
