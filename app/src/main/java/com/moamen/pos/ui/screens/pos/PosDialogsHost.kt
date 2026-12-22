package com.moamen.pos.ui.screens.pos

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.domain.permission.ActionPermission
import com.moamen.pos.R
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.ProductAddon
import com.moamen.pos.ui.icons.Discount
import com.moamen.pos.ui.screens.Host
import com.moamen.pos.ui.screens.barcode.BarcodeScannerModal
import com.moamen.pos.ui.screens.rememberOverrideGate
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.ProductVariantSelection
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.Money
import com.moamen.pos.util.formatQty

/** حوار استبدال نقاط الولاء وحوار ماسح الباركود. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosLoyaltyBarcodeDialogs(
    selectedCustomer: Customer?,
    uiState: PosScreenState,
    viewModel: PosViewModel,
    context: Context,
) {
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()

    // ماسح الباركود بالكاميرا (يبقى مفتوحاً لمسح عدة أصناف متتالية)
    if (uiState.showBarcodeDialog) {
        BarcodeScannerModal(
            onDismiss = { uiState.showBarcodeDialog = false },
            onBarcodeScanned = { code, onResult ->
                viewModel.onBarcodeScanned(code, onResult)
            },
        )
    }

    // نافذة استبدال نقاط الولاء
    val customerForRewards = selectedCustomer
    if (uiState.showRedeemPointsDialog && customerForRewards != null) {
        val cust = customerForRewards
        Dialog(onDismissRequest = { uiState.showRedeemPointsDialog = false }) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            stringResource(R.string.pos_dialogs_host_3),
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = PosPrimary,
                        )
                        Text(
                            stringResource(R.string.pos_dialogs_host_5, cust.points.toString(), appSettings.currencySymbol.toString()),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = uiState.pointsToRedeemInput,
                            onValueChange = { uiState.pointsToRedeemInput = it },
                            label = { Text(stringResource(R.string.pos_dialogs_host_6)) },
                            singleLine = true,
                            keyboardOptions =
                                androidx.compose.foundation.text.KeyboardOptions(
                                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                                ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        val pts = uiState.pointsToRedeemInput.toIntOrNull() ?: 0
                        val discountVal = pts / 10.0
                        if (pts >= 10) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                stringResource(
                                    R.string.pos_dialogs_host_7,
                                    Money.format(discountVal).toString(),
                                    appSettings.currencySymbol.toString(),
                                ),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = PosSuccess,
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(
                                onClick = { uiState.showRedeemPointsDialog = false },
                            ) { Text(stringResource(R.string.common_cancel)) }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                enabled = pts in 10..cust.points,
                                onClick = {
                                    viewModel.redeemPointsForDiscount(pts)
                                    uiState.showRedeemPointsDialog = false
                                    Toast
                                        .makeText(
                                            context,
                                            "تم تطبيق خصم $discountVal ${appSettings.currencySymbol} مقابل $pts نقطة!",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                            ) {
                                Text(stringResource(R.string.pos_dialogs_host_4), color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** حوارات المنتج: اختيار المتغير، وخصم الصنف، وملاحظة الصنف، وخصم الفاتورة. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosProductDialogs(
    productVariantSelection: ProductVariantSelection?,
    viewModel: PosViewModel,
    uiState: PosScreenState,
    appSettings: AppSettings,
    allAddons: List<ProductAddon>,
    cart: List<CartItem>,
    orderDiscountType: String,
    orderDiscountValue: Double,
) {
    // خصم يتجاوز صلاحية الكاشير أو الحد المسموح يمر بموافقة مدير قبل أن يُطبَّق (الفرض الفعلي في CartDiscountOperations)
    val overrideGate = rememberOverrideGate()
    overrideGate.Host()
    productVariantSelection?.let { selection ->
        AlertDialog(
            onDismissRequest = viewModel::dismissProductVariantSelection,
            title = { Text(selection.product.name) },
            text = {
                Column(
                    modifier =
                        Modifier
                            .heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (selection.variants.isEmpty()) {
                        Text(stringResource(R.string.pos_dialogs_host_8))
                    }
                    selection.variants.forEach { choice ->
                        val effectivePrice = choice.variant.price ?: selection.product.price
                        OutlinedButton(
                            onClick = { viewModel.addSelectedProductVariant(choice) },
                            enabled = choice.isAvailable,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(choice.variant.name, fontWeight = FontWeight.SemiBold)
                                Text(
                                    if (choice.isAvailable) {
                                        "${Money.format(effectivePrice)} ${appSettings.currencySymbol}" +
                                            if (choice.tracksStock) {
                                                stringResource(
                                                    R.string.pos_dialogs_host_1,
                                                    choice.stockQuantity.formatQty(choice.stockUnit).toString(),
                                                )
                                            } else {
                                                ""
                                            }
                                    } else {
                                        stringResource(
                                            R.string.pos_dialogs_host_2,
                                            Money.format(effectivePrice).toString(),
                                            appSettings.currencySymbol.toString(),
                                        )
                                    },
                                    style =
                                        MaterialTheme.typography.bodySmall
                                            .copy(
                                                color =
                                                    if (choice.isAvailable) {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    } else {
                                                        MaterialTheme.colorScheme.error
                                                    },
                                            ),
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::dismissProductVariantSelection) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }

    // Item Discount Dialog
    uiState.selectedItemForDiscount?.let { targetItem ->
        ItemDiscountDialog(
            item = targetItem,
            currencySymbol = appSettings.currencySymbol,
            onApplyDiscount = { type, value ->
                overrideGate.run(overrideGate.viewModel.missingForItemDiscount(targetItem, type, value)) {
                    viewModel.setItemDiscount(targetItem.product.id, type, value, targetItem.variant?.id)
                }
            },
            onRemoveDiscount = {
                viewModel.removeItemDiscount(targetItem.product.id, targetItem.variant?.id)
            },
            onDismiss = { uiState.selectedItemForDiscount = null },
        )
    }

    uiState.selectedItemForPrice?.let { targetItem ->
        PriceOverrideDialog(
            onSave = { price ->
                uiState.selectedItemForPrice = null
                val needed = if (price == null) emptySet() else setOf(ActionPermission.PRICE_OVERRIDE)
                overrideGate.run(overrideGate.viewModel.missing(needed)) {
                    viewModel.setPriceOverride(targetItem.product.id, targetItem.variant?.id, price)
                }
            },
            onDismiss = { uiState.selectedItemForPrice = null },
        )
    }

    // Item Customization & Kitchen Note Dialog
    uiState.selectedItemForNote?.let { targetItem ->
        ItemCustomizationDialog(
            item = targetItem,
            allAddons = allAddons,
            currencySymbol = appSettings.currencySymbol,
            onSaveCustomization = { note, addons ->
                viewModel.updateCartItemCustomization(targetItem.product.id, note, addons, targetItem.variant?.id)
            },
            onClearCustomization = {
                viewModel.updateCartItemCustomization(targetItem.product.id, "", emptyList(), targetItem.variant?.id)
            },
            onDismiss = { uiState.selectedItemForNote = null },
        )
    }

    // Order Discount Dialog
    if (uiState.showOrderDiscountDialog) {
        val itemsSubtotal = cart.sumOf { it.subtotal }
        OrderDiscountDialog(
            subtotal = itemsSubtotal,
            currencySymbol = appSettings.currencySymbol,
            currentType = orderDiscountType,
            currentValue = orderDiscountValue,
            onApplyDiscount = { type, value ->
                overrideGate.run(overrideGate.viewModel.missingForOrderDiscount(cart, type, value)) {
                    viewModel.setOrderDiscount(type, value)
                }
            },
            onClearDiscount = {
                viewModel.clearOrderDiscount()
            },
            onDismiss = { uiState.showOrderDiscountDialog = false },
        )
    }
}

/** حوارات شاشة نقطة البيع التي تُعرض قبل شيت السلة: الولاء والباركود والمنتج. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosDialogsHost(
    selectedCustomer: Customer?,
    uiState: PosScreenState,
    viewModel: PosViewModel,
    context: Context,
    productVariantSelection: ProductVariantSelection?,
    appSettings: AppSettings,
    allAddons: List<ProductAddon>,
    cart: List<CartItem>,
    orderDiscountType: String,
    orderDiscountValue: Double,
) {
    PosLoyaltyBarcodeDialogs(
        selectedCustomer = selectedCustomer,
        uiState = uiState,
        viewModel = viewModel,
        context = context,
    )
    PosProductDialogs(
        productVariantSelection = productVariantSelection,
        viewModel = viewModel,
        uiState = uiState,
        appSettings = appSettings,
        allAddons = allAddons,
        cart = cart,
        orderDiscountType = orderDiscountType,
        orderDiscountValue = orderDiscountValue,
    )
}
