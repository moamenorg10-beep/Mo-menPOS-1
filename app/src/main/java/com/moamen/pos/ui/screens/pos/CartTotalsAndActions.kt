package com.moamen.pos.ui.screens.pos

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetState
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
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.DiscountType
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.data.model.PaymentMethod
import com.moamen.pos.data.model.Shift
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.ui.icons.PauseCircle
import com.moamen.pos.ui.theme.Amber600
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.theme.Red600
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.Money
import com.moamen.pos.util.invoiceNumberLtr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** ملخص الحسابات: الأصناف والخصومات والضريبة والتوصيل والإجمالي النهائي. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartTotalsSummary(
    cart: List<CartItem>,
    orderDiscountType: String,
    orderDiscountValue: Double,
    appSettings: AppSettings,
    orderType: String,
    deliveryFee: Long,
) {
    // 4. ملخص الحسابات والضريبة والدليفري والخصم
    val itemsSubtotal = cart.sumOf { it.subtotal }
    val itemDiscountsSum = cart.sumOf { it.itemDiscountAmount }
    val orderDiscountAmt: Long =
        when (orderDiscountType) {
            DiscountType.PERCENTAGE -> Money.percentageDiscount(itemsSubtotal, orderDiscountValue)
            DiscountType.FIXED -> Money.fromPounds(orderDiscountValue).coerceAtMost(itemsSubtotal)
            else -> 0L
        }
    val taxable = (itemsSubtotal - orderDiscountAmt).coerceAtLeast(0L)
    val tax = if (appSettings.enableVatTax) Money.calculateTax(taxable, appSettings.vatRatePercent) else 0L
    val activeDeliveryFee = if (orderType == OrderType.DELIVERY) deliveryFee else 0L
    val grandTotal = taxable + tax + activeDeliveryFee

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    stringResource(R.string.pos_cart_totals_and_actions_1),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                )
                Text("${Money.format(cart.sumOf { it.subtotalBeforeDiscount })} ${appSettings.currencySymbol}", fontSize = 12.sp)
            }

            if (itemDiscountsSum > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(R.string.pos_cart_totals_and_actions_2), color = Red600, fontSize = 12.sp)
                    Text("-${Money.format(itemDiscountsSum)} ${appSettings.currencySymbol}", color = Red600, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            if (orderDiscountAmt > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(R.string.pos_cart_totals_and_actions_7), color = Red600, fontSize = 12.sp)
                    Text("-${Money.format(orderDiscountAmt)} ${appSettings.currencySymbol}", color = Red600, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            if (activeDeliveryFee > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(R.string.pos_cart_totals_and_actions_8), color = Amber600, fontSize = 12.sp)
                    Text("+${Money.format(activeDeliveryFee)} ${appSettings.currencySymbol}", color = Amber600, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    stringResource(R.string.pos_cart_totals_and_actions_9, appSettings.vatRatePercent.toString()),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                )
                Text("${Money.format(tax)} ${appSettings.currencySymbol}", fontSize = 12.sp)
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.pos_cart_totals_and_actions_3),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    "${Money.format(grandTotal)} ${appSettings.currencySymbol}",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    color = PosSuccess,
                )
            }
        }
    }
}

/** أزرار تعليق الفاتورة وتأكيد الدفع المباشر. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartActionButtons(
    appSettings: AppSettings,
    uiState: PosScreenState,
    cart: List<CartItem>,
    activeShift: Shift?,
    currentOrderTotal: () -> Long,
    viewModel: PosViewModel,
    context: Context,
    scope: CoroutineScope,
    sheetState: SheetState,
    checkoutInProgress: Boolean,
) {
    // أزرار تعليق الفاتورة وإتمام الطلب
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (appSettings.enableHoldOrders) {
            OutlinedButton(
                onClick = {
                    uiState.showHoldNoteDialog = true
                },
                enabled = cart.isNotEmpty(),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = PosPrimary),
                border = androidx.compose.foundation.BorderStroke(1.5.dp, if (cart.isNotEmpty()) PosPrimary else Color.LightGray),
                modifier =
                    Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("hold_cart_button"),
            ) {
                Icon(Icons.Default.PauseCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.pos_cart_totals_and_actions_5),
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
            }
        }

        Button(
            onClick = {
                if (activeShift == null) {
                    uiState.showNoShiftDialog = true
                } else if (!appSettings.enableSplitPayment && !viewModel.features.isOn(FeatureId.CREDIT_SALES, appSettings)) {
                    // الدفع المجزّأ والآجل معطّلان: بيع مباشر بطريقة الدفع المختارة دون نافذة
                    val total = currentOrderTotal()
                    viewModel.checkout(
                        paymentMethod = uiState.selectedPaymentMethod,
                        cashPaid = if (uiState.selectedPaymentMethod == PaymentMethod.CASH) total else 0L,
                        cardPaid = if (uiState.selectedPaymentMethod == PaymentMethod.CARD) total else 0L,
                        qrPaid = if (uiState.selectedPaymentMethod != PaymentMethod.CASH && uiState.selectedPaymentMethod != PaymentMethod.CARD) total else 0L,
                        customerName = uiState.customerNameInput,
                        customerPhone = uiState.customerPhoneInput,
                        customerAddress = uiState.customerAddressInput,
                        onFailure = { message ->
                            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                        },
                    ) { order, _ ->
                        scope.launch {
                            sheetState.hide()
                            uiState.showCartSheet = false
                        }
                        Toast.makeText(context, "تم إتمام الفاتورة ${invoiceNumberLtr(order.orderNumber)} بنجاح!", Toast.LENGTH_LONG).show()
                    }
                } else {
                    uiState.showPaymentSplitDialog = true
                }
            },
            enabled = cart.isNotEmpty() && !checkoutInProgress,
            colors = ButtonDefaults.buttonColors(containerColor = if (activeShift == null) Color.Gray else PosSuccess),
            modifier =
                Modifier
                    .weight(1.8f)
                    .height(50.dp)
                    .testTag("confirm_checkout_button"),
        ) {
            if (checkoutInProgress) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = Color.White,
                    strokeWidth = 2.dp,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.pos_cart_totals_and_actions_6),
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
            } else {
                Text(
                    text = stringResource(R.string.pos_cart_totals_and_actions_4),
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
            }
        }
    }
}
